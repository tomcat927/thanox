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
 * 进程管理筛选桶（对齐官方 ProcessManage 的应用集下拉，见 `PrebuiltPkgSets.kt`）。
 * 官方下拉来自 `pkgManager.getAllPackageSets()`：全部/三方/系统/快捷代理/白名单/已冻结（+自定义）。
 * 我方映射：
 *  - 白名单  -> `Prefs.allow()`（允许后台、免清理/免冻结的白名单）
 *  - 已冻结  -> `Prefs.freeze()`（智能冻结冻名单）
 *  - 快捷代理 -> 快捷方式代理 stub 包（官方 Shortcut Proxy）；我方未实现快捷方式代理 stub，故通常为空
 */
enum class ProcFilter(val label: String) {
    ALL("全部"),
    THIRD("三方"),
    SYSTEM("系统"),
    WHITELIST("白名单"),
    FROZEN("已冻结"),
    SHORTCUT("快捷代理");

    /** 该包是否属于本筛选桶。system=true 表示系统应用。 */
    fun matches(pkg: String, system: Boolean, allow: Set<String>, freeze: Set<String>): Boolean = when (this) {
        ALL -> true
        THIRD -> !system
        SYSTEM -> system
        WHITELIST -> pkg in allow
        FROZEN -> pkg in freeze
        // 官方「快捷代理」= 为应用创建的快捷方式代理 stub（包名含 thanox_shortcut）；本版无此类 stub
        SHORTCUT -> pkg.contains("thanox_shortcut")
    }
}

