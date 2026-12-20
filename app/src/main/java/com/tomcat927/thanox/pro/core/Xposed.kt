package com.tomcat927.thanox.pro.core

import android.app.ActivityManager
import android.content.Context

/**
 * 与 system_server 里 Xposed hook 的数据桥（纯 hook，不依赖 root / Shizuku）。
 *
 * 通道设计要点：本机 app 数据目录为 0700（system_server 受 DAC 限制无法读取），
 * 因此请求不落盘，而是通过 binder 参数“捎带”给 hook：
 *  - app 调用 ActivityManager.getProcessMemoryInfo(int[])，数组内容编码为
 *    [MAGIC, <payload 每个字符>, 0]，payload = "seq|op|arg"；
 *  - system_server 的 ActivityManagerService.getProcessMemoryInfo 已被 hook，
 *    在调用前解析该数组并执行 op，然后 setResult(null) 跳过原实现；
 *  - 结果写到 /data/system/thanox/xposed_out（首行为 seq），app 读回校验。
 */
object Xposed {
    private const val OUT = "/data/system/thanox/xposed_out"
    private const val MAGIC = 0x54484E58 // 'THNX'
    private var next = 0L

    fun request(ctx: Context, op: String, arg: String = ""): String? {
        next++
        val now = try { System.currentTimeMillis() } catch (_: Throwable) { 0L }
        val seq = now * 64L + (next and 63L)
        val seqStr = seq.toString()
        val payload = "$seqStr|$op|$arg"
        val arr = IntArray(payload.length + 2)
        arr[0] = MAGIC
        for (i in payload.indices) arr[i + 1] = payload[i].toInt()
        arr[payload.length + 1] = 0
        val f = java.io.File(OUT)
        var tries = 0
        var dbg = ""
        while (tries < 12) {
            try {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                if (am == null) return null
                am.getProcessMemoryInfo(arr)
                dbg = "called"
            } catch (t: Throwable) {
                dbg = "ex:" + (t.message ?: "?")
                break
            }
            val t = try {
                if (f.exists() && f.canRead()) f.readText() else null
            } catch (_: Throwable) { null }
            if (t != null && t.startsWith("$seqStr\n")) return t.substring(seqStr.length + 1)
            tries++
        }
        try { Prefs.putStr("xposed_dbg", dbg + " tries=$tries seq=$seqStr") } catch (_: Throwable) { }
        return null
    }
}
