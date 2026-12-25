package com.tomcat927.thanox.pro.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * 场景/Profile：某个触发条件下对一组 App 执行某动作。
 * trigger: screen_off（灭屏）| charging（充电）| foreground（指定前台 App）
 * action:  restrict（压）| allow（放）| cleanup（强停）
 */
data class Profile(
    val id: String,
    val name: String,
    val trigger: String,
    val foregroundPkg: String,
    val action: String,
    val pkgs: List<String>,
    val actions: List<String> = emptyList(),
    val condition: String = "",   // 附加条件：""|charging|!charging|screenOn|!screenOn
    val enabled: Boolean = true
)

object Profiles {
    fun load(): List<Profile> {
        val out = ArrayList<Profile>()
        val arr = try {
            JSONArray(Prefs.getStr(Prefs.KEY_PROFILES, "[]"))
        } catch (_: Throwable) {
            JSONArray()
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pk = ArrayList<String>()
            val pa = o.optJSONArray("pkgs") ?: JSONArray()
            for (j in 0 until pa.length()) pk.add(pa.optString(j))
            out.add(
                Profile(
                    id = o.optString("id"),
                    name = o.optString("name"),
                    trigger = o.optString("trigger", "screen_off"),
                    foregroundPkg = o.optString("foregroundPkg", ""),
                    action = o.optString("action", "cleanup"),
                    pkgs = pk,
                    actions = run {
                        val aa = o.optJSONArray("actions")
                        val l = ArrayList<String>()
                        if (aa != null) for (i2 in 0 until aa.length()) l.add(aa.optString(i2))
                        l
                    },
                    condition = o.optString("condition", ""),
                    enabled = o.optBoolean("enabled", true)
                )
            )
        }
        return out
    }

    fun save(list: List<Profile>) {
        val arr = JSONArray()
        for (p in list) {
            val o = JSONObject()
            o.put("id", p.id)
            o.put("name", p.name)
            o.put("trigger", p.trigger)
            o.put("foregroundPkg", p.foregroundPkg)
            o.put("action", p.action)
            o.put("pkgs", JSONArray(p.pkgs))
            o.put("actions", JSONArray(p.actions))
            o.put("condition", p.condition)
            o.put("enabled", p.enabled)
            arr.put(o)
        }
        Prefs.putStr(Prefs.KEY_PROFILES, arr.toString())
    }

    fun add(p: Profile) {
        val l = load().toMutableList()
        l.add(p)
        save(l)
    }

    fun remove(id: String) {
        save(load().filter { it.id != id })
    }

    fun update(p: Profile) {
        save(load().map { if (it.id == p.id) p else it })
    }
}
