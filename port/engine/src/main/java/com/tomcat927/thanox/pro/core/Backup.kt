package com.tomcat927.thanox.pro.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 配置导入/导出（JSON 文本，便于跨机迁移 58 个 appops 等）。 */
object Backup {

    fun export(): String {
        val o = JSONObject()
        o.put("version", 2)
        o.put("app", "Thanox")
        o.put("allow", JSONArray(Prefs.allow().toList()))
        o.put("taskClean", JSONArray(Prefs.taskClean().toList()))
        o.put("bootAllow", JSONArray(Prefs.bootAllow().toList()))
        o.put("bootBlock", JSONArray(Rules.bootBlocked().toList()))

        val s = JSONObject()
        s.put(Prefs.KEY_LOCK_ENABLED, Prefs.getBool(Prefs.KEY_LOCK_ENABLED, false))
        s.put(Prefs.KEY_LOCK_DELAY, Prefs.getInt(Prefs.KEY_LOCK_DELAY, 5))
        s.put(Prefs.KEY_SWIPE_ENABLED, Prefs.getBool(Prefs.KEY_SWIPE_ENABLED, false))
        s.put(Prefs.KEY_BOOT_REPLAY, Prefs.getBool(Prefs.KEY_BOOT_REPLAY, true))
        o.put("settings", s)

        o.put("profiles", try {
            JSONArray(Prefs.getStr(Prefs.KEY_PROFILES, "[]"))
        } catch (_: Throwable) {
            JSONArray()
        })
        o.put("appsets", try {
            JSONArray(Prefs.getStr(Prefs.KEY_APPSETS, "[]"))
        } catch (_: Throwable) {
            JSONArray()
        })
        return o.toString(2)
    }

    /** 导出「官方 Thanox 备份格式」的 ZIP（明文 SharedPreferences XML 名单），可被本 App 或官方恢复。 */
    private val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    private fun setXml(items: Collection<String>): String {
        val sb = StringBuilder("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>\n<set>\n")
        for (p in items) {
            if (p.isBlank()) continue
            sb.append("  <string>").append(p.replace("&", "&amp;").replace("<", "&lt;")).append("</string>\n")
        }
        sb.append("</set>\n")
        return sb.toString()
    }

    private fun filePkgs(path: String): List<String> = try {
        (Xposed.request(Prefs.appCtx, "fileread", path) ?: "").lineSequence().map { it.trim() }
            .filter { it.isNotBlank() && pkgRe.matches(it) }.toList()
    } catch (_: Throwable) { emptyList() }

    /** 唤醒锁名单：保留 `pkg#tag` 细粒度，导出为官方 `pkg-tag` 形式。 */
    private fun wakeLockLines(): List<String> = try {
        (Xposed.request(Prefs.appCtx, "fileread", "/data/system/thanox_x/wakelock_block") ?: "").lineSequence()
            .map { it.trim() }.filter { it.isNotBlank() }.mapNotNull { line ->
                val pkg = if (line.contains("#")) line.substringBefore("#") else line.substringBefore("-")
                if (!pkgRe.matches(pkg)) null
                else if (line.contains("#")) "$pkg-${line.substringAfter("#")}" else pkg
            }.toList()
    } catch (_: Throwable) { emptyList() }

    /** 当前功能开关导出为官方 thanos.xml 子集（官方恢复可读；字段名与官方一致）。 */
    private fun settingsXml(): String {
        val sb = StringBuilder("<?xml version='1.0' encoding='UTF-8' standalone='yes' ?>\n<settings version=\"-1\">\n")
        var id = 1
        fun add(name: String, value: String) {
            sb.append("  <setting id=\"").append(id++).append("\" name=\"").append(name)
                .append("\" value=\"").append(value.replace("&", "&amp;").replace("\"", "&quot;"))
                .append("\" package=\"android\" defaultValue=\"").append(value.equals("true", true)).append("\" defaultSysSet=\"true\" tag=\"tornaco\" />\n")
        }
        add("PREF_CLEAN_UP_ON_TASK_REMOVED", Prefs.getBool(Prefs.KEY_SWIPE_ENABLED, false).toString())
        add("PREF_BG_TASK_CLEAN_UP_SKIP_FOREGROUND", Prefs.getBool(Prefs.KEY_RUN_KEEP_FG, true).toString())
        add("PREF_BG_TASK_CLEAN_UP_SKIP_NOTIFICATION", Prefs.getBool(Prefs.KEY_RUN_KEEP_NOTIF, false).toString())
        add("PREF_BG_TASK_CLEAN_UP_SKIP_WHEN_HAS_RECENT_TASK", Prefs.getBool(Prefs.KEY_RUN_KEEP_RECENT, false).toString())
        add("PREF_BG_TASK_CLEAN_UP_SKIP_AUDIO_FOCUSED", Prefs.getBool(Prefs.KEY_RUN_KEEP_AUDIO, false).toString())
        add("PREF_PROTECTED_WHITE_LIST_ENABLED", Prefs.getBool(Prefs.KEY_GLOBAL_WHITELIST, true).toString())
        add("PREF_AUTO_CONFIG_NEW_INSTALLED_APPS_ENABLED", Prefs.getBool(Prefs.KEY_AUTO_CONFIG, false).toString())
        add("PREF_SHOW_BG_RESTRICT_APPS_NOTIFICATION_ENABLED", Prefs.getBool(Prefs.KEY_RUN_SHOW_NOTIF, false).toString())
        add("PREF_BG_TASK_CLEAN_UP_DELAY_MILLS", (Prefs.getInt(Prefs.KEY_LOCK_DELAY, 5) * 60000L).toString())
        add("PREF_START_BLOCKER_ENABLED", Features.isEnabled("后台启动").toString())
        add("PREF_BG_RESTRICT_ENABLED", Features.isEnabled("后台运行限制").toString())
        add("PREF_WAKELOCK_BLOCKER_ENABLED", WakeLocks.isEnabled().toString())
        sb.append("</settings>\n")
        return sb.toString()
    }

