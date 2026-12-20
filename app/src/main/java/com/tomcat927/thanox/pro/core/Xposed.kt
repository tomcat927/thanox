package com.tomcat927.thanox.pro.core

import android.content.Context

/**
 * 与 system_server 里 Xposed hook 的数据桥（纯 hook，不依赖 root / Shizuku）。
 *
 * 本机（JetBrains 模拟 Android）实测：应用侧 ActivityManager/PackageManager/AppOps/
 * 广播/startActivity/剪贴板 等调用都不会进入被 hook 的 system_server 方法；且 pm-proxy
 * （相当于 system_server）对 /data/data 的用户数据读取受限。因此采用：
 *  - 只读数据（进程列表等）：hook 侧后台线程周期性采集 /proc 并写
 *    /data/system/thanox/xposed_out（首行 `auto<epochMs>`），app 直接读取该文件
 *    （appdomain 可读 system_data_file），无需 app→hook 请求；
 *  - 需要参数的操作：app 把请求写到自己的 files/xposed_req 并 chmod 为 system_server
 *    可读（0711/0644），hook 通过 /proc/<appPid>/root/... 路径轮询读取（见 XposedServer）。
 */
object Xposed {
    private const val OUT = "/data/system/thanox/xposed_out"
    private const val REQ_NAME = "xposed_req"
    private var next = 0L

    /** 读 hook 周期生成的快照（首行 auto<epochMs> 或序号），要求 15 秒内新鲜。 */
    private fun readSnapshot(timeoutMs: Long): String? {
        val f = java.io.File(OUT)
        val start = try { System.currentTimeMillis() } catch (_: Throwable) { 0L }
        while (true) {
            val now = try { System.currentTimeMillis() } catch (_: Throwable) { start }
            val t = try {
                if (f.exists() && f.canRead()) f.readText() else null
            } catch (_: Throwable) { null }
            if (t != null && t.contains("\n")) {
                val first = t.substringBefore("\n")
                var fresh = false
                if (first.startsWith("auto")) {
                    val ts = first.substring(4).toLongOrNull()
                    fresh = ts != null && now >= ts && now - ts < 15000
                } else {
                    // 请求响应：seq=epochMs*64+...，粗略判定 15 秒内
                    val seq = first.toLongOrNull()
                    fresh = seq != null && now > 0 && (now * 64L - seq) in 0..(15000L * 64L)
                }
                if (fresh) return t.substring(first.length + 1)
            }
            if (now - start > timeoutMs) return null
            try { Thread.sleep(50) } catch (_: Throwable) { }
        }
    }

    fun request(ctx: Context, op: String, arg: String = ""): String? {
        // 只读数据：直接读 hook 周期快照
        if (op == "proc" || op == "ping") {
            return readSnapshot(3500)
        }
        // 需要参数的请求：文件邮箱（hook 轮询 /proc/<appPid>/root/... 读取）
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
        } catch (t: Throwable) {
            try { Prefs.putStr("xposed_dbg", "write:" + (t.message ?: "?")) } catch (_: Throwable) { }
            return null
        }
        val f = java.io.File(OUT)
        var i = 0
        while (i < 40) {
            try { Thread.sleep(50) } catch (_: Throwable) { }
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
