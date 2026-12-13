package com.tomcat927.thanox.pro.core

import org.json.JSONArray
import org.json.JSONObject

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
