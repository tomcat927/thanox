package com.tomcat927.thanox.pro.core

import org.json.JSONArray
import org.json.JSONObject

/** 微信代收/通知监听记录（环形缓冲，最新在前）。 */
object NotifLog {
    private const val MAX = 200

    fun append(pkg: String, title: String, text: String) {
        try {
            val arr = JSONArray(Prefs.getStr(Prefs.KEY_WECHAT_LOG, "[]"))
            val o = JSONObject()
                .put("t", System.currentTimeMillis())
                .put("pkg", pkg)
                .put("title", title)
                .put("text", text)
            arr.put(o)
            while (arr.length() > MAX) arr.remove(0)
            Prefs.putStr(Prefs.KEY_WECHAT_LOG, arr.toString())
        } catch (_: Throwable) { }
    }

    /** 返回格式化行（最新在前）："HH:mm  [pkg] title: text"。 */
    fun recent(limit: Int = 100): List<String> {
        val out = ArrayList<String>()
        try {
            val arr = JSONArray(Prefs.getStr(Prefs.KEY_WECHAT_LOG, "[]"))
            val df = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
            for (i in arr.length() - 1 downTo 0) {
                if (out.size >= limit) break
                val o = arr.optJSONObject(i) ?: continue
                val ts = df.format(java.util.Date(o.optLong("t", 0L)))
                val pkg = o.optString("pkg")
                val title = o.optString("title")
                val text = o.optString("text")
                out.add("$ts  [$pkg]  $title: $text")
            }
        } catch (_: Throwable) { }
        return out
    }
}
