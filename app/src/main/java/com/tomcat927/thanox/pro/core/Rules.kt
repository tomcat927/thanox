package com.tomcat927.thanox.pro.core

/** 规则应用：把「压名单」重新应用到系统（用于开机重放）。 */
object Rules {

    /** 重新对压名单施加 AppOps + 待机桶（不 force-stop，保证 App 仍可手动打开）。 */
    fun reapplyAll(): Int {
        val pkgs = Prefs.restricted()
        for (p in pkgs) {
            Shell.exec("cmd appops set $p RUN_IN_BACKGROUND ignore")
            Shell.exec("cmd appops set $p RUN_ANY_IN_BACKGROUND ignore")
            Shell.exec("cmd appops set $p WAKE_LOCK ignore")
            Shell.exec("am set-standby-bucket $p restricted")
        }
        return pkgs.size
    }

    /** 立即强停压名单。 */
    fun killAll(): Int {
        val pkgs = Prefs.restricted()
        for (p in pkgs) Shell.exec("am force-stop $p")
        return pkgs.size
    }
}