    fun exportOfficialZip(): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            fun add(name: String, content: String) {
                z.putNextEntry(ZipEntry(name)); z.write(content.toByteArray(Charsets.UTF_8)); z.closeEntry()
            }
            add("bg_restrict_pkgs.xml", setXml(filePkgs("/data/system/thanox_x/bg_restrict")))
            add("start_blocking_pkgs.xml", setXml(filePkgs("/data/system/thanox_x/autostart_block")))
            add("clean_up_on_task_removed_pkgs.xml", setXml(Prefs.taskClean()))
            add("blocked_wakelocks.xml", setXml(wakeLockLines()))
            add("op_reminding_pkgs.xml", setXml(filePkgs("/data/system/thanox_x/perm_notify")))
            add("screen_on_notification_pkgs.xml", setXml(filePkgs("/data/system/thanox_x/notif_wake_apps")))
            add("smart_freeze_pkgs.xml", setXml(Prefs.freeze()))
            add("app_lock_pkgs.xml", setXml(Prefs.applockLocal()))
            add("thanos.xml", settingsXml())
        }
        return bos.toByteArray()
    }

    /** 返回 true 表示成功，false 表示解析失败。 */
    fun import(json: String): Boolean {
        return try {
            val o = JSONObject(json)
            o.optJSONArray("allow")?.let { arr ->
                val set = HashSet<String>()
                for (i in 0 until arr.length()) set.add(arr.optString(i))
                Prefs.setAllow(set)
            }
            o.optJSONArray("taskClean")?.let { arr ->
                val set = HashSet<String>()
                for (i in 0 until arr.length()) set.add(arr.optString(i))
                Prefs.setTaskClean(set)
            }
            o.optJSONArray("bootAllow")?.let { arr ->
                val set = HashSet<String>()
                for (i in 0 until arr.length()) set.add(arr.optString(i))
                Prefs.setBootAllow(set)
            }
            o.optJSONArray("bootBlock")?.let { arr ->
                val set = HashSet<String>()
                for (i in 0 until arr.length()) set.add(arr.optString(i))
                Rules.setBootBlocked(set)
            }
            // 兼容旧格式：旧「restricted」→ 任务清理名单
            if (!o.has("taskClean")) o.optJSONArray("restricted")?.let { arr ->
                val set = HashSet<String>()
                for (i in 0 until arr.length()) set.add(arr.optString(i))
                Prefs.setTaskClean(set)
            }
            val s = o.optJSONObject("settings")
            if (s != null) {
                if (s.has(Prefs.KEY_LOCK_ENABLED)) Prefs.putBool(Prefs.KEY_LOCK_ENABLED, s.optBoolean(Prefs.KEY_LOCK_ENABLED))
                if (s.has(Prefs.KEY_LOCK_DELAY)) Prefs.putInt(Prefs.KEY_LOCK_DELAY, s.optInt(Prefs.KEY_LOCK_DELAY, 5))
                if (s.has(Prefs.KEY_SWIPE_ENABLED)) Prefs.putBool(Prefs.KEY_SWIPE_ENABLED, s.optBoolean(Prefs.KEY_SWIPE_ENABLED))
                if (s.has(Prefs.KEY_BOOT_REPLAY)) Prefs.putBool(Prefs.KEY_BOOT_REPLAY, s.optBoolean(Prefs.KEY_BOOT_REPLAY, true))
            }
            val prof = o.optJSONArray("profiles")
            if (prof != null) Prefs.putStr(Prefs.KEY_PROFILES, prof.toString())
            o.optJSONArray("appsets")?.let { Prefs.putStr(Prefs.KEY_APPSETS, it.toString()) }
            true
        } catch (_: Throwable) {
            false
        }
    }
}
