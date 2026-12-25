package com.tomcat927.thanox.pro.core

import org.json.JSONArray
import org.json.JSONObject

/** 应用集：把多个 App 分组，便于整组套用白名单/任务清理/清理。持久化为 JSON。 */
data class AppSet(val name: String, val pkgs: MutableSet<String>)

object AppSets {

    fun load(): MutableList<AppSet> {
        val out = ArrayList<AppSet>()
        try {
            val arr = JSONArray(Prefs.getStr(Prefs.KEY_APPSETS, "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "")
                if (name.isBlank()) continue
                val set = HashSet<String>()
                val pa = o.optJSONArray("pkgs")
                if (pa != null) for (j in 0 until pa.length()) set.add(pa.optString(j))
                out.add(AppSet(name, set))
            }
        } catch (_: Throwable) {
        }
        return out
    }

    fun save(list: List<AppSet>) {
        val arr = JSONArray()
        for (g in list) {
            val o = JSONObject()
            o.put("name", g.name)
            o.put("pkgs", JSONArray(g.pkgs.toList()))
            arr.put(o)
        }
        Prefs.putStr(Prefs.KEY_APPSETS, arr.toString())
    }

    fun create(name: String): Boolean {
        val n = name.trim()
        if (n.isBlank()) return false
        val list = load()
        if (list.any { it.name == n }) return false
        list.add(AppSet(n, HashSet()))
        save(list)
        return true
    }

    fun remove(name: String) {
        val list = load().filterNot { it.name == name }
        save(list)
    }

    fun addMember(name: String, pkg: String) {
        val list = load()
        list.firstOrNull { it.name == name }?.pkgs?.add(pkg)
        save(list)
    }

    fun removeMember(name: String, pkg: String) {
        val list = load()
        list.firstOrNull { it.name == name }?.pkgs?.remove(pkg)
        save(list)
    }
}
