package com.tomcat927.thanox.pro.core

import android.app.ActivityManager
import android.content.Context

/**
 * 与 system_server 里 Xposed hook 的数据桥（纯 hook，不依赖 root / Shizuku）。
 * 请求写到 app 自己的 SharedPreferences（hook 可读），触发系统服务 call，
 * 再读 hook 写回 /data/system/thanox/xposed_out 的结果（带 seq 校验）。
 */
object Xposed {
    private const val KEY_REQ = "xposed_req"
    private const val OUT = "/data/system/thanox/xposed_out"
    private var next = 0

    /** 发送一次请求并等 hook 写回结果；超时或 hook 未装时返回 null。 */
    fun request(ctx: Context, op: String, arg: String = ""): String? {
        next++
        val seq = "${System.currentTimeMillis()}x$next"
        try {
            Prefs.putStr(KEY_REQ, "$seq|$op|$arg")
        } catch (_: Throwable) {
            return null
        }
        val f = java.io.File(OUT)
        var tries = 0
        while (tries < 24) {
            try {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                if (am != null) am.getMemoryInfo(ActivityManager.MemoryInfo())
            } catch (_: Throwable) {
            }
            Thread.sleep(if (tries < 2) 5 else 25)
            val t = try {
                if (f.exists() && f.canRead()) f.readText() else null
            } catch (_: Throwable) { null }
            if (t != null && t.startsWith("$seq\n")) return t.substring(seq.length + 1)
            tries++
        }
        return null
    }
}
