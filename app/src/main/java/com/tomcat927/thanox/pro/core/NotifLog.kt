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

    /** 清空全部记录。 */
    fun clear() {
        try { Prefs.putStr(Prefs.KEY_WECHAT_LOG, "[]") } catch (_: Throwable) { }
    }

    /** 删除匹配的一条记录（按 t+pkg+title+text，仅删第一条匹配）。 */
    fun remove(target: NEntry) {
        try {
            val arr = JSONArray(Prefs.getStr(Prefs.KEY_WECHAT_LOG, "[]"))
            val out = JSONArray()
            var removed = false
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val same = !removed &&
                    o.optLong("t", 0L) == target.timeMs &&
                    o.optString("pkg") == target.pkg &&
                    o.optString("title") == target.title &&
                    o.optString("text") == target.text
                if (same) { removed = true; continue }
                out.put(o)
            }
            Prefs.putStr(Prefs.KEY_WECHAT_LOG, out.toString())
        } catch (_: Throwable) { }
    }

    /** 返回格式化行（最新在前）："HH:mm  [pkg] title: text"。 */
    fun recent(limit: Int = 100): List<String> {
        return entries(limit).map { e ->
            val df = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
            "${df.format(java.util.Date(e.timeMs))}  [${e.pkg}]  ${e.title}: ${e.text}"
        }
    }

    data class NEntry(val timeMs: Long, val pkg: String, val title: String, val text: String)

    /** 结构化条目（最新在前）。 */
    fun entries(limit: Int = 200): List<NEntry> {
        val out = ArrayList<NEntry>()
        try {
            val arr = JSONArray(Prefs.getStr(Prefs.KEY_WECHAT_LOG, "[]"))
            for (i in arr.length() - 1 downTo 0) {
                if (out.size >= limit) break
                val o = arr.optJSONObject(i) ?: continue
                out.add(NEntry(o.optLong("t", 0L), o.optString("pkg"), o.optString("title"), o.optString("text")))
            }
        } catch (_: Throwable) { }
        return out
    }
}
