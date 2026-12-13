package com.tomcat927.thanox.pro.core

import android.media.AudioManager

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

    /** 后台启动黑名单（/data/system/thanox/autostart_block，Xposed hook 读取）：名单内应用被禁止后台自启。 */
    fun bootBlocked(): MutableSet<String> =
        Shell.runSu("cat /data/system/thanox/autostart_block 2>/dev/null")
            .lineSequence().map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("(") }.toMutableSet()

    fun setBootBlocked(pkgs: Set<String>) {
        val cmd = buildString {
            append("mkdir -p /data/system/thanox; : > /data/system/thanox/autostart_block; ")
            for (p in pkgs) append("echo ").append(p).append(" >> /data/system/thanox/autostart_block; ")
            append("chmod 644 /data/system/thanox/autostart_block")
        }
        Shell.runSu(cmd)
    }

    /** 清理全部后台第三方应用（排除前台/自身/白名单）。 */
    fun killAll(): Int = cleanBackground()

    /**
     * 一键加速：清理有进程的第三方后台应用，返回清理个数。
     * 保留：自身、白名单；按「后台运行策略」可保留：前台应用 / 有通知应用 / 最近任务里的应用。
     */
    fun cleanBackground(): Int {
        val allow = try { Prefs.allow() } catch (_: Throwable) { mutableSetOf<String>() }
        val protect = try { Prefs.protect() } catch (_: Throwable) { mutableSetOf<String>() }
        val keepFg = Prefs.getBool(Prefs.KEY_RUN_KEEP_FG, true)
        val keepNotif = Prefs.getBool(Prefs.KEY_RUN_KEEP_NOTIF, false)
        val keepRecent = Prefs.getBool(Prefs.KEY_RUN_KEEP_RECENT, false)
        val keepAudio = Prefs.getBool(Prefs.KEY_RUN_KEEP_AUDIO, false)
        val running = try { Shell.exec("ps -A -o NAME") } catch (e: Throwable) { "" }
            .lineSequence().map { it.trim().substringBefore(":") }.filter { it.contains(".") }.toSet()
        val third = try { Shell.exec("pm list packages -3") } catch (e: Throwable) { "" }
            .lineSequence().map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }.toSet()
        val fgLine = try { Shell.exec("dumpsys activity activities") } catch (e: Throwable) { "" }
        val fg = Regex("topResumedActivity[^\\n]*?([A-Za-z0-9_.]+)/").find(fgLine)?.groupValues?.get(1) ?: ""
        val notifSet: Set<String> = if (!keepNotif) emptySet() else
            Regex("pkg=([A-Za-z0-9_.]+)")
                .findAll(try { Shell.exec("dumpsys notification --noredact") } catch (e: Throwable) { "" })
                .map { it.groupValues[1] }.toSet()
        val recentSet: Set<String> = if (!keepRecent) emptySet() else
            Regex("realActivity=\\{([A-Za-z0-9_.]+)/")
                .findAll(try { Shell.exec("dumpsys activity recents") } catch (e: Throwable) { "" })
                .map { it.groupValues[1] }.toSet()
        // 不清理音频：仅当当前确有音乐播放(isMusicActive)时，保留 media_session 记录的在播应用
        val audioSet: Set<String> = if (!keepAudio) emptySet() else {
            val music = try {
                Prefs.appCtx.getSystemService(AudioManager::class.java)?.isMusicActive == true
            } catch (_: Throwable) { false }
            if (!music) emptySet() else
                Regex("packages=([A-Za-z0-9_.]+)")
                    .findAll(try { Shell.exec("dumpsys media_session") } catch (e: Throwable) { "" })
                    .map { it.groupValues[1] }.toSet()
        }
        var n = 0
        for (p in running.intersect(third)) {
            if (p == "com.tomcat927.thanox.pro" || allow.contains(p) || protect.contains(p)) continue
            if (keepFg && p == fg) continue
            if (keepNotif && p in notifSet) continue
            if (keepRecent && p in recentSet) continue
            if (keepAudio && p in audioSet) continue
            Shell.exec("am force-stop $p")
            n++
        }
        if (n > 0 && Prefs.getBool(Prefs.KEY_RUN_SHOW_NOTIF, false)) Notify.postClean(n)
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
