package com.tomcat927.thanox.pro.xposed

import android.os.SystemClock
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * app ↔ system_server 的纯 Xposed 数据通道（不依赖 root / Shizuku）。
 *
 * 通道（依据本机 DAC+SELinux 实测）：
 *  - app 在调用 ActivityManager.getMemoryInfo(m) 前，把请求魔数/序号/操作码
 *    写进 MemoryInfo 的阈值字段（app 侧不需要写任何共享文件）；
 *  - hook 在 system_server 里于 getMemoryInfo 执行前读取这些字段，执行 op，
 *    把结果写到 /data/system/thanox_x/xposed_out（首行为 seq）；
 *  - app 用 java.io.File 读回结果（appdomain 可读 system_data_file）。
 *
 * 当前 op：
 *  - proc：数据源 = AMS `getRunningAppProcesses()`（与官方 Thanox v9.6 一致，只保留
 *    pkgList 非空的应用进程，按 pkgList[0] 真实包名分组）；内存/CPU/运行时长按 pid
 *    读 /proc 统计。行格式 `P|pid|uid|elapsedSec|oomAdj|pssKb|utime|stime|pkg|processName`。
 *  - ping：连通性探测，返回 ok。
 */
object XposedServer {
    private const val OUT = "/data/system/thanox_x/xposed_out"
    private val REQS = arrayOf(
        "/data/data/com.tomcat927.thanox.pro/files/xposed_req",
        "/data/user/0/com.tomcat927.thanox.pro/files/xposed_req",
        "/proc/self/root/data/data/com.tomcat927.thanox.pro/files/xposed_req",
        "/proc/1/root/data/data/com.tomcat927.thanox.pro/files/xposed_req",
        "/storage/emulated/0/Android/data/com.tomcat927.thanox.pro/files/xposed_req",
        "/sdcard/Android/data/com.tomcat927.thanox.pro/files/xposed_req"
    )
    private const val PREFIX = "THX|"
    private const val ACTION_REQ = "com.tomcat927.thanox.pro.XREQ"
    private const val EXTRA_REQ = "req"
    const val MAGIC = 0x5448414E4F58L
    const val MAGIC_INT = 0x54484E58
    private const val ACTION_TASK_REMOVED = "thanox.a.task.removed"
    private const val ACTION_TASK_REMOVED_PKG = "thanox.a.task.removed.pkg"
    // RecentTasks 回调可能在持 WM 锁时触发；广播必须走独立线程发，避免 AMS/WM 锁序问题
    private val pushExec = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        java.lang.Thread(r, "thanox-swipe-push").also { it.isDaemon = true }
    }
    private val dbgKbg = java.util.concurrent.atomic.AtomicInteger(0)
    private val dbgPm = java.util.concurrent.atomic.AtomicInteger(0)
    private val dbgOps = java.util.concurrent.atomic.AtomicInteger(0)
    private val dbgBc = java.util.concurrent.atomic.AtomicInteger(0)
    private val dbgSa = java.util.concurrent.atomic.AtomicInteger(0)
    private val dbgCb = java.util.concurrent.atomic.AtomicInteger(0)
    private val dbgPoll = java.util.concurrent.atomic.AtomicInteger(0)
    private var clRef: ClassLoader? = null
    private var sysCtxRef: android.content.Context? = null
    @Volatile private var lastSeq = -1L
    @Volatile private var lastSeqStr = ""
    private val dbg = java.util.concurrent.atomic.AtomicInteger(0)
    private fun trace(msg: String) {
        val n = dbg.incrementAndGet()
        if (n <= 60) XposedBridge.log("[Thanox] xposed $msg")
    }

    private fun asLong(v: Any?): Long {
        if (v == null) return -1L
        try { return (v as Long) } catch (_: Throwable) { }
        try { return (v as Int).toLong() } catch (_: Throwable) { }
        return try { v.toString().toLongOrNull() ?: -1L } catch (_: Throwable) { -1L }
    }

    private fun sysCtx(): android.content.Context? {
        sysCtxRef?.let { return it }
        val cl = clRef ?: return null
        return try {
            val at = XposedHelpers.findClass("android.app.ActivityThread", cl)
            val cur = XposedHelpers.callStaticMethod(at, "currentActivityThread")
            val c = XposedHelpers.callMethod(cur, "getSystemContext") as? android.content.Context
            sysCtxRef = c
            c
        } catch (t: Throwable) {
            XposedBridge.log(t)
            null
        }
    }

    fun install(cl: ClassLoader) {
        clRef = cl
        ensureDir()
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    val mn = param.method?.name ?: ""
                    if (mn == "getMemoryInfo") serve(param)
                } catch (t: Throwable) {
                    XposedBridge.log(t)
                }
            }
        }
        try {
            val ams = XposedHelpers.findClass("com.android.server.am.ActivityManagerService", cl)
            var n = 0
            for (m in arrayOf("getMemoryInfo", "getProcessMemoryInfo", "getRunningAppProcesses", "getProcessPss", "killBackgroundProcesses")) {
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
        // 包管理通道：app 侧 PackageManager 查询走 system_server，实测 hook 可靠触发
        try {
            var pn = 0
            for (tn in arrayOf("com.android.server.pm.PackageManagerService", "com.android.server.pm.ComputerEngine")) {
                val c = runCatching { XposedHelpers.findClass(tn, cl) }.getOrNull() ?: continue
                for (m in arrayOf("getApplicationInfo", "getApplicationInfoInternal", "getPackageInfo", "getPackageInfoInternal")) {
                    runCatching { XposedBridge.hookAllMethods(c, m, cb); pn++ }
                }
            }
            XposedBridge.log("[Thanox] XposedServer pm hooks=$pn")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
        // AppOps 通道：应用调用 AppOpsService 会进入 system_server（既有 appops-call 日志可证）
        try {
            val aos = XposedHelpers.findClass("com.android.server.appop.AppOpsService", cl)
            var an = 0
            for (m in arrayOf("noteOperation", "noteOperationUnchecked", "startOperation", "startOperationImpl", "checkOperation")) {
                runCatching { XposedBridge.hookAllMethods(aos, m, cb); an++ }
            }
            XposedBridge.log("[Thanox] XposedServer appops hooks=$an")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
        // 广播通道：应用 sendBroadcast 必然经过 system_server AMS.broadcastIntent
        try {
            var bn = 0
            val ams2 = XposedHelpers.findClass("com.android.server.am.ActivityManagerService", cl)
            for (m in arrayOf("broadcastIntent", "broadcastIntentWithFeature", "broadcastIntentInPackage")) {
                runCatching { XposedBridge.hookAllMethods(ams2, m, cb); bn++ }
            }
            XposedBridge.log("[Thanox] XposedServer broadcast hooks=$bn")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
        // Activity 启动通道（ActivityTaskManagerService）
        try {
            var sn = 0
            val atms = XposedHelpers.findClass("com.android.server.wm.ActivityTaskManagerService", cl)
            for (m in arrayOf("startActivity", "startActivityAsUser", "startActivityAsCaller", "startActivityAndWait", "startActivityFromRecents")) {
                runCatching { XposedBridge.hookAllMethods(atms, m, cb); sn++ }
            }
            XposedBridge.log("[Thanox] XposedServer activity hooks=$sn")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
        // 剪贴板通道
        try {
            var cn = 0
            val cbImpl = XposedHelpers.findClass("com.android.server.clipboard.ClipboardService\$ClipboardImpl", cl)
            for (m in arrayOf("setPrimaryClip", "setPrimaryClipAsPackage", "checkAndSetPrimaryClip")) {
                runCatching { XposedBridge.hookAllMethods(cbImpl, m, cb); cn++ }
            }
            XposedBridge.log("[Thanox] XposedServer clipboard hooks=$cn")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
        // 系统最近任务过滤（官方 Exclude recent task）
        try {
            val atms2 = XposedHelpers.findClass("com.android.server.wm.ActivityTaskManagerService", cl)
            val rcb = object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    try { filterRecentTasks(param) } catch (t: Throwable) { XposedBridge.log(t) }
                }
            }
            XposedBridge.hookAllMethods(atms2, "getRecentTasks", rcb)
            // RecentTasks 回调：精确记录任务被移除（供划卡即停/冻结使用）
            val ctorCb = object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    try { installRecentCallback(param.thisObject, cl) } catch (t: Throwable) { XposedBridge.log(t) }
                }
            }
            try { XposedBridge.hookAllConstructors(atms2, ctorCb) } catch (_: Throwable) { }
            XposedBridge.log("[Thanox] XposedServer recent-filter installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
        startPoller()
        installBinder(cl)
    }

    @Volatile private var recentCbInstalled = false

    /** 注册 RecentTasks$Callbacks，任务移除时写入 task_removed（app 立即消费）。 */
    private fun installRecentCallback(atm: Any?, cl: ClassLoader) {
        if (atm == null || recentCbInstalled) return
        val cbCls = XposedHelpers.findClass("com.android.server.wm.RecentTasks\$Callbacks", cl)
        val handler = java.lang.reflect.InvocationHandler { _, method, args ->
            try {
                if (method.name == "onRecentTaskRemoved") {
                    val task = args?.getOrNull(0)
                    val pkg = taskPkg(task)
                    if (pkg != null) {
                        val f = java.io.File("/data/system/thanox_x/task_removed")
                        if (f.length() > 64 * 1024) f.writeText(pkg + "\n") else f.appendText(pkg + "\n")
                        trace("task removed $pkg")
                        pushTaskRemoved(pkg)
                    }
                }
            } catch (t: Throwable) {
                XposedBridge.log(t)
            }
            when (method.returnType) {
                java.lang.Boolean.TYPE -> false
                java.lang.Integer.TYPE -> 0
                java.lang.Long.TYPE -> 0L
                else -> null
            }
        }
        val proxy = java.lang.reflect.Proxy.newProxyInstance(cbCls.classLoader, arrayOf(cbCls), handler)
        val recentTasks = XposedHelpers.getObjectField(atm, "mRecentTasks") ?: return
        XposedHelpers.callMethod(recentTasks, "registerCallback", proxy)
        recentCbInstalled = true
        XposedBridge.log("[Thanox] XposedServer recent-removed callback installed")
    }

    private fun taskPkg(task: Any?): String? {
        if (task == null) return null
        return try {
            val it = (runCatching { XposedHelpers.getObjectField(task, "intent") as? android.content.Intent }.getOrNull()
                ?: runCatching { XposedHelpers.getObjectField(task, "baseIntent") as? android.content.Intent }.getOrNull())
            it?.component?.packageName ?: it?.`package`
        } catch (_: Throwable) { null }
    }

    /** 即时把划卡事件推给 app（文件保留作兜底）。在独立线程发送，回调只做入队。 */
    private fun pushTaskRemoved(pkg: String) {
        try {
            pushExec.execute {
                try {
                    val ctx = sysCtx() ?: return@execute
                    ctx.sendBroadcast(
                        android.content.Intent(ACTION_TASK_REMOVED)
                            .setPackage("com.tomcat927.thanox.pro")
                            .addFlags(android.content.Intent.FLAG_RECEIVER_FOREGROUND)
                            .putExtra(ACTION_TASK_REMOVED_PKG, pkg)
                    )
                } catch (t: Throwable) {
                    XposedBridge.log(t)
                }
            }
        } catch (_: Throwable) {
        }
    }

    /** 过滤 getRecentTasks 返回的 ParceledListSlice：最近任务排除名单（当前前台应用不隐藏）。 */
    private fun filterRecentTasks(param: XC_MethodHook.MethodHookParam) {
        if (!recentCbInstalled) {
            installRecentCallback(param.thisObject, clRef ?: return)
        }
        val res = param.result ?: return
        val excludes = readF("/data/system/thanox_x/recent_exclude")
            .lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (excludes.isEmpty()) return
        val fg = readF("/data/system/thanox_x/foreground_pkg").trim()
        val list = try { XposedHelpers.callMethod(res, "getList") as? List<*> } catch (_: Throwable) { null } ?: return
        val kept = list.filter { task ->
            val pkg = try {
                val it = XposedHelpers.getObjectField(task, "baseIntent") as? android.content.Intent
                it?.component?.packageName ?: it?.`package`
            } catch (_: Throwable) { null }
            pkg == null || pkg !in excludes || pkg == fg
        }
        if (kept.size == list.size) return
        val slice = try {
            res.javaClass.getConstructor(List::class.java).newInstance(kept)
        } catch (t: Throwable) {
            XposedBridge.log(t)
            return
        }
        param.result = slice
        trace("recent filter " + list.size + "->" + kept.size)
    }

    /** 后台线程轮询 app 的请求文件（本机 app 调用不进入 system_server，只能轮询取请求）。 */
    /** 建立 system_server 可写的名单目录 thanox_x，并从旧 thanox 目录复制现有名单（一次性）。 */
    private fun ensureDir() {
        try {
            val nd = java.io.File(TPDIR)
            if (!nd.exists()) nd.mkdirs()
            val old = java.io.File("/data/system/" + "thanox")
            if (old.exists() && old.isDirectory) {
                val files = old.listFiles() ?: emptyArray()
                var n = 0
                for (f in files) {
                    try {
                        if (!f.isFile) continue
                        val t = java.io.File(nd, f.name)
                        if (!t.exists()) {
                            t.writeText(f.readText())
                            n++
                        }
                    } catch (_: Throwable) { }
                }
                XposedBridge.log("[Thanox] XposedServer dir ready, copied=$n")
            } else {
                XposedBridge.log("[Thanox] XposedServer dir ready (no old)")
            }
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }

    private fun startPoller() {
        try {
            Thread {
                var ticks = 0
                var lastAuto = 0L
                while (true) {
                    try {
                        poll()
                    } catch (t: Throwable) {
                        XposedBridge.log(t)
                    }
                    ticks++
                    if (ticks % 50 == 0) trace("poll alive ticks=$ticks")
                    try { Thread.sleep(100) } catch (_: Throwable) { }
                }
            }.apply { isDaemon = true }.start()
            XposedBridge.log("[Thanox] XposedServer poller started")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }

    /** 在 system_server hook AMS.onTransact，用自定义 transaction code 提供 app 请求通道。 */
    private fun installBinder(cl: ClassLoader) {
        try {
            val ams = XposedHelpers.findClass("com.android.server.am.ActivityManagerService", cl)
            val cb = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    try {
                        val code = param.args.getOrNull(0) as? Int ?: return
                        if (code != MAGIC_INT) return
                        val data = param.args.getOrNull(1) as? android.os.Parcel ?: return
                        val reply = param.args.getOrNull(2) as? android.os.Parcel ?: return
                        var req = try { data.readString() } catch (_: Throwable) { null } ?: ""
                        // 兼容 service call 写入的 interface token（正常 app transact 无 token）
                        if (req.startsWith("android.app.")) {
                            req = try { data.readString() } catch (_: Throwable) { null } ?: ""
                        }
                        val seq = req.substringBefore("|")
                        val rest = if (req.contains("|")) req.substringAfter("|") else ""
                        val op = rest.substringBefore("|")
                        val arg = if (rest.contains("|")) rest.substringAfter("|") else ""
                        trace("binder req seq=$seq op=$op")
                        val token = android.os.Binder.clearCallingIdentity()
                        val body = try { runOp(op, arg) } finally {
                            android.os.Binder.restoreCallingIdentity(token)
                        }
                        reply.writeString("$seq\n" + body)
                        param.setResult(true)
                    } catch (t: Throwable) {
                        XposedBridge.log(t)
                    }
                }
            }
            var n = 0
            runCatching { XposedBridge.hookAllMethods(ams, "onTransact", cb); n++ }
            XposedBridge.log("[Thanox] XposedServer binder hooks=$n")
        } catch (t: Throwable) {
            XposedBridge.log("[Thanox] XposedServer binder fail: " + (t.message ?: "?"))
        }
    }

    /** 周期采集进程表写入 OUT（首行 auto<epochMs>），供 app 直接读取。 */
    private fun autoSnapshot() {
        try {
            val now = System.currentTimeMillis()
            val body = proc()
            java.io.File(OUT).writeText("auto$now\n" + body)
            if (dbgPoll.incrementAndGet() <= 6) trace("auto snapshot len=" + body.length)
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }

    @Volatile private var appPid = -1
    private fun findAppPid(): Int {
        val files = try { java.io.File("/proc").listFiles() } catch (_: Throwable) { null } ?: return -1
        for (f in files) {
            val n = try { f.name } catch (_: Throwable) { "" } ?: continue
            if (n.isEmpty() || n[0] !in '0'..'9') continue
            val cmd = readF("/proc/$n/cmdline").replace("\u0000", "").trim()
            if (cmd == "com.tomcat927.thanox.pro" || cmd.startsWith("com.tomcat927.thanox.pro:")) {
                return n.toIntOrNull() ?: -1
            }
        }
        return -1
    }

    private fun poll() {
        // 动态补充 /proc/<appPid>/root/... 路径（直接 /data/data 在 pm-proxy 沙箱里不可见）
        val p = appPid
        val paths = if (p > 0) {
            arrayOf(REQS[0], "/proc/$p/root/data/data/com.tomcat927.thanox.pro/files/xposed_req")
        } else {
            appPid = findAppPid()
            REQS
        }
        var raw: String? = null
        var hit = ""
        for (path in paths) {
            val f = java.io.File(path)
            val ex = try { f.exists() } catch (_: Throwable) { false }
            if (!ex) continue
            val cr = try { f.canRead() } catch (_: Throwable) { false }
            if (!cr) continue
            raw = try { f.readText() } catch (_: Throwable) { null }
            if (raw != null) { hit = path; break }
        }
        if (raw == null) return
        if (dbgPoll.incrementAndGet() <= 8) trace("poll hit $hit")
        val req = raw.trim()
        if (req.isEmpty()) return
        val seqStr = req.substringBefore("|")
        if (seqStr.isEmpty() || seqStr == lastSeqStr) return
        val rest = if (req.contains("|")) req.substringAfter("|") else ""
        val op = rest.substringBefore("|")
        val arg = if (rest.contains("|")) rest.substringAfter("|") else ""
        lastSeqStr = seqStr
        trace("poll req seq=$seqStr op=$op arg=$arg")
        execute(seqStr, op, arg)
    }

    private fun execute(seqStr: String, op: String, arg: String) {
        var body = ""
        try {
            body = runOp(op, arg)
        } catch (t: Throwable) {
            XposedBridge.log(t)
            body = "ERR|" + (t.message ?: "err")
        }
        try {
            java.io.File(OUT).writeText("$seqStr\n" + body)
            trace("done seq=$seqStr len=" + body.length)
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }

    private fun runOp(op: String, arg: String): String {
        return try {
            when (op) {
                "proc" -> proc()
                "ping" -> "ok"
                "forcestop" -> forceStop(arg)
                "appops" -> appOps(arg)
                "suspend" -> suspend(arg, true)
                "unsuspend" -> suspend(arg, false)
                "disable" -> setEnabled(arg, false)
                "enable" -> setEnabled(arg, true)
                "standby" -> standby(arg)
                "filewrite" -> fileWrite(arg)
                "fileappend" -> fileAppend(arg)
                "fileread" -> fileRead(arg)
                "filedel" -> fileDelete(arg)
                "dumpsys" -> dumpsys(arg)
                "ifw" -> ifwRule(arg)
                "pkgmap" -> pkgMap(arg)
                "appopsget" -> appOpsGet(arg)
                "standbyget" -> standbyGet(arg)
                "launch" -> launchPkg(arg)
                "pkgstate" -> pkgState(arg)
                "globalget" -> globalGet(arg)
                "globalset" -> globalSet(arg)
                "propget" -> propGet(arg)
                "propset" -> propSet(arg)
                "reboot" -> rebootSys()
                "sysstat" -> sysStat(arg)
                "killpid" -> killPid(arg)
                "stopservice" -> stopService(arg)
                "removetask" -> removeTask(arg)
                else -> "ERR|unknown op $op"
            }
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|" + (t.message ?: "err")
        }
    }

    private fun forceStop(pkg: String): String {
        if (pkg.isBlank()) return "ERR|pkg"
        val c = sysCtx() ?: return "ERR|noctx"
        val am = XposedHelpers.callMethod(c, "getSystemService", android.content.Context.ACTIVITY_SERVICE)
            ?: return "ERR|noam"
        XposedHelpers.callMethod(am, "forceStopPackage", pkg)
        trace("forcestop $pkg")
        return "ok"
    }

    /** arg = pkg|op|mode，op 支持 RUN_IN_BACKGROUND/RUN_ANY_IN_BACKGROUND/WAKE_LOCK 等；mode=ignore/allow/default。 */    private fun appOps(arg: String): String {
        val parts = arg.split("|")
        if (parts.size < 3) return "ERR|arg"
        val pkg = parts[0]
        val op = parts[1]
        val mode = parts[2]
        val c = sysCtx() ?: return "ERR|noctx"
        val ao = XposedHelpers.callMethod(c, "getSystemService", android.content.Context.APP_OPS_SERVICE)
            ?: return "ERR|noao"
        val uid = try {
            val ai = c.packageManager.getApplicationInfo(pkg, 0)
            ai.uid
        } catch (_: Throwable) { -1 }
        if (uid < 0) return "ERR|nopkg"
        val opStr = when (op.uppercase()) {
            "RUN_IN_BACKGROUND" -> "android:run_in_background"
            "RUN_ANY_IN_BACKGROUND" -> "android:run_any_in_background"
            "WAKE_LOCK" -> "android:wake_lock"
            else -> if (op.startsWith("android:")) op else "android:" + op.lowercase()
        }
        val modeInt = when (mode.lowercase()) {
            "allow" -> 0
            "ignore" -> 1
            "errored" -> 2
            else -> 3
        }
        XposedHelpers.callMethod(ao, "setMode", opStr, uid, pkg, modeInt)
        trace("appops $pkg $opStr=$modeInt")
        return "ok"
    }

    private fun serve(param: XC_MethodHook.MethodHookParam) {
        if (param.args.isEmpty()) return
        val mn = param.method?.name ?: ""
        var req: String? = null
        if (mn == "killBackgroundProcesses") {
            val s = param.args[0] as? String ?: return
            val k = dbgKbg.incrementAndGet()
            if (k <= 10) trace("kbg call " + (if (s.length > 40) s.substring(0, 40) else s))
            if (s.startsWith(PREFIX)) {
                req = s.substring(PREFIX.length)
                try { param.setResult(null) } catch (_: Throwable) { }
            }
        } else if (mn == "getProcessMemoryInfo") {
            val arr = param.args[0] as? IntArray ?: return
            if (arr.size >= 3 && arr[0] == MAGIC_INT) {
                val sb = StringBuilder()
                for (i in 1 until arr.size) {
                    if (arr[i] == 0) break
                    sb.append(arr[i].toChar())
                }
                req = sb.toString()
                try { param.setResult(null) } catch (_: Throwable) { }
            }
        } else if (mn.contains("getApplicationInfo") || mn.contains("getPackageInfo")) {
            val s = param.args[0] as? String ?: return
            val k = dbgPm.incrementAndGet()
            if (k <= 10) trace("pm call " + (if (s.length > 40) s.substring(0, 40) else s))
            if (s.startsWith(PREFIX)) {
                req = s.substring(PREFIX.length)
                try { param.setResult(null) } catch (_: Throwable) { }
            }
        } else if (mn == "noteOperation" || mn == "noteOperationUnchecked" || mn == "startOperation" || mn == "startOperationImpl" || mn == "checkOperation") {
            val s = param.args.filterIsInstance<String>().firstOrNull { it.startsWith(PREFIX) } ?: return
            val k = dbgOps.incrementAndGet()
            if (k <= 10) trace("appops call " + (if (s.length > 40) s.substring(0, 40) else s))
            req = s.substring(PREFIX.length)
            try { param.setResult(0) } catch (_: Throwable) {
                try { param.setResult(null) } catch (_: Throwable) { }
            }
        } else if (mn == "broadcastIntent" || mn == "broadcastIntentWithFeature" || mn == "broadcastIntentInPackage") {
            val intent = param.args.filterIsInstance<android.content.Intent>().firstOrNull() ?: return
            if (intent.action != ACTION_REQ) return
            val s = try { intent.getStringExtra(EXTRA_REQ) } catch (_: Throwable) { null } ?: return
            val k = dbgBc.incrementAndGet()
            if (k <= 10) trace("bc call " + (if (s.length > 40) s.substring(0, 40) else s))
            if (!s.startsWith(PREFIX)) return
            req = s.substring(PREFIX.length)
        } else if (mn.contains("startActivity")) {
            val intent = param.args.filterIsInstance<android.content.Intent>().firstOrNull() ?: return
            if (intent.action != ACTION_REQ) return
            val s = try { intent.getStringExtra(EXTRA_REQ) } catch (_: Throwable) { null } ?: return
            val k = dbgSa.incrementAndGet()
            if (k <= 10) trace("sa call " + (if (s.length > 40) s.substring(0, 40) else s))
            if (!s.startsWith(PREFIX)) return
            req = s.substring(PREFIX.length)
            try { param.setResult(0) } catch (_: Throwable) { }
        } else if (mn == "setPrimaryClip" || mn == "setPrimaryClipAsPackage" || mn == "checkAndSetPrimaryClip") {
            val clip = param.args.filterIsInstance<android.content.ClipData>().firstOrNull() ?: return
            val s = try { clip.getItemAt(0)?.text?.toString() } catch (_: Throwable) { null } ?: return
            val k = dbgCb.incrementAndGet()
            if (k <= 10) trace("clip call " + (if (s.length > 40) s.substring(0, 40) else s))
            if (!s.startsWith(PREFIX)) return
            req = s.substring(PREFIX.length)
        }
        if (req == null) return
        if (req.isEmpty()) return
        val seqStr = req.substringBefore("|")
        val rest = if (req.contains("|")) req.substringAfter("|") else ""
        val op = rest.substringBefore("|")
        val arg = if (rest.contains("|")) rest.substringAfter("|") else ""
        val seq = seqStr.toLongOrNull() ?: 0L
        if (seq == lastSeq) return
        lastSeq = seq
        execute(seqStr, op, arg)
    }

    private fun suspend(pkg: String, suspended: Boolean): String {
        if (pkg.isBlank()) return "ERR|pkg"
        val c = sysCtx() ?: return "ERR|noctx"
        val pm = c.packageManager
        val arr = arrayOf(pkg)
        // setPackagesSuspended(String[], boolean, PersistableBundle, PersistableBundle, SuspendDialogInfo)
        try {
            val m = pm.javaClass.getMethod(
                "setPackagesSuspended",
                arr.javaClass,
                java.lang.Boolean.TYPE,
                Class.forName("android.os.PersistableBundle"),
                Class.forName("android.os.PersistableBundle"),
                Class.forName("android.content.pm.SuspendDialogInfo")
            )
            m.invoke(pm, arr, suspended, null, null, null)
            trace("suspend $pkg=$suspended")
            return "ok"
        } catch (t: Throwable) {
            try {
                val m2 = pm.javaClass.getMethod(
                    "setPackagesSuspended",
                    arr.javaClass,
                    java.lang.Boolean.TYPE,
                    Class.forName("android.os.PersistableBundle"),
                    Class.forName("android.os.PersistableBundle"),
                    String::class.java
                )
                m2.invoke(pm, arr, suspended, null, null, "android")
                trace("suspend2 $pkg=$suspended")
                return "ok"
            } catch (t2: Throwable) {
                XposedBridge.log(t2)
                return "ERR|suspend " + (t2.message ?: "?")
            }
        }
    }

    private fun setEnabled(pkg: String, enabled: Boolean): String {
        if (pkg.isBlank()) return "ERR|pkg"
        val c = sysCtx() ?: return "ERR|noctx"
        val pm = c.packageManager
        // COMPONENT_ENABLED_STATE_DISABLED_USER=3, DEFAULT=0
        val state = if (enabled) 0 else 3
        return try {
            val m = pm.javaClass.getMethod(
                "setApplicationEnabledSetting",
                String::class.java,
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType
            )
            m.invoke(pm, pkg, state, 0)
            trace("enabled $pkg=$enabled")
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|enable " + (t.message ?: "?")
        }
    }

    /** arg = pkg|bucket，bucket 支持 active/working/frequent/rare/restricted/never/exempted。 */
    private fun standby(arg: String): String {
        val p = arg.split("|")
        if (p.size < 2) return "ERR|arg"
        val pkg = p[0]
        val bucket = p[1]
        val c = sysCtx() ?: return "ERR|noctx"
        val usm = XposedHelpers.callMethod(c, "getSystemService", android.content.Context.USAGE_STATS_SERVICE)
            ?: return "ERR|nousm"
        val b = when (bucket.lowercase()) {
            "exempted" -> 5
            "active" -> 10
            "working", "workingset", "working_set" -> 20
            "frequent" -> 30
            "rare" -> 40
            "restricted" -> 45
            "never" -> 50
            else -> bucket.toIntOrNull() ?: return "ERR|bucket"
        }
        val m = try {
            usm.javaClass.getMethod(
                "setAppStandbyBucket",
                String::class.java,
                Int::class.javaPrimitiveType
            )
        } catch (t: Throwable) {
            XposedBridge.log(t)
            return "ERR|standby " + (t.message ?: "?")
        }
        // UsageStatsService 对 system uid 只做“受限尝试”，不强制生效；以 shell uid 调用可获得
        // 与 `am set-standby-bucket` 相同的强制语义（shell 持有 CHANGE_APP_IDLE_STATE）。
        val token = android.os.Binder.clearCallingIdentity()
        return try {
            android.os.Binder.restoreCallingIdentity(2000L shl 32)
            m.invoke(usm, pkg, b)
            trace("standby $pkg=$b")
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|standby " + (t.message ?: "?")
        } finally {
            android.os.Binder.restoreCallingIdentity(token)
        }
    }

    private const val TPDIR = "/data/system/thanox_x/"

    private fun chmodExec(path: String, mode: String) {
        try {
            Runtime.getRuntime().exec(arrayOf("/system/bin/chmod", mode, path)).waitFor()
        } catch (_: Throwable) {
        }
    }

    private fun fileWrite(arg: String): String {
        val p = arg.split("|", limit = 2)
        val path = p[0]
        if (!path.startsWith(TPDIR)) return "ERR|path"
        return try {
            val f = java.io.File(path)
            f.parentFile?.absolutePath?.let { chmodExec(it, "0777") }
            if (f.exists()) chmodExec(path, "0666")
            f.writeText(p.getOrElse(1) { "" })
            // 校验真实写入；失败返回 ERR 让 app 回退 shell
            val content = p.getOrElse(1) { "" }
            val ok = try { f.readText() == content } catch (_: Throwable) { false }
            if (!ok) return "ERR|verify"
            trace("filewrite $path")
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|filewrite " + (t.message ?: "?")
        }
    }

    private fun fileAppend(arg: String): String {
        val p = arg.split("|", limit = 2)
        val path = p[0]
        val line = p.getOrElse(1) { "" }.trim()
        if (!path.startsWith(TPDIR) || line.isEmpty()) return "ERR|arg"
        return try {
            val cur = readF(path)
            val exists = cur.lineSequence().any { it.trim() == line }
            if (!exists) {
                val sep = if (cur.isEmpty() || cur.endsWith("\n")) "" else "\n"
                java.io.File(path).parentFile?.absolutePath?.let { chmodExec(it, "0777") }
                chmodExec(path, "0666")
                java.io.File(path).appendText(sep + line + "\n")
                val after = readF(path)
                if (!after.lineSequence().any { it.trim() == line }) return "ERR|verify"
            }
            trace("fileappend $path $line")
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|fileappend " + (t.message ?: "?")
        }
    }

    private fun fileRead(arg: String): String {
        val path = arg.split("|", limit = 2)[0]
        if (!path.startsWith(TPDIR)) return "ERR|path"
        return readF(path)
    }

    private fun fileDelete(arg: String): String {
        val path = arg.split("|", limit = 2)[0]
        if (!path.startsWith(TPDIR)) return "ERR|path"
        return try {
            java.io.File(path).parentFile?.absolutePath?.let { chmodExec(it, "0777") }
            val ok = java.io.File(path).delete()
            if (!ok) return "ERR|delete"
            trace("filedel $path")
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|filedel " + (t.message ?: "?")
        }
    }

    /** arg = service|arg1|arg2...；在 system_server 内通过 IBinder.dump 读取，不启 shell。 */
    private fun dumpsys(arg: String): String {
        val parts = arg.split("|")
        val svc = parts.getOrElse(0) { "" }
        if (svc.isEmpty()) return "ERR|svc"
        val dargs = if (parts.size > 1) parts.subList(1, parts.size).toTypedArray() else emptyArray()
        val ib = try {
            val sm = Class.forName("android.os.ServiceManager")
            sm.getMethod("getService", String::class.java).invoke(null, svc)
        } catch (t: Throwable) {
            XposedBridge.log(t)
            null
        } ?: return "ERR|nosvc $svc"
        val pipe = try {
            android.os.ParcelFileDescriptor.createPipe()
        } catch (t: Throwable) {
            XposedBridge.log(t)
            return "ERR|pipe"
        }
        val rd = pipe[0]
        val wr = pipe[1]
        val sb = StringBuilder()
        val reader = Thread {
            try {
                val ins = java.io.FileInputStream(rd.fileDescriptor)
                val buf = ByteArray(8192)
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    sb.append(String(buf, 0, n))
                }
                ins.close()
            } catch (_: Throwable) {
            } finally {
                try { rd.close() } catch (_: Throwable) { }
            }
        }
        reader.isDaemon = true
        reader.start()
        try {
            XposedHelpers.callMethod(ib, "dump", wr.fileDescriptor, dargs)
        } catch (t: Throwable) {
            XposedBridge.log(t)
            try { wr.close() } catch (_: Throwable) { }
            return "ERR|dump " + (t.message ?: "?")
        } finally {
            try { wr.close() } catch (_: Throwable) { }
        }
        try { reader.join(8000) } catch (_: Throwable) { }
        val truncated = try { reader.isAlive } catch (_: Throwable) { false }
        trace("dumpsys $svc len=" + sb.length + (if (truncated) " TRUNC" else ""))
        // 读取超时/输出被截断：返回明确错误标记，调用方（Recents.packagesOrNull）据此把本轮结果判为不可信，
        // 避免把“没读完/读不到”误判成“任务被划掉”而批量强停。
        return if (truncated) "ERR|trunc" else sb.toString()
    }

    /** arg = pkg|base64(xml)；base64 为空表示删除该应用 IFW 规则。 */
    private fun ifwRule(arg: String): String {
        val p = arg.split("|", limit = 2)
        val pkg = p.getOrElse(0) { "" }
        if (!pkg.matches(Regex("^[a-zA-Z0-9_.]+$"))) return "ERR|pkg"
        val dir = "/data/system/ifw"
        return try {
            val nd = java.io.File(dir)
            if (!nd.exists()) nd.mkdirs()
            val f = java.io.File(nd, "$pkg.xml")
            val b64 = p.getOrElse(1) { "" }.trim()
            if (b64.isEmpty()) {
                if (f.exists()) f.delete()
                trace("ifw del $pkg")
            } else {
                val bytes = android.util.Base64.decode(b64, android.util.Base64.NO_WRAP)
                f.writeText(String(bytes))
                trace("ifw write $pkg")
            }
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|ifw " + (t.message ?: "?")
        }
    }

    /** arg = all|third|uid；列出已安装包（third 非系统，uid 带 uid）。 */
    private fun pkgMap(kind: String): String {
        val c = sysCtx() ?: return "ERR|noctx"
        return try {
            val apps = c.packageManager.getInstalledApplications(0)
            val sb = StringBuilder()
            for (ai in apps) {
                val pkg = try { ai.packageName } catch (_: Throwable) { "" }
                if (pkg.isNullOrBlank()) continue
                val isSys = try { (ai.flags and 0x1) != 0 } catch (_: Throwable) { false }
                if (kind == "third" && isSys) continue
                if (kind == "uid") {
                    val uid = try { ai.uid } catch (_: Throwable) { -1 }
                    sb.append(pkg).append(' ').append(uid).append('\n')
                } else {
                    sb.append(pkg).append('\n')
                }
            }
            trace("pkgmap $kind n=" + apps.size)
            sb.toString()
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|pkgmap " + (t.message ?: "?")
        }
    }

    /** 规范化 AppOps op 字符串。 */
    private fun normOp(op: String): String = when (op.uppercase()) {
        "RUN_IN_BACKGROUND" -> "android:run_in_background"
        "RUN_ANY_IN_BACKGROUND" -> "android:run_any_in_background"
        "WAKE_LOCK" -> "android:wake_lock"
        else -> if (op.startsWith("android:")) op else "android:" + op.lowercase()
    }

    /** arg = pkg|op；返回 allow/ignore/errored/default。 */
    private fun appOpsGet(arg: String): String {
        val p = arg.split("|")
        if (p.size < 2) return "ERR|arg"
        val pkg = p[0]
        val op = p[1]
        val c = sysCtx() ?: return "ERR|noctx"
        val ao = XposedHelpers.callMethod(c, "getSystemService", android.content.Context.APP_OPS_SERVICE)
            ?: return "ERR|noao"
        val uid = try { c.packageManager.getApplicationInfo(pkg, 0).uid } catch (_: Throwable) { -1 }
        if (uid < 0) return "ERR|nopkg"
        val opStr = normOp(op)
        return try {
            val m = ao.javaClass.getMethod(
                "getOpsForPackage",
                Int::class.javaPrimitiveType,
                String::class.java,
                IntArray::class.java
            )
            val list = m.invoke(ao, uid, pkg, null) as? List<*> ?: return "ERR|list"
            for (po in list) {
                val ops = try { XposedHelpers.callMethod(po, "getOps") as? List<*> } catch (_: Throwable) { null } ?: continue
                for (e in ops) {
                    val os = try { XposedHelpers.callMethod(e, "getOpStr") as? String } catch (_: Throwable) { null } ?: continue
                    if (os != opStr && os != op) continue
                    val mode = try { XposedHelpers.callMethod(e, "getMode") as? Int } catch (_: Throwable) { null } ?: 3
                    return when (mode) {
                        0 -> "allow"
                        1 -> "ignore"
                        2 -> "errored"
                        else -> "default"
                    }
                }
            }
            "default"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|appopsget " + (t.message ?: "?")
        }
    }

    /** arg = pkg；返回 standby bucket int。 */
    private fun standbyGet(arg: String): String {
        val pkg = arg.split("|")[0]
        val c = sysCtx() ?: return "ERR|noctx"
        val usm = XposedHelpers.callMethod(c, "getSystemService", android.content.Context.USAGE_STATS_SERVICE)
            ?: return "ERR|nousm"
        return try {
            val m = usm.javaClass.getMethod("getAppStandbyBucket", String::class.java)
            val b = m.invoke(usm, pkg) as? Int ?: -1
            b.toString()
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|standbyget " + (t.message ?: "?")
        }
    }

    /** arg = pkg；用系统上下文启动该应用。 */
    private fun launchPkg(pkg: String): String {
        if (pkg.isBlank()) return "ERR|pkg"
        val c = sysCtx() ?: return "ERR|noctx"
        return try {
            val it = c.packageManager.getLaunchIntentForPackage(pkg) ?: return "ERR|nointent"
            it.addFlags(0x10000000) // FLAG_ACTIVITY_NEW_TASK
            c.startActivity(it)
            trace("launch $pkg")
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|launch " + (t.message ?: "?")
        }
    }

    /** arg = pkg；返回 PackageManager.getApplicationEnabledSetting 状态码。 */
    private fun pkgState(pkg: String): String {
        val c = sysCtx() ?: return "ERR|noctx"
        return try {
            val pm = c.packageManager
            val m = pm.javaClass.getMethod("getApplicationEnabledSetting", String::class.java)
            val st = m.invoke(pm, pkg) as? Int ?: -1
            st.toString()
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|pkgstate " + (t.message ?: "?")
        }
    }

    private fun globalGet(key: String): String {
        val c = sysCtx() ?: return "ERR|noctx"
        return try {
            android.provider.Settings.Global.getString(c.contentResolver, key) ?: ""
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|globalget"
        }
    }

    /** arg = key|value；value 为空串等价删除。 */
    private fun globalSet(arg: String): String {
        val p = arg.split("|", limit = 2)
        val key = p.getOrElse(0) { "" }
        val v = p.getOrElse(1) { "" }
        if (key.isEmpty()) return "ERR|key"
        val c = sysCtx() ?: return "ERR|noctx"
        return try {
            android.provider.Settings.Global.putString(c.contentResolver, key, v.ifEmpty { null })
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|globalset"
        }
    }

    private fun propGet(key: String): String {
        return try {
            val sp = Class.forName("android.os.SystemProperties")
            sp.getMethod("get", String::class.java, String::class.java).invoke(null, key, "") as? String ?: ""
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|propget"
        }
    }

    /** arg = key|value；value 为空串则置空。 */
    private fun propSet(arg: String): String {
        val p = arg.split("|", limit = 2)
        val key = p.getOrElse(0) { "" }
        val v = p.getOrElse(1) { "" }
        if (key.isEmpty()) return "ERR|key"
        return try {
            val sp = Class.forName("android.os.SystemProperties")
            sp.getMethod("set", String::class.java, String::class.java).invoke(null, key, v)
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|propset"
        }
    }

    private fun rebootSys(): String {
        val c = sysCtx() ?: return "ERR|noctx"
        return try {
            val pm = XposedHelpers.callMethod(c, "getSystemService", android.content.Context.POWER_SERVICE)
                ?: return "ERR|nopm"
            XposedHelpers.callMethod(pm, "reboot", null)
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|reboot"
        }
    }

    /** arg = meminfo|stat；返回 /proc 对应文件文本。 */
    private fun sysStat(kind: String): String = when (kind) {
        "meminfo" -> readF("/proc/meminfo")
        "stat" -> readF("/proc/stat")
        else -> "ERR|kind"
    }

    private fun killPid(arg: String): String {
        val pid = arg.trim().toIntOrNull() ?: return "ERR|pid"
        return try {
            android.os.Process.killProcess(pid)
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|killpid"
        }
    }

    /** arg = pkg/cls；用系统上下文 stopService。 */
    private fun stopService(arg: String): String {
        val i = arg.indexOf('/')
        if (i <= 0) return "ERR|component"
        val pkg = arg.substring(0, i)
        val cls = arg.substring(i + 1)
        val c = sysCtx() ?: return "ERR|noctx"
        return try {
            val intent = android.content.Intent()
            intent.setClassName(pkg, cls)
            c.stopService(intent)
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|stopservice"
        }
    }

    /** arg = taskId；通过 activity_task binder 调 removeTask。 */
    private fun removeTask(arg: String): String {
        val id = arg.trim().toIntOrNull() ?: return "ERR|id"
        return try {
            val sm = Class.forName("android.os.ServiceManager")
            val ib = sm.getMethod("getService", String::class.java).invoke(null, "activity_task")
                ?: return "ERR|nosvc"
            XposedHelpers.callMethod(ib, "removeTask", id)
            trace("removetask $id")
            "ok"
        } catch (t: Throwable) {
            XposedBridge.log(t)
            "ERR|removetask"
        }
    }

    private fun readF(path: String): String = try {        val f = java.io.File(path)
        if (f.exists() && f.canRead()) f.readText() ?: "" else ""
    } catch (_: Throwable) { "" }

    /**
     * 采集进程列表：数据源 = AMS `getRunningAppProcesses()`（与官方 Thanox v9.6
     * `jg.OooO0O0().getRunningAppProcesses()` 一致），只保留 pkgList 非空的应用进程；
     * 内存/CPU/运行时长仍按 pid 读 /proc 统计（不是全量扫 /proc 建进程表）。
     * 每行 `P|pid|uid|elapsedSec|oomAdj|pssKb|utime|stime|pkg|processName`。
     */
    private fun proc(): String {
        val out = ArrayList<String>()
        out.add("#proc")
        val procs = runningAppProcesses() ?: return "ERR|ams"
        val up = SystemClock.uptimeMillis()
        var cnt = 0
        for (p in procs) {
            val pid = try { XposedHelpers.getIntField(p, "pid") } catch (_: Throwable) { -1 }
            if (pid <= 0) continue
            val pkgList = try { XposedHelpers.getObjectField(p, "pkgList") as? Array<*> } catch (_: Throwable) { null }
            val pkg = pkgList?.firstOrNull()?.toString()?.trim().orEmpty()
            if (pkg.isEmpty()) continue  // 无包名的 native/HAL 进程（keymint/camera 等）官方同样不显示
            val uid = try { XposedHelpers.getIntField(p, "uid") } catch (_: Throwable) { 0 }
            val procName = (try { XposedHelpers.getObjectField(p, "processName") as? String } catch (_: Throwable) { null })
                ?.trim().orEmpty().ifEmpty { pkg }
            val st = readF("/proc/$pid/stat")
            var ut = 0L; var stt = 0L; var start = 0L
            if (st.contains(")")) {
                val rest = st.substringAfter(")").trim().split(Regex("\\s+"))
                if (rest.size >= 20) {
                    ut = rest[11].toLongOrNull() ?: 0L
                    stt = rest[12].toLongOrNull() ?: 0L
                    start = rest[19].toLongOrNull() ?: 0L
                }
            }
            var oom = 0
            val oomS = readF("/proc/$pid/oom_score_adj").trim()
            if (oomS.isNotEmpty()) oom = oomS.toIntOrNull() ?: 0
            var pss = 0L
            for (ln in readF("/proc/$pid/smaps_rollup").lineSequence()) {
                if (ln.trim().startsWith("Pss:")) {
                    pss = ln.substringAfter("Pss:").trim().split(Regex("\\s+")).firstOrNull()?.toLongOrNull() ?: 0L
                    break
                }
            }
            val elap = if (up > start * 10) (up - start * 10) / 1000 else 0L
            out.add("P|$pid|$uid|$elap|$oom|$pss|$ut|$stt|$pkg|$procName")
            cnt++
        }
        // 运行中服务：AMS `getRunningServices(Int.MAX_VALUE)`（等价官方「N个进程和M个服务」的服务计数来源）。
        // 每行 `S|uid|pid|pkg|process|class|foreground|started|elapsedSec`；按 ComponentName 取真实包名。
        var svcCnt = 0
        val svcs = runningServices()
        if (svcs != null) {
            for (s in svcs) {
                val comp = try { XposedHelpers.getObjectField(s, "service") } catch (_: Throwable) { null } ?: continue
                val pkg = (try { XposedHelpers.callMethod(comp, "getPackageName") as? String } catch (_: Throwable) { null })
                    ?.trim().orEmpty()
                if (pkg.isEmpty()) continue
                val cls = (try { XposedHelpers.callMethod(comp, "getClassName") as? String } catch (_: Throwable) { null }).orEmpty()
                val uid = try { XposedHelpers.getIntField(s, "uid") } catch (_: Throwable) { 0 }
                val pid = try { XposedHelpers.getIntField(s, "pid") } catch (_: Throwable) { 0 }
                val proc = (try { XposedHelpers.getObjectField(s, "process") as? String } catch (_: Throwable) { null }).orEmpty()
                val fg = try { XposedHelpers.getBooleanField(s, "foreground") } catch (_: Throwable) { false }
                val started = try { XposedHelpers.getBooleanField(s, "started") } catch (_: Throwable) { false }
                val activeSince = try { XposedHelpers.getLongField(s, "activeSince") } catch (_: Throwable) { 0L }
                val elap = if (activeSince > 0 && activeSince < up) (up - activeSince) / 1000 else 0L
                out.add("S|$uid|$pid|$pkg|$proc|$cls|${if (fg) 1 else 0}|${if (started) 1 else 0}|$elap")
                svcCnt++
            }
        }
        trace("proc count=$cnt svc=$svcCnt (ams)")
        return out.joinToString("\n")
    }

    /**
     * 通过本地 AMS 实例取运行中进程（等价官方 `jg.OooO0O0().getRunningAppProcesses()`）。
     * 用 IActivityManager.Stub.asInterface(ServiceManager.getService("activity")) 拿本地对象
     * 直接反射调用，避免在 AMS 持锁线程上做 binder 往返自锁。
     */
    private fun runningAppProcesses(): List<Any>? {
        val cl = clRef ?: return null
        return try {
            val smCls = XposedHelpers.findClass("android.os.ServiceManager", cl)
            val binder = XposedHelpers.callStaticMethod(smCls, "getService", "activity") ?: return null
            val stubCls = XposedHelpers.findClass("android.app.IActivityManager\$Stub", cl)
            val iact = XposedHelpers.callStaticMethod(stubCls, "asInterface", binder) ?: return null
            val raw = XposedHelpers.callMethod(iact, "getRunningAppProcesses")
            @Suppress("UNCHECKED_CAST")
            val procs = raw as? List<Any>
            procs
        } catch (t: Throwable) {
            XposedBridge.log(t)
            null
        }
    }

    /**
     * 通过本地 AMS 实例取运行中服务（等价官方进程管理页「M个服务」的来源 `getRunningServices()`）。
     * 与 [runningAppProcesses] 一样走 IActivityManager.Stub.asInterface 本地直连。
     */
    private fun runningServices(): List<Any>? {
        val cl = clRef ?: return null
        return try {
            val smCls = XposedHelpers.findClass("android.os.ServiceManager", cl)
            val binder = XposedHelpers.callStaticMethod(smCls, "getService", "activity") ?: return null
            val stubCls = XposedHelpers.findClass("android.app.IActivityManager\$Stub", cl)
            val iact = XposedHelpers.callStaticMethod(stubCls, "asInterface", binder) ?: return null
            // getServices(int,int)（SDK ActivityManager.getRunningServices 实际调用的 AIDL 方法）的参数是原始 int：
            // XposedHelpers.findMethodExact 在 Android 13 上找不到该接口方法，改为按名字+参数签名在公开方法里查找；
            // 旧版本 ROM 仅有 getRunningServices(int) 时回退。
            val methods = iact.javaClass.methods
            val two = methods.firstOrNull {
                it.name == "getServices" && it.parameterTypes.contentEquals(arrayOf<Class<*>>(Integer.TYPE, Integer.TYPE))
            }
            val one = methods.firstOrNull {
                it.name == "getRunningServices" && it.parameterTypes.contentEquals(arrayOf<Class<*>>(Integer.TYPE))
            }
            val raw = when {
                two != null -> two.invoke(iact, Int.MAX_VALUE, 0)
                one != null -> one.invoke(iact, Int.MAX_VALUE)
                else -> return null
            }
            @Suppress("UNCHECKED_CAST")
            val svcs = raw as? List<Any>
            svcs
        } catch (t: Throwable) {
            XposedBridge.log(t)
            null
        }
    }
}
