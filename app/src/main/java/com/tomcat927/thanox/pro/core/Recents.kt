package com.tomcat927.thanox.pro.core

/** 解析系统状态：最近任务列表（用于划卡检测）与前台包名（用于场景触发）。 */
object Recents {

    /** 最近任务中的包名集合（多模式尽力解析）。读取失败时返回空集（旧接口，勿用于强停判定）。 */
    fun packages(): Set<String> = packagesOrNull() ?: emptySet()

    /**
     * 最近任务包名集合；**读取失败（binder 失败 / dump 超时 / 输出被截断）返回 null**。
     * 划卡判定必须用这个版本：把“读不到”与“任务真的不在了”区分开，
     * 否则一次 dumpsys 抖动/截断会被误判成“应用被划掉”而批量强停（com.yujian 闪退即此原因）。
     */
    fun packagesOrNull(): Set<String>? {
        val out = Xposed.dumpsys("activity", "recents")
        if (out == null || out.isEmpty() || out.startsWith("ERR|") || out.contains("\nERR|trunc")) return null
        val set = HashSet<String>()
        val cmp = Regex("cmp=([A-Za-z0-9_.]+)/")
        for (m in cmp.findAll(out)) set.add(m.groupValues[1])
        // 兜底：realActivity=com.xxx/...
        val ra = Regex("realActivity=([A-Za-z0-9_.]+)/")
        for (m in ra.findAll(out)) set.add(m.groupValues[1])
        return set
    }

    /** 最近任务包名（按出现顺序，去重；近似最近优先）。 */
    fun orderedPackages(): List<String> {
        val out = ArrayList<String>()
        val seen = HashSet<String>()
        val txt = (Xposed.dumpsys("activity", "recents") ?: "")
        val re = Regex("cmp=([A-Za-z0-9_.]+)/")
        for (m in re.findAll(txt)) {
            val p = m.groupValues[1]
            if (seen.add(p)) out.add(p)
        }
        return out
    }

    /** 当前前台包名。 */
    fun foregroundPkg(): String {
        val out = (Xposed.dumpsys("activity", "activities") ?: "")
        val re = Regex("(?:topResumedActivity|mResumedActivity|ResumedActivity)[^\\n]*?([A-Za-z0-9_.]+)/")
        for (m in re.findAll(out)) return m.groupValues[1]
        // 兜底：窗口焦点
        val win = (Xposed.dumpsys("window") ?: "")
        val re2 = Regex("mCurrentFocus=[^\\n]*?([A-Za-z0-9_.]+)/")
        for (m in re2.findAll(win)) return m.groupValues[1]
        return ""
    }
}