/**
 * 进程管理数据汇总（复刻官方 ProcessManage）。
 * 数据来源：Xposed 通道获取 AMS `getRunningAppProcesses()` 的应用进程列表（按 pkgList[0] 真实包名分组），
 * 内存/CPU/运行时长按 pid 读 /proc 统计 + 系统 PackageManager 取标签。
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
     * 解析 AMS 进程列表（hook 侧 `proc` 行：`P|pid|uid|elapsedSec|oomAdj|pssKb|utime|stime|pkg|processName`）。
     * 按 pkgList[0] 真实包名分组（与官方一致），系统/三方用 ApplicationInfo.FLAG_SYSTEM；内存/标签走 PackageManager。
     */
    private class XRec(val pid: Int, val uid: Int, val elap: Long, val oom: Int, val pss: Long, val ut: Long, val stt: Long, val pkg: String, val procName: String)

    private fun loadXposed(ctx: Context, filter: ProcFilter, xp: String): Triple<List<ProcApp>, List<ProcApp>, Int>? {
        val labels = HashMap<String, String>()
        try { AppOps.listLaunchable(ctx).forEach { labels[it.pkg] = it.label } } catch (_: Throwable) { }
        // 系统/三方判定：以 ApplicationInfo 的 FLAG_SYSTEM|FLAG_UPDATED_SYSTEM_APP 为准（与 `pm list packages -s` 一致）。
        // 注意：部分 ROM（实测 Redmi/HyperOS）会限制 app 进程的批量列举 API——getInstalledApplications/getInstalledPackages
        // 返回空（但逐包 getApplicationInfo 与 queryIntentActivities 正常）。此时改由 system_server 侧 pkgmap(all/third) 分类。
        val systemPkgs = HashSet<String>()
        val installedPkgs = HashSet<String>()
        val installedLabels = HashMap<String, String>()
        val pm = ctx.packageManager
        fun addInfo(p: String, flags: Int, labelOf: () -> String) {
            installedPkgs.add(p)
            if ((flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0 || p == "android") systemPkgs.add(p)
            val l = try { labelOf() } catch (_: Throwable) { "" }
            if (l.isNotBlank()) installedLabels[p] = l
        }
        // 1) 常规 ROM：app 进程可批量列举
        try {
            val apps = pm.getInstalledApplications(0)
            for (ai in apps) {
                val p = ai.packageName ?: continue
                addInfo(p, ai.flags) { pm.getApplicationLabel(ai).toString() }
            }
        } catch (_: Throwable) { }
        // 2) 批量列举被 ROM 限制：改用 system_server 侧 pkgmap（getInstalledApplications 在 system_server 不受限）
        if (installedPkgs.isEmpty()) {
            val all = try { Xposed.packages("all") } catch (_: Throwable) { null }
            val third = try { Xposed.packages("third") } catch (_: Throwable) { null }
            fun toSet(s: String?): Set<String> =
                if (s.isNullOrBlank() || s.startsWith("ERR")) emptySet()
                else s.lineSequence().map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }.toHashSet()
            val allSet = toSet(all)
            val thirdSet = toSet(third)
            if (allSet.isNotEmpty()) {
                installedPkgs.addAll(allSet)
                systemPkgs.addAll(allSet.filter { it !in thirdSet })
            }
        }
        val recs = ArrayList<XRec>()
        val svcCount = HashMap<String, Int>()
        for (line in xp.lineSequence()) {
            if (line.startsWith("S|")) {
                // S|uid|pid|pkg|process|class|foreground|started|elapsedSec —— 运行中服务，按包名计数
                val st = line.split("|")
                val sp = st.getOrNull(3)?.trim().orEmpty()
                if (sp.isNotEmpty()) svcCount[sp] = (svcCount[sp] ?: 0) + 1
                continue
            }
            if (!line.startsWith("P|")) continue
            val t = line.split("|")
            if (t.size < 10) continue
            val pid = t[1].toIntOrNull() ?: continue
            val uid = t[2].toIntOrNull() ?: 0
            val elap = t[3].toLongOrNull() ?: 0L
            val oomV = t[4].toIntOrNull() ?: 0
            val pssV = t[5].toLongOrNull() ?: 0L
            val ut = t[6].toLongOrNull() ?: 0L
            val stt = t[7].toLongOrNull() ?: 0L
            val pkg = t[8].trim()
            val procName = t.getOrElse(9) { pkg }.trim().ifEmpty { pkg }
            if (pkg.isEmpty()) continue
            recs.add(XRec(pid, uid, elap, oomV, pssV, ut, stt, pkg, procName))
        }
        if (recs.isEmpty()) return null
        // 3) 运行中进程的包若仍未判定（如 'android' 框架、或批量列举遗漏），逐包 getApplicationInfo 兜底
        for (r in recs) {
            val p = r.pkg
            if (p in installedPkgs) continue
            try {
                val ai = pm.getApplicationInfo(p, 0)
                addInfo(p, ai.flags) { pm.getApplicationLabel(ai).toString() }
            } catch (_: Throwable) {
                if (p == "android") { installedPkgs.add(p); systemPkgs.add(p) }
            }
        }
        // 服务计数兜底：模块未带 S| 行时（旧版 hook 仍在线），改由 app 侧一次性拉
        // `dumpsys activity services`（实测约 180KB、远低于 1MB binder 上限）按应用统计运行中 ServiceRecord 数。
        if (svcCount.isEmpty()) {
            val dump = try { Xposed.dumpsys("activity", "services") } catch (_: Throwable) { null }
            if (dump != null && dump.isNotEmpty() && !dump.startsWith("ERR")) {
                val re = Regex("\\* ServiceRecord\\{[^ ]+ u\\d+ ([^/\\s}]+)/")
                for (ln in dump.lineSequence()) {
                    val tl = ln.trim()
                    if (!tl.startsWith("* ServiceRecord{")) continue
                    re.find(tl)?.let { m ->
                        val sp = m.groupValues[1]
                        if (sp.isNotEmpty()) svcCount[sp] = (svcCount[sp] ?: 0) + 1
                    }
                }
            }
        }
        // 按真实包名（pkgList[0]）分组，一个包可对应多进程
        // 筛选桶成员集合（白名单=Prefs.allow；已冻结=Prefs.freeze；均在 app 进程内读取，成本低）
        val allowSet = try { Prefs.allow().toHashSet() } catch (_: Throwable) { HashSet() }
        val freezeSet = try { Prefs.freeze().toHashSet() } catch (_: Throwable) { HashSet() }
        val agg = LinkedHashMap<String, AggX>()
        for (r in recs) {
            // 对齐官方 ProcessManageViewModel：自身永不出现在进程列表（filterNot BuildProp.THANOS_APP_PKG_NAME），
            // 既避免误把自己列为可清理目标，也避免手动强停自身导致后台服务停摆。
            if (r.pkg == "com.tomcat927.thanox.pro") continue
            if (!filter.matches(r.pkg, r.pkg in systemPkgs, allowSet, freezeSet)) continue
            val a = agg.getOrPut(r.pkg) { AggX() }
            a.count += 1
            a.pss += r.pss
            if (r.elap > a.elapSec) a.elapSec = r.elap
            val avg = if (r.elap > 0) ((r.ut + r.stt) / r.elap).toInt() else 0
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
                serviceCount = svcCount[pkg] ?: 0,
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
            pkg !in agg && filter.matches(pkg, pkg in systemPkgs, allowSet, freezeSet) &&
                pkg != "android" && pkg != "com.tomcat927.thanox.pro"
        }
        return Triple(running, cached, notRunning)
    }

    /** 返回 (运行中, 缓存中, 未在运行数量)。filter 决定显示哪个应用集（默认三方）。 */
    fun load(ctx: Context, filter: ProcFilter): Triple<List<ProcApp>, List<ProcApp>, Int> {
        // 优先走 Xposed 通道（system_server hook 内取 AMS getRunningAppProcesses 的应用进程列表）
        val xp = try { Xposed.request(ctx, "proc") } catch (_: Throwable) { null }
        try { Prefs.putStr("xposed_dbg", if (xp == null) "xp=null" else "xp=" + xp.length + " hasP=" + xp.contains("P|")) } catch (_: Throwable) { }
        if (xp != null && xp.contains("P|")) {
            try {
                val r = loadXposed(ctx, filter, xp)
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
