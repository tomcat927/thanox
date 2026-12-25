package com.tomcat927.thanox.pro.core

import org.json.JSONArray
import org.json.JSONObject

/** 运行日志（环形缓冲，最多 300 条，JSON 存 SharedPreferences）。 */
object Stats {
    private const val MAX = 300

    fun log(msg: String) {
        try {
            if (Prefs.getBool(Prefs.KEY_ECO_SAVER, false)) return
            val arr = JSONArray(Prefs.getStr(Prefs.KEY_STATS, "[]"))
            arr.put(JSONObject().put("t", System.currentTimeMillis()).put("m", msg))
            while (arr.length() > MAX) arr.remove(0)
            Prefs.putStr(Prefs.KEY_STATS, arr.toString())
        } catch (_: Throwable) {
        }
    }

    /** 返回 (时间戳, 文本)，最新在前。 */
    fun recent(): List<Pair<Long, String>> {
        val out = ArrayList<Pair<Long, String>>()
        try {
            val arr = JSONArray(Prefs.getStr(Prefs.KEY_STATS, "[]"))
            for (i in arr.length() - 1 downTo 0) {
                val o = arr.optJSONObject(i) ?: continue
                out.add(o.optLong("t", 0L) to o.optString("m", ""))
            }
        } catch (_: Throwable) {
        }
        return out
    }

    fun clear() {
        Prefs.putStr(Prefs.KEY_STATS, "[]")
    }
}
