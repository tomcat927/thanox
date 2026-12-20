package com.tomcat927.thanox.pro.core

import android.content.Context

/**
 * 与 system_server 里 Xposed hook 的数据桥（纯 hook，不依赖 root / Shizuku）。
 *
 * 本机（JetBrains 模拟 Android）实测：应用侧 ActivityManager/PackageManager/AppOps/
 * 广播/startActivity/剪贴板 等调用都不会进入被 hook 的 system_server 方法，因此不能用
 * binder 参数捎带请求。改用文件邮箱 + hook 侧轮询：
 *  - app 把请求写到自己的 files/xposed_req（"seq|op|arg"，纯 ASCII），并把 files 目录与
 *    文件 chmod 成 system_server 可读（0711/0644；app 数据目录默认 0700/0660 会被 DAC 挡住）；
 *  - system_server 里的 XposedServer 起后台线程每 100ms 轮询该文件，发现新 seq 就执行 op，
 *    把结果写 /data/system/thanox/xposed_out（首行 seq）；
 *  - app 轮询读回该文件（appdomain 可读 system_data_file）。
 */
object Xposed {
    private const val OUT = "/data/system/thanox/xposed_out"
    private const val REQ_NAME = "xposed_req"
    private var next = 0L

    fun request(ctx: Context, op: String, arg: String = ""): String? {
        next++
        val now = try { System.currentTimeMillis() } catch (_: Throwable) { 0L }
        val seq = now * 64L + (next and 63L)
        val seqStr = seq.toString()
        val payload = "$seqStr|$op|$arg"
        val dir = ctx.filesDir
        val reqFile = java.io.File(dir, REQ_NAME)
        try {
            if (!reqFile.exists()) {
                val root = dir.parentFile
                if (root != null) chmod(root.absolutePath, "0711")
                chmod(dir.absolutePath, "0711")
            }
            reqFile.writeText(payload)
            chmod(reqFile.absolutePath, "0644")
            // 外部文件目录也写一份（模拟环境 /data/data 可能对 system_server 不可见）
            try {
                val ext = ctx.getExternalFilesDir(null)
                if (ext != null) {
                    val f2 = java.io.File(ext, REQ_NAME)
                    f2.writeText(payload)
                    chmod(ext.absolutePath, "0771")
                    chmod(f2.absolutePath, "0644")
                }
            } catch (_: Throwable) { }
        } catch (t: Throwable) {
            try { Prefs.putStr("xposed_dbg", "write:" + (t.message ?: "?")) } catch (_: Throwable) { }
            return null
        }
        val f = java.io.File(OUT)
        var i = 0
        while (i < 40) {
            try { Thread.sleep(40) } catch (_: Throwable) { }
            val t = try {
                if (f.exists() && f.canRead()) f.readText() else null
            } catch (_: Throwable) { null }
            if (t != null && t.startsWith("$seqStr\n")) return t.substring(seqStr.length + 1)
            i++
        }
        try { Prefs.putStr("xposed_dbg", "nores 40 seq=$seqStr") } catch (_: Throwable) { }
        return null
    }

    private fun chmod(path: String, mode: String) {
        try {
            Runtime.getRuntime().exec(arrayOf("/system/bin/chmod", mode, path)).waitFor()
        } catch (_: Throwable) {
        }
    }
}
