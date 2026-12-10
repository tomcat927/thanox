package com.tomcat927.thanox.pro.core

/** 规则应用（白名单模型）：清理时排除「白名单」；开机重放确保白名单 App 保持允许后台。 */
object Rules {

    /** 重新确保白名单应用「允许后台」（RUN/WAKE allow + 待机 active），用于开机重放。 */
    fun reapplyAll(): Int {
        val pkgs = Prefs.allow()
        for (p in pkgs) {
            Shell.exec("cmd appops set $p RUN_IN_BACKGROUND allow")
            Shell.exec("cmd appops set $p RUN_ANY_IN_BACKGROUND allow")
            Shell.exec("cmd appops set $p WAKE_LOCK allow")
            Shell.exec("am set-standby-bucket $p active")
        }
        return pkgs.size
    }

    /** 清理全部后台第三方应用（排除前台/自身/白名单）。 */
    fun killAll(): Int = cleanBackground()

    /** 一键加速：清理有进程的第三方后台应用（排除当前前台 App、自身、白名单），返回清理个数。 */
    fun cleanBackground(): Int {
        val allow = try { Prefs.allow() } catch (_: Throwable) { mutableSetOf<String>() }
        val running = try { Shell.exec("ps -A -o NAME") } catch (e: Throwable) { "" }
            .lineSequence().map { it.trim().substringBefore(":") }.filter { it.contains(".") }.toSet()
        val third = try { Shell.exec("pm list packages -3") } catch (e: Throwable) { "" }
            .lineSequence().map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }.toSet()
        val fgLine = try { Shell.exec("dumpsys activity activities") } catch (e: Throwable) { "" }
        val fg = Regex("topResumedActivity[^\\n]*?([A-Za-z0-9_.]+)/").find(fgLine)?.groupValues?.get(1) ?: ""
        var n = 0
        for (p in running.intersect(third)) {
            if (p == fg || p == "com.tomcat927.thanox.pro" || allow.contains(p)) continue
            Shell.exec("am force-stop $p")
            n++
        }
        return n
    }

    /** 智能冻结：冻结后台第三方应用（排除前台/自身/白名单），返回冻结个数。 */
    fun freezeBackground(): Int {
        val allow = try { Prefs.allow() } catch (_: Throwable) { mutableSetOf<String>() }
        val running = try { Shell.exec("ps -A -o NAME") } catch (e: Throwable) { "" }
            .lineSequence().map { it.trim().substringBefore(":") }.filter { it.contains(".") }.toSet()
        val third = try { Shell.exec("pm list packages -3") } catch (e: Throwable) { "" }
            .lineSequence().map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }.toSet()
        val fgLine = try { Shell.exec("dumpsys activity activities") } catch (e: Throwable) { "" }
        val fg = Regex("topResumedActivity[^\\n]*?([A-Za-z0-9_.]+)/").find(fgLine)?.groupValues?.get(1) ?: ""
        var n = 0
        for (p in running.intersect(third)) {
            if (p == fg || p == "com.tomcat927.thanox.pro" || allow.contains(p)) continue
            Shell.exec("pm suspend $p")
            n++
        }
        return n
    }
}
