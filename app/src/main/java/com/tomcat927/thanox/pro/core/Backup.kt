package com.tomcat927.thanox.pro.core

import org.json.JSONArray
import org.json.JSONObject

/** 配置导入/导出（JSON 文本，便于跨机迁移 58 个 appops 等）。 */
object Backup {

    fun export(): String {
        val o = JSONObject()
        o.put("version", 1)
        o.put("app", "Thanox")
        o.put("restricted", JSONArray(Prefs.restricted().toList()))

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
        return o.toString(2)
    }

    /** 返回 true 表示成功，false 表示解析失败。 */
    fun import(json: String): Boolean {
        return try {
            val o = JSONObject(json)
            val rest = o.optJSONArray("restricted")
            if (rest != null) {
                val set = HashSet<String>()
                for (i in 0 until rest.length()) set.add(rest.optString(i))
                Prefs.setRestricted(set)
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
            true
        } catch (_: Throwable) {
            false
        }
    }
}
