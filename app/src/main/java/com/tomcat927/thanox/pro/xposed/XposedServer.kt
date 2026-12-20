package com.tomcat927.thanox.pro.xposed

import android.os.SystemClock
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * app ↔ system_server 的纯 Xposed 数据通道（不依赖 root / Shizuku）。
 *
 * 通道设计（依据本机 SELinux 策略实测）：
 *  - app 用 SharedPreferences 写 `xposed_req = seq|op|arg`（Prefs.putStr → thanox_prefs.xml），
 *    再调用 ActivityManager.getMemoryInfo() 触发本 hook；
 *  - hook 在 system_server（uid 1000）读取 app 的 shared_prefs 文件
 *    （SELinux 允许 system_server 读写 app_data_file）；
 *  - 结果写到 /data/system/thanox/xposed_out（appdomain 允许读 system_data_file）。
 *
 * 当前 op：
 *  - proc：直接读 /proc 采集进程表（pid/uid/elapsed/oom/pss/utime/stime/name），
 *    行格式 `P|pid|uid|elapsedSec|oomAdj|pssKb|utime|stime|name`。
 *  - ping：连通性探测，返回 ok。
 */
object XposedServer {
    private const val PREFS = "/data/data/com.tomcat927.thanox.pro/shared_prefs/thanox_prefs.xml"
    private const val OUT = "/data/system/thanox/xposed_out"
    private const val REQ_KEY = "xposed_req"
    @Volatile private var lastReq = ""
    private val dbg = java.util.concurrent.atomic.AtomicInteger(0)
    private fun trace(msg: String) {
        val n = dbg.incrementAndGet()
        if (n <= 80) XposedBridge.log("[Thanox] xposed $msg")
    }

    fun install(cl: ClassLoader) {
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    trace("call " + (param.method?.name ?: "?"))
                    serve()
                } catch (t: Throwable) {
                    XposedBridge.log(t)
                }
            }
        }
        try {
            val ams = XposedHelpers.findClass("com.android.server.am.ActivityManagerService", cl)
            var n = 0
            for (m in arrayOf("getMemoryInfo", "getProcessMemoryInfo", "getRunningAppProcesses", "getProcessPss")) {
                try {
                    XposedBridge.hookAllMethods(ams, m, cb)
                    n++
                } catch (_: Throwable) {
                }
            }
            XposedBridge.log("[Thanox] XposedServer installed (methods=$n)")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }

    private fun serve() {
        val f = java.io.File(PREFS)
        val ex = try { f.exists() } catch (_: Throwable) { false }
        val cr = if (ex) try { f.canRead() } catch (_: Throwable) { false } else false
        if (!ex || !cr) {
            trace("file missing ex=$ex cr=$cr")
            return
        }
        var raw: String = ""
        try {
            raw = f.readText() ?: ""
        } catch (t: Throwable) {
            trace("read err " + (t.message ?: "?"))
            return
        }
        if (raw.isEmpty()) {
            trace("read empty")
            return
        }
        // 兼容 UTF-16 与 UTF-8：去掉 NUL 后得到明文 XML
        val s = raw.replace("\u0000", "")
        val k = s.indexOf(REQ_KEY)
        if (k < 0) {
            trace("no key len=" + s.length)
            return
        }
        val gt = s.indexOf(">", k)
        if (gt < 0) return
        val end = s.indexOf("</string>", gt)
        if (end < 0 || end <= gt) return
        val req = s.substring(gt + 1).substringBefore("</string>").trim()
        if (req.isEmpty() || req == lastReq) {
            trace("same or empty req=$req")
            return
        }
        lastReq = req
        val seq = req.substringBefore("|")
        val rest = if (req.contains("|")) req.substringAfter("|") else ""
        val op = rest.substringBefore("|")
        val arg = if (rest.contains("|")) rest.substringAfter("|") else ""
        val n = dbg.incrementAndGet()
        if (n <= 40) XposedBridge.log("[Thanox] xposed req seq=$seq op=$op")
        var body = ""
        try {
            body = when (op) {
                "proc" -> proc()
                "ping" -> "ok"
                else -> "ERR|unknown op $op"
            }
        } catch (t: Throwable) {
            XposedBridge.log(t)
            body = "ERR|" + (t.message ?: "err")
        }
        try {
            java.io.File(OUT).writeText(seq + "\n" + body)
            if (n <= 40) XposedBridge.log("[Thanox] xposed done seq=$seq len=" + body.length)
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }

    private fun readF(path: String): String = try {
        val f = java.io.File(path)
        if (f.exists() && f.canRead()) f.readText() else ""
    } catch (_: Throwable) { "" }

    /** 采集 /proc：每行 `P|pid|uid|elapsedSec|oomAdj|pssKb|utime|stime|name`。 */
    private fun proc(): String {
        val dir = java.io.File("/proc")
        val files = try { dir.listFiles() } catch (t: Throwable) { XposedBridge.log(t); null }
        if (files == null) return "ERR|listfiles"
        val up = SystemClock.uptimeMillis()
        val out = ArrayList<String>()
        out.add("#proc")
        var cnt = 0
        for (pf in files) {
            val pn = try { pf.name } catch (_: Throwable) { "" }
            if (pn == null || pn.isEmpty()) continue
            val pid = pn.toIntOrNull() ?: continue
            val st = readF("/proc/$pn/stat")
            if (st.isEmpty() || !st.contains(")")) continue
            val comm = st.substringBefore(")").substringAfter("(")
            val rest = st.substringAfter(")").trim().split(Regex("\\s+"))
            if (rest.size < 20) continue
            val ut = rest[11].toLongOrNull() ?: 0L
            val stt = rest[12].toLongOrNull() ?: 0L
            val start = rest[19].toLongOrNull() ?: 0L
            val status = readF("/proc/$pn/status")
            var uid = -1
            for (ln in status.lineSequence()) {
                if (ln.startsWith("Uid:")) {
                    val us = ln.substringAfter("Uid:").trim().split(Regex("\\s+"))
                    if (us.isNotEmpty()) uid = us[0].toIntOrNull() ?: -1
                    break
                }
            }
            val oom = readF("/proc/$pn/oom_score_adj").trim().toIntOrNull() ?: 0
            var pss = 0L
            val smaps = readF("/proc/$pn/smaps_rollup")
            for (ln in smaps.lineSequence()) {
                if (ln.trim().startsWith("Pss:")) {
                    pss = ln.substringAfter("Pss:").trim().toLongOrNull() ?: 0L
                    break
                }
            }
            val elap = if (up > start * 10) (up - start * 10) / 1000 else 0L
            out.add("P|$pid|$uid|$elap|$oom|$pss|$ut|$stt|$comm")
            cnt++
        }
        XposedBridge.log("[Thanox] xposed proc count=$cnt")
        return out.joinToString("\n")
    }
}
