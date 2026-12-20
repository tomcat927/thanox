package com.tomcat927.thanox.pro.core

import android.media.AudioManager

/** 规则应用（白名单模型）：清理时排除「白名单」；开机重放确保白名单 App 保持允许后台。 */
object Rules {

    /** 运行中进程名集合：Xposed proc 优先，失败回退 ps。 */
    private fun runningNames(): Set<String> {
        val raw = try { Xposed.request(Prefs.appCtx, "proc") } catch (_: Throwable) { null }
        if (raw != null && raw.contains("P|")) {
            return raw.lineSequence().filter { it.startsWith("P|") }
                .mapNotNull { it.split("|").getOrNull(8) }
                .map { it.trim().substringBefore(":") }
                .filter { it.contains(".") }.toSet()
        }
        return (try { Shell.exec("ps -A -o NAME") } catch (_: Throwable) { "" })
            .lineSequence().map { it.trim().substringBefore(":") }.filter { it.contains(".") }.toSet()
    }

    /** 重新确保白名单应用「允许后台」（RUN/WAKE allow + 待机 active），用于开机重放。 */
    fun reapplyAll(): Int {
        val pkgs = Prefs.allow()
        for (p in pkgs) {
            AppOps.setOp(p, "RUN_IN_BACKGROUND", "allow")
            AppOps.setOp(p, "RUN_ANY_IN_BACKGROUND", "allow")
            AppOps.setOp(p, "WAKE_LOCK", "allow")
            AppOps.setStandby(p, "active")
        }
        return pkgs.size
    }

