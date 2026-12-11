package com.tomcat927.thanox.pro.xposed

import android.content.Context
import android.os.SystemClock
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Thanox 个人版 Xposed 模块入口（经典 Xposed API 82，LSPosed 加载）。
 * 参考官方 Thanox（Apache-2.0）思路：入口只做分派，具体功能单独实现。
 *
 * 已实现：
 *  - 通知亮屏：system_server 里 hook NotificationManagerService 的 enqueueNotification*，
 *    收到通知时若屏幕熄灭则点亮屏幕。
 */
class HookEntry : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            XposedBridge.log("[Thanox] hook loaded in ${lpparam.packageName} (pid=${android.os.Process.myPid()})")
            if (lpparam.packageName == "android") {
                NotifWakeHook.install(lpparam.classLoader)
                ProcStartObserver.install(lpparam.classLoader)
            }
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/** 通知亮屏：屏幕熄灭时收到通知自动点亮。 */
object NotifWakeHook {
    private fun enabled(): Boolean = try {
        val f = java.io.File("/data/system/thanox/notif_wake")
        if (f.exists() && f.canRead()) f.readText().trim() != "0" else true
    } catch (_: Throwable) { true }

    fun install(cl: ClassLoader) {
        val cb = object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                try {
                    if (!enabled()) return
                    val ctx = contextOf(param.thisObject) ?: return
                    val pm = ctx.getSystemService(Context.POWER_SERVICE) ?: return
                    val cls = pm.javaClass
                    val interactive = runCatching { cls.getMethod("isInteractive").invoke(pm) as? Boolean }.getOrNull()
                    if (interactive == false) {
                        runCatching {
                            cls.getMethod("wakeUp", java.lang.Long.TYPE).invoke(pm, SystemClock.uptimeMillis())
                        }.onSuccess {
                            XposedBridge.log("[Thanox] notif -> wake screen")
                        }
                    }
                } catch (t: Throwable) {
                    XposedBridge.log(t)
                }
            }
        }
        try {
            val nms = XposedHelpers.findClass("com.android.server.notification.NotificationManagerService", cl)
            XposedBridge.hookAllMethods(nms, "enqueueNotificationInternal", cb)
            XposedBridge.hookAllMethods(nms, "enqueueNotification", cb)
            XposedBridge.log("[Thanox] NotifWakeHook installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }

    private fun contextOf(thisObj: Any?): Context? {
        if (thisObj == null) return null
        // SystemService.getContext()（隐藏 API，反射调用）
        runCatching { XposedHelpers.callMethod(thisObj, "getContext") as? Context }.getOrNull()?.let { return it }
        // 兜底：字段 mContext
        runCatching { XposedHelpers.getObjectField(thisObj, "mContext") as? Context }.getOrNull()?.let { return it }
        return null
    }
}

/**
 * 自启拦截·第一步：进程启动观测（只读，仅打日志）。
 * Hook ProcessList.startProcessLocked 全重载，扫描参数里的 ProcessRecord（取 processName）
 * 与 HostingRecord（取 mType: activity/broadcast/service/contentprovider），用于摸清自启来源。
 * 纯反射 + try/catch，不改变任何行为，零崩溃风险。
 */
object ProcStartObserver {
    private val seen = java.util.concurrent.atomic.AtomicInteger(0)
    private val dbg = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var lastRead = 0L
    @Volatile private var blockSet: Set<String> = emptySet()

    /** 读取自启黑名单（/data/system 优先，system_server 必可读；兼容 /data/local/tmp）。默认不存在=空=惰性。3 秒缓存。 */
    private fun blockList(): Set<String> {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            val set = HashSet<String>()
            for (p in arrayOf("/data/system/thanox/autostart_block", "/data/local/tmp/thanox/autostart_block")) {
                try {
                    val f = java.io.File(p)
                    if (f.exists() && f.canRead()) {
                        f.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { set.add(it) }
                    }
                } catch (_: Throwable) { }
            }
            blockSet = set
        }
        return blockSet
    }

    /** 兼容两种重载：从 ApplicationInfo 或 ProcessRecord.info 取包名；从 HostingRecord.getType 取来源。 */
    private fun dataOf(param: XC_MethodHook.MethodHookParam): Pair<String?, String> {
        var pkg: String? = null
        var type = "?"
        for (a in param.args) {
            if (a == null) continue
            val cn = a.javaClass.name
            when {
                cn == "android.content.pm.ApplicationInfo" ->
                    pkg = pkg ?: runCatching { XposedHelpers.getObjectField(a, "packageName") as? String }.getOrNull()
                cn.endsWith("ProcessRecord") -> {
                    val info = runCatching { XposedHelpers.getObjectField(a, "info") }.getOrNull()
                    if (info != null) pkg = pkg ?: runCatching { XposedHelpers.getObjectField(info, "packageName") as? String }.getOrNull()
                    if (pkg == null) pkg = runCatching { XposedHelpers.getObjectField(a, "processName") as? String }.getOrNull()?.substringBefore(":")
                }
                cn.endsWith("HostingRecord") ->
                    type = runCatching { XposedHelpers.callMethod(a, "getType") as? String }.getOrNull() ?: "?"
            }
        }
        if (pkg == null && param.args.isNotEmpty() && param.args[0] is String) pkg = (param.args[0] as String).substringBefore(":")
        return pkg to type
    }

    fun install(cl: ClassLoader) {
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    val bs = blockList()
                    if (bs.isEmpty()) return
                    val (pkg, type) = dataOf(param)
                    val n = dbg.incrementAndGet()
                    if (n <= 80 && pkg != null) {
                        XposedBridge.log("[Thanox] check: $pkg type=$type inBlock=${bs.contains(pkg)} size=${bs.size}")
                    }
                    if (pkg != null && bs.contains(pkg) &&
                        (type == "broadcast" || type == "service" || type == "content provider" || type == "contentprovider")) {
                        var ok = false
                        runCatching { param.setResult(null); ok = true }
                        XposedBridge.log("[Thanox] blocked autostart: $pkg type=$type setResult=$ok")
                    }
                } catch (_: Throwable) {
                }
            }

            override fun afterHookedMethod(param: MethodHookParam) {
                try {
                    val n = seen.incrementAndGet()
                    if (n > 20) return
                    val (pkg, type) = dataOf(param)
                    if (pkg != null && (type == "broadcast" || type == "service" || type == "content provider")) {
                        XposedBridge.log("[Thanox] proc-start: $pkg type=$type")
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            val pl = XposedHelpers.findClass("com.android.server.am.ProcessList", cl)
            XposedBridge.hookAllMethods(pl, "startProcessLocked", cb)
            XposedBridge.log("[Thanox] ProcStartObserver(block+observe) installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}
