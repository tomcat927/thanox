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
 * 数据来源：root/shell 的 `ps`(RSS/ELAPSED) + `top`(CPU%) + `/proc/<pid>/oom_score_adj`(运行/缓存) + `pm list packages`。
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
            if (thirdOnly && r.uid < 10000) continue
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
                label = labels[pkg] ?: pkg,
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
        val universe = labels.keys.count { pkg ->
            (!thirdOnly || (uidToPkg.entries.firstOrNull { it.value == pkg }?.key ?: 0) >= 10000) &&
                pkg != "android" && pkg != "com.tomcat927.thanox.pro"
        }
        val notRunning = (universe - agg.size).coerceAtLeast(0)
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
        lastSource = "shell"
        val third = try { pkgSet(Xposed.packages("third") ?: Shell.exec("pm list packages -3")) } catch (_: Throwable) { emptySet<String>() }
        val all = try { pkgSet(Xposed.packages("all") ?: Shell.exec("pm list packages")) } catch (_: Throwable) { emptySet<String>() }

        // uid -> 包名（首个别名；兼容 pkgmap uid 与 pm list -U 两种格式）
        val uidToPkg = HashMap<Int, String>()
        try {
            val um = Xposed.packages("uid") ?: ""
            if (um.contains("package:")) {
                Regex("package:(\\S+)\\s+uid:(\\d+)").findAll(um).forEach {
                    val pkg = it.groupValues[1]
                    val uid = it.groupValues[2].toIntOrNull()
                    if (uid != null && !uidToPkg.containsKey(uid)) uidToPkg[uid] = pkg
                }
            } else if (um.isNotBlank() && !um.startsWith("ERR|")) {
                for (line in um.lineSequence()) {
                    val t = line.trim().split(Regex("\\s+"))
                    if (t.size >= 2) {
                        val uid = t[1].toIntOrNull() ?: continue
                        if (!uidToPkg.containsKey(uid)) uidToPkg[uid] = t[0]
                    }
                }
            } else {
                Regex("package:(\\S+)\\s+uid:(\\d+)").findAll(Shell.exec("pm list packages -U")).forEach {
                    val pkg = it.groupValues[1]
                    val uid = it.groupValues[2].toIntOrNull()
                    if (uid != null && !uidToPkg.containsKey(uid)) uidToPkg[uid] = pkg
                }
            }
        } catch (_: Throwable) { }

        // 标签（启动器可见的 app 才有名字，其余退回包名）
        val labels = HashMap<String, String>()
        try { AppOps.listLaunchable(ctx).forEach { e -> labels[e.pkg] = e.label } } catch (_: Throwable) { }

        val procs = ArrayList<P>()
        try {
            for (line in Shell.exec("ps -A -o PID,UID,RSS,ELAPSED,NAME").lineSequence()) {
                val t = line.trim().split(Regex("\\s+"))
                if (t.size < 5) continue
                val pid = t[0].toIntOrNull() ?: continue
                val uid = t[1].toIntOrNull() ?: continue
                val rss = t[2].toLongOrNull() ?: 0L
                val elapsed = t[3]
                val name = t[4]
                if (!name.contains(".")) continue
                procs.add(P(pid, uid, rss, elapsed, name))
            }
        } catch (_: Throwable) { }

        // 每进程 oom_score_adj 与 PSS（对齐官方内存口径）；单次 shell 内用内建 read/while，
        // 避免对每个 pid 起外部 cat/grep 进程（红米 ~830 进程时 2 个循环原耗时 ~35s）。
        val oom = HashMap<Int, Int>()
        val pss = HashMap<Int, Long>()
        if (procs.isNotEmpty()) {
            try {
                val cmd = "for p in " + procs.joinToString(" ") { it.pid.toString() } + "; do " +
                        "if read -r a < /proc/\$p/oom_score_adj; then echo \"O \$p \$a\"; fi; " +
                        "while read -r l; do case \"\$l\" in Pss:*) echo \"P \$p \$l\"; break;; esac; done < /proc/\$p/smaps_rollup; " +
                        "done 2>/dev/null"
                for (line in Shell.exec(cmd).lineSequence()) {
                    val mo = Regex("^O (\\d+) (-?\\d+)").find(line)
                    if (mo != null) {
                        val pid = mo.groupValues[1].toIntOrNull()
                        val adj = mo.groupValues[2].toIntOrNull()
                        if (pid != null && adj != null) oom[pid] = adj
                    }
                    val mp = Regex("^P (\\d+) Pss:\\s+(\\d+)").find(line)
                    if (mp != null) {
                        val pid = mp.groupValues[1].toIntOrNull()
                        val kb = mp.groupValues[2].toLongOrNull()
                        if (pid != null && kb != null) pss[pid] = kb
                    }
                }
            } catch (_: Throwable) { }
        }

        // 每包运行中的服务数（dumpsys activity services 的 packageName= 行）
        val svc = HashMap<String, Int>()
        try {
            for (line in (Xposed.dumpsys("activity", "services") ?: Shell.exec("dumpsys activity services")).lineSequence()) {
                val m = Regex("packageName=(\\S+)").find(line) ?: continue
                val p = m.groupValues[1]
                svc[p] = (svc[p] ?: 0) + 1
            }
        } catch (_: Throwable) { }

        // 每包 CPU%（top 批处理一次）
        val cpu = HashMap<String, Int>()
        try {
            for (line in Shell.exec("top -b -n 1 -m 500").lineSequence()) {
                val t = line.trim().split(Regex("\\s+"))
                if (t.size >= 12) {
                    val c = t[8].toDoubleOrNull() ?: continue
                    val name = t[11]
                    if (!name.contains(".")) continue
                    val key = name.substringBefore(":")
                    cpu[key] = (cpu[key] ?: 0) + c.toInt()
                }
            }
        } catch (_: Throwable) { }

        // 按包聚合
        val agg = LinkedHashMap<String, Agg>()
        for (p in procs) {
            val pkg = uidToPkg[p.uid] ?: p.name.substringBefore(":")
            if (thirdOnly && pkg !in third) continue
            val a = agg.getOrPut(pkg) { Agg() }
            a.count += 1
            a.rss += p.rss
            a.pss += (pss[p.pid] ?: p.rss)
            if (p.elapsed > a.elapsed) a.elapsed = p.elapsed
            if ((oom[p.pid] ?: 0) < 900) a.running = true
        }

        val running = ArrayList<ProcApp>()
        val cached = ArrayList<ProcApp>()
        for ((pkg, a) in agg) {
            val pa = ProcApp(
                pkg = pkg,
                label = labels[pkg] ?: pkg,
                procCount = a.count,
                serviceCount = svc[pkg] ?: 0,
                memMb = a.pss / 1024,
                runTime = fmtElapsed(a.elapsed),
                cpuPct = cpu[pkg] ?: 0,
                running = a.running
            )
            if (a.running) running.add(pa) else cached.add(pa)
        }
        running.sortWith(compareByDescending<ProcApp> { it.cpuPct }.thenByDescending { it.memMb })
        cached.sortByDescending { it.memMb }

        val universe = if (thirdOnly) third else all
        val runningPkgs = agg.keys
        val notRunning = universe.count { it !in runningPkgs && it != "android" && it != "com.tomcat927.thanox.pro" }
        return Triple(running, cached, notRunning)
    }
}