    /** 后台启动黑名单（/data/system/thanox_x/autostart_block，Xposed hook 读取）：名单内应用被禁止后台自启。 */
    fun bootBlocked(): MutableSet<String> {
        val raw = (try { Xposed.request(Prefs.appCtx, "fileread", "/data/system/thanox_x/autostart_block") } catch (_: Throwable) { null })
            ?: Shell.exec("cat /data/system/thanox_x/autostart_block 2>/dev/null")
        return raw.lineSequence().map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("(") }.toMutableSet()
    }

    fun setBootBlocked(pkgs: Set<String>) {
        val content = pkgs.joinToString("\n") { it.trim() }.trim()
        val r = try { Xposed.request(Prefs.appCtx, "filewrite", "/data/system/thanox_x/autostart_block|$content") } catch (_: Throwable) { null }
        if (r != "ok") {
            val cmd = buildString {
                append("mkdir -p /data/system/thanox_x; : > /data/system/thanox_x/autostart_block; ")
                for (p in pkgs) append("echo ").append(p).append(" >> /data/system/thanox_x/autostart_block; ")
                append("chmod 644 /data/system/thanox_x/autostart_block")
            }
            Shell.exec(cmd)
        }
    }

    /**
     * 策略模板：把模板策略套用到指定应用（用于「启用自动配置」对新装 App 生效）。
     * flags ∈ {allow_bg, task_clean, freeze, bgrestrict}；返回中文动作摘要。
     */
    fun applyTemplate(pkg: String, flags: Set<String>): String {
        val done = ArrayList<String>()
        if ("allow_bg" in flags) {
            AppOps.setOp(pkg, "RUN_IN_BACKGROUND", "allow")
            AppOps.setOp(pkg, "RUN_ANY_IN_BACKGROUND", "allow")
            AppOps.setOp(pkg, "WAKE_LOCK", "allow")
            AppOps.setStandby(pkg, "active")
            val s = Prefs.allow(); s.add(pkg); Prefs.setAllow(s)
            done.add("允许后台")
        }
        if ("task_clean" in flags) {
            val t = Prefs.taskClean(); t.add(pkg); Prefs.setTaskClean(t); done.add("任务清理")
        }
        if ("freeze" in flags) {
            AppOps.suspendApp(pkg)
            val f = Prefs.freeze(); f.add(pkg); Prefs.setFreeze(f); done.add("冻结")
        }
        if ("bgrestrict" in flags) {
            val rb = try { Xposed.request(Prefs.appCtx, "fileappend", "/data/system/thanox_x/bg_restrict|$pkg") } catch (_: Throwable) { null }
            if (rb != "ok") Shell.runSu("mkdir -p /data/system/thanox_x; grep -qxF '$pkg' /data/system/thanox_x/bg_restrict 2>/dev/null || echo $pkg >> /data/system/thanox_x/bg_restrict; chmod 644 /data/system/thanox_x/bg_restrict")
            done.add("后台限制")
        }
        return done.joinToString("+").ifBlank { "无动作" }
    }

    /** 写入 /data/system/thanox_x 下的名单文件（每行一个条目）。 */
    fun setFileList(path: String, pkgs: Collection<String>) {
        val content = pkgs.joinToString("\n") { it.trim() }.trim()
        val r = try { Xposed.request(Prefs.appCtx, "filewrite", "$path|$content") } catch (_: Throwable) { null }
        if (r == "ok") return
        val sb = StringBuilder("mkdir -p /data/system/thanox_x; : > ").append(path).append("; ")
        for (p in pkgs) sb.append("echo ").append(p).append(" >> ").append(path).append("; ")
        sb.append("chmod 644 ").append(path)
        Shell.exec(sb.toString())
    }

    /** 清理全部后台第三方应用（排除前台/自身/白名单）。 */
    fun killAll(): Int = cleanBackground()

    /**
     * 一键加速：清理有进程的第三方后台应用，返回清理个数。
     * 保留：自身、白名单；按「后台运行策略」可保留：前台应用 / 有通知应用 / 最近任务里的应用。
     * 若开启「一键加速时冻结」（官方 OneKeyBoostSettings），清理后同时冻结冻名单。
     */
    fun cleanBackground(): Int {
        val allow = try { Prefs.allow() } catch (_: Throwable) { mutableSetOf<String>() }
        val protect = try { Prefs.protect() } catch (_: Throwable) { mutableSetOf<String>() }
        val keepFg = Prefs.getBool(Prefs.KEY_RUN_KEEP_FG, true)
        val keepNotif = Prefs.getBool(Prefs.KEY_RUN_KEEP_NOTIF, false)
        val keepRecent = Prefs.getBool(Prefs.KEY_RUN_KEEP_RECENT, false)
        val keepAudio = Prefs.getBool(Prefs.KEY_RUN_KEEP_AUDIO, false)
        val running = runningNames()
        val third = try { Xposed.packages("third") ?: Shell.exec("pm list packages -3") } catch (e: Throwable) { "" }
            .lineSequence().map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }.toSet()
        val fgLine = try { (Xposed.dumpsys("activity", "activities") ?: Shell.exec("dumpsys activity activities")) } catch (e: Throwable) { "" }
        val fg = Regex("topResumedActivity[^\\n]*?([A-Za-z0-9_.]+)/").find(fgLine)?.groupValues?.get(1) ?: ""
        val notifSet: Set<String> = if (!keepNotif) emptySet() else
            Regex("pkg=([A-Za-z0-9_.]+)")
                .findAll(try { (Xposed.dumpsys("notification", "--noredact") ?: Shell.exec("dumpsys notification --noredact")) } catch (e: Throwable) { "" })
                .map { it.groupValues[1] }.toSet()
        val recentSet: Set<String> = if (!keepRecent) emptySet() else
            Regex("realActivity=\\{([A-Za-z0-9_.]+)/")
                .findAll(try { (Xposed.dumpsys("activity", "recents") ?: Shell.exec("dumpsys activity recents")) } catch (e: Throwable) { "" })
                .map { it.groupValues[1] }.toSet()
        // 不清理音频：仅当当前确有音乐播放(isMusicActive)时，保留 media_session 记录的在播应用
        val audioSet: Set<String> = if (!keepAudio) emptySet() else {
            val music = try {
                Prefs.appCtx.getSystemService(AudioManager::class.java)?.isMusicActive == true
            } catch (_: Throwable) { false }
            if (!music) emptySet() else
                Regex("packages=([A-Za-z0-9_.]+)")
                    .findAll(try { (Xposed.dumpsys("media_session") ?: Shell.exec("dumpsys media_session")) } catch (e: Throwable) { "" })
                    .map { it.groupValues[1] }.toSet()
        }
        var n = 0
        for (p in running.intersect(third)) {
            if (p == "com.tomcat927.thanox.pro" || allow.contains(p) || protect.contains(p)) continue
            if (keepFg && p == fg) continue
            if (keepNotif && p in notifSet) continue
            if (keepRecent && p in recentSet) continue
            if (keepAudio && p in audioSet) continue
            AppOps.forceStop(listOf(p))
            n++
        }
        if (n > 0 && Prefs.getBool(Prefs.KEY_RUN_SHOW_NOTIF, false)) Notify.postClean(n)
        // 一键加速时冻结（官方 OneKeyBoostSettings「冻结应用」）：清理后整理冻名单
        if (Prefs.getBool(Prefs.KEY_FREEZE_BOOST, false)) Freeze.freezeList()
        return n
    }

    /** 智能冻结：冻结后台第三方应用（排除前台/自身/白名单），返回冻结个数。 */
    fun freezeBackground(): Int {
        val allow = try { Prefs.allow() } catch (_: Throwable) { mutableSetOf<String>() }
        val running = runningNames()
        val third = try { Xposed.packages("third") ?: Shell.exec("pm list packages -3") } catch (e: Throwable) { "" }
            .lineSequence().map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }.toSet()
        val fgLine = try { (Xposed.dumpsys("activity", "activities") ?: Shell.exec("dumpsys activity activities")) } catch (e: Throwable) { "" }
        val fg = Regex("topResumedActivity[^\\n]*?([A-Za-z0-9_.]+)/").find(fgLine)?.groupValues?.get(1) ?: ""
        var n = 0
        for (p in running.intersect(third)) {
            if (p == fg || p == "com.tomcat927.thanox.pro" || allow.contains(p)) continue
            if (Freeze.method() == Freeze.METHOD_SUSPEND) AppOps.suspendApp(p) else AppOps.disableApp(p)
            val f = Prefs.freeze(); f.add(p); Prefs.setFreeze(f)
            n++
        }
        return n
    }
}
