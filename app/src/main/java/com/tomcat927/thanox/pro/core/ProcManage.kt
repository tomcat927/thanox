package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.pm.ApplicationInfo

private data class P(val pid: Int, val uid: Int, val rss: Long, val elapsed: String, val name: String)
private class Agg { var count = 0; var rss = 0L; var pss = 0L; var elapsed = "00:00:00"; var running = false }
private class AggX { var count = 0; var pss = 0L; var elapSec = 0L; var cpu = 0; var running = false }

/** 进程管理页的单个应用条目（对齐官方 Thanox「进程管理」的行样式）。 */
data class ProcApp(
    val pkg: String,
    val label: String,
    val procCount: Int,
    val serviceCount: Int,
    val memMb: Long,
    val runTime: String,
    val cpuPct: Int,
    val running: Boolean // true=运行中, false=缓存中
)

/**
 * 进程管理数据汇总（复刻官方 ProcessManage）。
 * 数据来源：Xposed 通道 `/proc` 采集（RSS/ELAPSED/CPU% + oom_score_adj 区分运行/缓存）+ 系统 PackageManager。
 */
object ProcManage {

    /** 最近一次数据来源：xposed=纯 hook 通道，shell=回退命令。 */
    @Volatile var lastSource: String = "shell"

    private fun fmtElapsed(e: String): String {
        val p = e.split(":")
        return when (p.size) {
            3 -> {
                val h = p[0].toIntOrNull() ?: 0
                val m = p[1].toIntOrNull() ?: 0
                val s = p[2].toIntOrNull() ?: 0
                if (h > 0) String.format("%02d:%02d", h, m) else String.format("%02d:%02d", m, s)
            }
            2 -> e
            else -> e
        }
    }

    private fun pkgSet(out: String): Set<String> =
        out.lineSequence().map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }.toSet()

    private fun fmtSec(sec: Long): String {
        val s = if (sec < 0) 0L else sec
        val h = s / 3600
        val m = (s % 3600) / 60
        val ss = s % 60
        return if (h > 0) String.format("%02d:%02d", h, m) else String.format("%02d:%02d", m, ss)
    }

    /**
     * Xposed 通道的进程数据解析（hook 侧 /proc 采集，纯 hook 不需要 root）。
     * 包/标签/uid 用 app 进程的 PackageManager API 取（不再走 pm shell）。
     */
    private class XRec(val uid: Int, val elap: Long, val oom: Int, val pss: Long, val ut: Long, val st: Long, val name: String)

    private fun loadXposed(ctx: Context, thirdOnly: Boolean, xp: String): Triple<List<ProcApp>, List<ProcApp>, Int>? {
        val labels = HashMap<String, String>()
        try { AppOps.listLaunchable(ctx).forEach { labels[it.pkg] = it.label } } catch (_: Throwable) { }
        // 系统/三方判定与 AppOps 等页面一致：按 ApplicationInfo.FLAG_SYSTEM，不按 uid 猜
        // （部分 ROM 预装 GMS/Play 的 appId 也 >= 10000，例如一加 crDroid + NikGApps 实测 10375/10376）。
        val systemPkgs = HashSet<String>()
        val installedPkgs = HashSet<String>()
        val installedLabels = HashMap<String, String>()
        val pm = ctx.packageManager
        try {
            for (ai in pm.getInstalledApplications(0)) {
                val p = ai.packageName ?: continue
                installedPkgs.add(p)
                if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) systemPkgs.add(p)
                val l = try { pm.getApplicationLabel(ai).toString() } catch (_: Throwable) { "" }
                if (l.isNotBlank()) installedLabels[p] = l
            }
        } catch (_: Throwable) { }
        val recs = ArrayList<XRec>()
        for (line in xp.lineSequence()) {
            if (!line.startsWith("P|")) continue
            val t = line.split("|")
            if (t.size < 9) continue
            val uid = t[2].toIntOrNull() ?: 0
            val elap = t[3].toLongOrNull() ?: 0L
            val oomV = t[4].toIntOrNull() ?: 0
            val pssV = t[5].toLongOrNull() ?: 0L
            val ut = t[6].toLongOrNull() ?: 0L
            val stt = t[7].toLongOrNull() ?: 0L
            val name = t[8]
            if (!name.contains(".")) continue
            recs.add(XRec(uid, elap, oomV, pssV, ut, stt, name))
        }
        if (recs.isEmpty()) return null
        val uidToPkg = HashMap<Int, String>()
        for (r in recs) {
            if (r.uid >= 0 && !uidToPkg.containsKey(r.uid)) uidToPkg[r.uid] = r.name.substringBefore(":")
        }
        val agg = LinkedHashMap<String, AggX>()
        for (r in recs) {
            val pkg = uidToPkg[r.uid] ?: r.name.substringBefore(":")
            if (thirdOnly && pkg in systemPkgs) continue
            val a = agg.getOrPut(pkg) { AggX() }
            a.count += 1
            a.pss += r.pss
            if (r.elap > a.elapSec) a.elapSec = r.elap
            val avg = if (r.elap > 0) ((r.ut + r.st) / r.elap).toInt() else 0
            a.cpu += avg.coerceIn(0, 100)
            if (r.oom < 900) a.running = true
        }
        val running = ArrayList<ProcApp>()
        val cached = ArrayList<ProcApp>()
        for ((pkg, a) in agg) {
            val pa = ProcApp(
                pkg = pkg,
                label = labels[pkg] ?: installedLabels[pkg] ?: pkg,
                procCount = a.count,
                serviceCount = 0,
                memMb = a.pss / 1024,
                runTime = fmtSec(a.elapSec),
                cpuPct = a.cpu,
                running = a.running
            )
            if (a.running) running.add(pa) else cached.add(pa)
        }
        running.sortWith(compareByDescending<ProcApp> { it.cpuPct }.thenByDescending { it.memMb })
        cached.sortByDescending { it.memMb }
        val notRunning = installedPkgs.count { pkg ->
            pkg !in agg && (!thirdOnly || pkg !in systemPkgs) &&
                pkg != "android" && pkg != "com.tomcat927.thanox.pro"
        }
        return Triple(running, cached, notRunning)
    }

    /** 返回 (运行中, 缓存中, 未在运行数量)。thirdOnly=false 时包含系统应用。 */
    fun load(ctx: Context, thirdOnly: Boolean): Triple<List<ProcApp>, List<ProcApp>, Int> {
        // 优先走 Xposed 通道（system_server hook 直接读 /proc）；失败再回退 shell 路径
        val xp = try { Xposed.request(ctx, "proc") } catch (_: Throwable) { null }
        try { Prefs.putStr("xposed_dbg", if (xp == null) "xp=null" else "xp=" + xp.length + " hasP=" + xp.contains("P|")) } catch (_: Throwable) { }
        if (xp != null && xp.contains("P|")) {
            try {
                val r = loadXposed(ctx, thirdOnly, xp)
                if (r != null) {
                    lastSource = "xposed"
                    return r
                }
            } catch (_: Throwable) { }
        }
        lastSource = "none"
        return Triple(emptyList(), emptyList(), 0)
    }
}
