package com.tomcat927.thanox.pro.core

import android.app.ActivityManager
import android.content.Context

/**
 * 与 system_server 里 Xposed hook 的数据桥（纯 hook，不依赖 root / Shizuku）。
 *
 * 请求不落盘（本机 app 数据目录为 0700，system_server 受 DAC 限制读不到），而是
 * 通过 binder 参数“捎带”给 hook：
 *  1) 首选 ActivityManager.killBackgroundProcesses(payload)，payload 以 "THX|"
 *     开头（hook 识别后 setResult(null) 跳过真正杀进程）；payload = THX|seq|op|arg。
 *  2) 回退 ActivityManager.getProcessMemoryInfo(int[])，数组 = [MAGIC, payload chars, 0]。
 * 结果：hook 写 /data/system/thanox/xposed_out（首行为 seq），app 读回并校验。
 */
object Xposed {
    private const val OUT = "/data/system/thanox/xposed_out"
    private const val MAGIC = 0x54484E58 // 'THNX'
    private const val PREFIX = "THX|"
    private const val ACTION_REQ = "com.tomcat927.thanox.pro.XREQ"
    private const val EXTRA_REQ = "req"
    private var next = 0L

    fun request(ctx: Context, op: String, arg: String = ""): String? {
        next++
        val now = try { System.currentTimeMillis() } catch (_: Throwable) { 0L }
        val seq = now * 64L + (next and 63L)
        val seqStr = seq.toString()
        val payload = "$PREFIX$seqStr|$op|$arg"
        val f = java.io.File(OUT)
        var dbg = ""

        // 通道 S：startActivity(Intent) —— 应用启动 Activity 必然经过 system_server 的
        // ActivityTaskManagerService（既有 OpenAppAskHook 可证），hook 读到 payload 后 setResult(0)
        // 跳过真正启动（Intent 指向不存在的组件，若 hook 未命中只会抛 ActivityNotFound 被吞掉）。
        try {
            val it = android.content.Intent(ACTION_REQ)
            it.setClassName(ctx.packageName, "com.tomcat927.thanox.pro.NoSuchActivity")
            it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            it.putExtra(EXTRA_REQ, payload)
            try { ctx.startActivity(it) } catch (_: Throwable) { }
            val r = waitOut(f, seqStr, 10, 15)
            if (r != null) return r
            dbg += "sa=nores;"
        } catch (t: Throwable) {
            dbg += "sa:" + (t.message ?: "?") + ";"
        }

        // 通道 C：剪贴板（ClipboardService$ClipboardImpl.setPrimaryClip(ClipData,...)）
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("thanox", payload))
                val r = waitOut(f, seqStr, 6, 15)
                if (r != null) return r
                dbg += "clip=nores;"
            }
        } catch (t: Throwable) {
            dbg += "clip:" + (t.message ?: "?") + ";"
        }

        // 通道 A：显式广播 sendBroadcast(Intent)，hook 在 AMS.broadcastIntent 读 extras 里的 payload。
        // 广播必然经过 system_server，是应用侧最可靠的触发方式。
        try {
            val intent = android.content.Intent(ACTION_REQ)
            intent.setPackage(ctx.packageName)
            intent.putExtra(EXTRA_REQ, payload)
            ctx.sendBroadcast(intent)
            val r = waitOut(f, seqStr, 10, 15)
            if (r != null) return r
            dbg += "bc=nores;"
        } catch (t: Throwable) {
            dbg += "bc:" + (t.message ?: "?") + ";"
        }

        // 通道 0：AppOpsManager.noteOpNoThrow(String op, int uid, String packageName)
        // 包名参数捎带 payload；AppOpsService 的 hook 在 system_server 侧实测会收到应用调用。
        try {
            val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as? android.app.AppOpsManager
            if (appOps != null) {
                appOps.noteOpNoThrow("android:wake_lock", android.os.Process.myUid(), payload)
                val r = waitOut(f, seqStr, 8, 20)
                if (r != null) return r
                dbg += "appops=nores;"
            }
        } catch (t: Throwable) {
            dbg += "appops:" + (t.message ?: "?") + ";"
        }

        // 通道 1：PackageManager.getApplicationInfo(String)（包查询走 system_server，hook 可靠）
        try {
            val pm = ctx.packageManager
            try { pm.getApplicationInfo(payload, 0) } catch (_: Throwable) { }
            val r = waitOut(f, seqStr, 8, 20)
            if (r != null) return r
            dbg += "pm=nores;"
        } catch (t: Throwable) {
            dbg += "pm:" + (t.message ?: "?") + ";"
        }

        // 通道 1：killBackgroundProcesses(String)
        var err1 = ""
        try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am != null) {
                am.killBackgroundProcesses(payload)
                val r = waitOut(f, seqStr, 6, 20)
                if (r != null) return r
                dbg += "kbg=nores;"
            } else {
                err1 = "amnull"
            }
        } catch (t: Throwable) {
            err1 = "kbg:" + (t.message ?: "?")
            dbg += err1 + ";"
        }

        // 通道 2：getProcessMemoryInfo(int[])
        try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am != null) {
                val arr = IntArray(payload.length + 2)
                arr[0] = MAGIC
                for (i in payload.indices) arr[i + 1] = payload[i].toInt()
                arr[payload.length + 1] = 0
                am.getProcessMemoryInfo(arr)
                val r = waitOut(f, seqStr, 6, 20)
                if (r != null) return r
                dbg += "gpm=nores;"
            }
        } catch (t: Throwable) {
            dbg += "gpm:" + (t.message ?: "?") + ";"
        }
        try { Prefs.putStr("xposed_dbg", dbg + " seq=$seqStr") } catch (_: Throwable) { }
        return null
    }

    private fun waitOut(f: java.io.File, seqStr: String, tries: Int, sleepMs: Long): String? {
        var i = 0
        while (i < tries) {
            try { Thread.sleep(sleepMs) } catch (_: Throwable) { }
            val t = try {
                if (f.exists() && f.canRead()) f.readText() else null
            } catch (_: Throwable) { null }
            if (t != null && t.startsWith("$seqStr\n")) return t.substring(seqStr.length + 1)
            i++
        }
        return null
    }
}
