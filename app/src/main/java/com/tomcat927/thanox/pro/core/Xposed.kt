package com.tomcat927.thanox.pro.core

import android.app.ActivityManager
import android.content.Context

/**
 * 与 system_server 里 Xposed hook 的数据桥（纯 hook，不依赖 root / Shizuku）。
 *
 * 请求：把魔数/序号/操作码写进 ActivityManager.MemoryInfo 的字段后调用
 * getMemoryInfo(m)（本机 system_server 的 ActivityManagerService.getMemoryInfo
 * 已被 hook），hook 在调用前读取并在 system_server 里执行。
 * 结果：hook 写 /data/system/thanox/xposed_out（首行为 seq），app 读回并校验 seq。
 */
object Xposed {
    private const val OUT = "/data/system/thanox/xposed_out"
    private const val MAGIC = 0x5448414E4F58L
    private var next = 0L

    fun request(ctx: Context, op: String, arg: Long = 0L): String? {
        next++
        val now = try { System.currentTimeMillis() } catch (_: Throwable) { 0L }
        val seq = now * 64L + (next and 63L)
        val seqStr = seq.toString()
        val code = when (op) {
            "proc" -> 1L
            "ping" -> 2L
            else -> 99L
        }
        val f = java.io.File(OUT)
        var tries = 0
        var dbg = ""
        while (tries < 12) {
            try {
                val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                if (am == null) return null
                val m = ActivityManager.MemoryInfo()
                setLong(m, "visibleAppThreshold", MAGIC)
                setLong(m, "secondaryServerThreshold", seq)
                setLong(m, "foregroundAppThreshold", code)
                setLong(m, "hiddenAppThreshold", arg)
                am.getMemoryInfo(m)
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
        return null
    }

    private fun setLong(o: Any, name: String, v: Long) {
        try {
            val fld = o.javaClass.getField(name)
            fld.setLong(o, v)
        } catch (_: Throwable) {
        }
    }
}
