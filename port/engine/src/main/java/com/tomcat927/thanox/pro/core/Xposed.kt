package com.tomcat927.thanox.pro.core

import android.content.Context

/**
 * 与 system_server 里 Xposed hook 的数据桥（纯 hook，不依赖 root / Shizuku）。
 *
 * 本机（JetBrains 模拟 Android）中每个进程拥有隔离的快照文件系统，app 与 system_server
 * 互相看不到对方新建的文件，因此文件/预共享内存均不可用。最终采用与官方 Thanox 相同的
 * 方案：system_server hook 通过 ServiceManager 注册 Binder 服务 `thanox_xposed`，app 使用
 * 反射拿到 IBinder 后直接 transact 发请求、Parcel 读结果（进程数据在 system_server 侧采集）。
 */
object Xposed {
    private const val SERVICE = "thanox_xposed"
    private const val OUT = "/data/system/thanox_x/xposed_out"
    private const val MAGIC_INT = 0x54484E58
    private var next = 0L

    /** 在 system_server 内执行 service dumps（binder dump），失败返回 null。 */
    fun dumpsys(service: String, vararg args: String): String? {
        val sb = StringBuilder(service)
        for (a in args) { sb.append('|'); sb.append(a) }
        return try { request(Prefs.appCtx, "dumpsys", sb.toString()) } catch (_: Throwable) { null }
    }

    fun packages(kind: String = "all"): String? =
        try { request(Prefs.appCtx, "pkgmap", kind) } catch (_: Throwable) { null }

    fun appOpsGet(pkg: String, op: String): String? =
        try { request(Prefs.appCtx, "appopsget", "$pkg|$op") } catch (_: Throwable) { null }

    fun standbyGet(pkg: String): String? =
        try { request(Prefs.appCtx, "standbyget", pkg) } catch (_: Throwable) { null }

    fun launch(pkg: String): String? =
        try { request(Prefs.appCtx, "launch", pkg) } catch (_: Throwable) { null }

    fun pkgState(pkg: String): String? =
        try { request(Prefs.appCtx, "pkgstate", pkg) } catch (_: Throwable) { null }

    fun globalGet(key: String): String? =
        try { request(Prefs.appCtx, "globalget", key) } catch (_: Throwable) { null }

    fun globalSet(key: String, value: String): String? =
        try { request(Prefs.appCtx, "globalset", "$key|$value") } catch (_: Throwable) { null }

    fun propGet(key: String): String? =
        try { request(Prefs.appCtx, "propget", key) } catch (_: Throwable) { null }

    fun propSet(key: String, value: String): String? =
        try { request(Prefs.appCtx, "propset", "$key|$value") } catch (_: Throwable) { null }

    fun reboot(): String? =
        try { request(Prefs.appCtx, "reboot") } catch (_: Throwable) { null }

    fun sysStat(kind: String): String? =
        try { request(Prefs.appCtx, "sysstat", kind) } catch (_: Throwable) { null }

    fun killPid(pid: Int): String? =
        try { request(Prefs.appCtx, "killpid", pid.toString()) } catch (_: Throwable) { null }

    fun stopService(component: String): String? =
        try { request(Prefs.appCtx, "stopservice", component) } catch (_: Throwable) { null }

    fun request(ctx: Context, op: String, arg: String = ""): String? {
        next++
        val now = try { System.currentTimeMillis() } catch (_: Throwable) { 0L }
        val seq = now * 64L + (next and 63L)
        val seqStr = seq.toString()
        val payload = "$seqStr|$op|$arg"
        val r = binderRequest(payload)
        if (r != null && r.startsWith("$seqStr\n")) return r.substring(seqStr.length + 1)
        // 兜底：读 hook 周期生成的快照（若可读）
        if (op == "proc" || op == "ping") {
            return readSnapshot(1200)
        }
        try { Prefs.putStr("xposed_dbg", "binder=null op=$op") } catch (_: Throwable) { }
        return null
    }

    private fun binderRequest(payload: String): String? {
        try {
            val sm = Class.forName("android.os.ServiceManager")
            val getService = sm.getMethod("getService", String::class.java)
            val ib = getService.invoke(null, "activity") as? android.os.IBinder ?: return null
            val data = android.os.Parcel.obtain()
            val reply = android.os.Parcel.obtain()
            try {
                data.writeString(payload)
                if (!ib.transact(MAGIC_INT, data, reply, 0)) return null
                return reply.readString()
            } finally {
                try { reply.recycle() } catch (_: Throwable) { }
                try { data.recycle() } catch (_: Throwable) { }
            }
        } catch (t: Throwable) {
            try { Prefs.putStr("xposed_dbg", "binder:" + (t.message ?: "?")) } catch (_: Throwable) { }
            return null
        }
    }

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
                    val sq = first.toLongOrNull()
                    fresh = sq != null && now > 0 && (now * 64L - sq) in 0..(15000L * 64L)
                }
                if (fresh) return t.substring(first.length + 1)
            }
            if (now - start > timeoutMs) return null
            try { Thread.sleep(50) } catch (_: Throwable) { }
        }
    }
}
