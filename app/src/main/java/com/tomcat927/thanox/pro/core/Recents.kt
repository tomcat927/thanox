package com.tomcat927.thanox.pro.core

/** 解析系统状态：最近任务列表（用于划卡检测）与前台包名（用于场景触发）。 */
object Recents {

    /** 最近任务中的包名集合（多模式尽力解析）。 */
    fun packages(): Set<String> {
        val set = HashSet<String>()
        val out = (Xposed.dumpsys("activity", "recents") ?: Shell.exec("dumpsys activity recents"))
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
        val txt = (Xposed.dumpsys("activity", "recents") ?: Shell.exec("dumpsys activity recents"))
        val re = Regex("cmp=([A-Za-z0-9_.]+)/")
        for (m in re.findAll(txt)) {
            val p = m.groupValues[1]
            if (seen.add(p)) out.add(p)
        }
        return out
    }

    /** 当前前台包名。 */
    fun foregroundPkg(): String {
        val out = (Xposed.dumpsys("activity", "activities") ?: Shell.exec("dumpsys activity activities"))
        val re = Regex("(?:topResumedActivity|mResumedActivity|ResumedActivity)[^\\n]*?([A-Za-z0-9_.]+)/")
        for (m in re.findAll(out)) return m.groupValues[1]
        // 兜底：窗口焦点
        val win = (Xposed.dumpsys("window") ?: Shell.exec("dumpsys window"))
        val re2 = Regex("mCurrentFocus=[^\\n]*?([A-Za-z0-9_.]+)/")
        for (m in re2.findAll(win)) return m.groupValues[1]
        return ""
    }
}
