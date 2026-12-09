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

    /** 一键加速：清理有进程的第三方后台应用（排除当前前台 App 与自身），返回清理个数。 */
    fun cleanBackground(): Int {
        val running = try { Shell.exec("ps -A -o NAME") } catch (e: Throwable) { "" }
            .lineSequence().map { it.trim().substringBefore(":") }.filter { it.contains(".") }.toSet()
        val third = try { Shell.exec("pm list packages -3") } catch (e: Throwable) { "" }
            .lineSequence().map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }.toSet()
        val fgLine = try { Shell.exec("dumpsys activity activities") } catch (e: Throwable) { "" }
        val fg = Regex("topResumedActivity[^\\n]*?([A-Za-z0-9_.]+)/").find(fgLine)?.groupValues?.get(1) ?: ""
        var n = 0
        for (p in running.intersect(third)) {
            if (p == fg || p == "com.tomcat927.thanox.pro") continue
            Shell.exec("am force-stop $p")
            n++
        }
        return n
    }
}
