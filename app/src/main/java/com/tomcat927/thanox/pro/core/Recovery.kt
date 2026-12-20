package com.tomcat927.thanox.pro.core

/**
 * 恢复工具（复刻官方 RecoveryUtils「恢复应用组件设置」）。
 * 只还原「本应用设置过的」对象：解除冻结(suspend)、把白名单应用的 AppOps 还原默认、清空本应用写入的拦截名单文件。
 * 不触碰未由本应用管理的系统应用。
 */
object Recovery {

    private val listFiles = listOf(
        "hide_apps", "watch_apps", "notif_wake_apps",
        "bg_restrict", "wakelock_block", "autostart_block", "applock_block"
    )

    /** 执行恢复，返回还原的包数量。 */
    fun restoreAll(): Int {
        var n = 0
        // 1) 解冻本应用冻结过的应用
        val frozen = Prefs.freeze()
        for (p in frozen) {
            runCatching { AppOps.unsuspendApp(p) }
            runCatching { AppOps.enableApp(p) }
            n++
        }
        Prefs.setFreeze(emptySet())

        // 2) 白名单应用：还原后台 AppOps / 待机桶
        val allow = Prefs.allow()
        for (p in allow) {
            runCatching { AppOps.setOp(p, "RUN_IN_BACKGROUND", "default") }
            runCatching { AppOps.setOp(p, "RUN_ANY_IN_BACKGROUND", "default") }
            runCatching { AppOps.setOp(p, "WAKE_LOCK", "default") }
            runCatching { AppOps.setStandby(p, "active") }
            n++
        }

        // 3) 清空本应用写入的拦截/隐藏名单（恢复组件/后台限制）；唤醒锁总开关同步复位
        for (f in listFiles) {
            runCatching {
                val r = Xposed.request(Prefs.appCtx, "filewrite", "/data/system/thanox_x/$f|")
                if (r != "ok") Shell.runSu(": > /data/system/thanox_x/$f 2>/dev/null; chmod 644 /data/system/thanox_x/$f 2>/dev/null")
            }
        }
        runCatching {
            val r = Xposed.request(Prefs.appCtx, "filewrite", "/data/system/thanox_x/wakelock_enabled|1")
            if (r != "ok") Shell.runSu("mkdir -p /data/system/thanox_x; echo 1 > /data/system/thanox_x/wakelock_enabled; chmod 644 /data/system/thanox_x/wakelock_enabled")
        }
        return n
    }
}
