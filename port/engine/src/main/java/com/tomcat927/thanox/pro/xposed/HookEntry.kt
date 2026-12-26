package com.tomcat927.thanox.pro.xposed

import android.content.Context
import android.os.SystemClock
import com.tomcat927.thanox.pro.core.NotificationRecords
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * 拦截 hook 的公共护栏（2026-12-24 system_server OOM 事故加固）：
 *  - tripped(key)：同一 key 在窗口内被拦超过阈值即 fail-open 放行，从源头断掉「拦→重试→再拦」风暴；
 *  - log(key)：同一 key 的拦截日志每 30s 只打一条，杜绝刷爆 LSPosed 日志/堆。
 * 计数用 ConcurrentHashMap.computeIfAbsent 保证同 key 同一数组同一把锁（修 getOrPut 非原子竞态）；
 * 清理只移除过期项，不整表 clear()（避免把在途风暴计数清零后重新武装拦截、风暴重启）。
 */
object BlockGuard {
    private val win = java.util.concurrent.ConcurrentHashMap<String, LongArray>()   // key -> [windowStartElapsed, count]
    private val logWin = java.util.concurrent.ConcurrentHashMap<String, Long>()    // key -> lastLogElapsed
    private const val WINDOW_MS = 10_000L
    private const val LIMIT = 20
    private const val LOG_THROTTLE_MS = 30_000L

    fun tripped(key: String): Boolean {
        val arr = win.computeIfAbsent(key) { longArrayOf(SystemClock.elapsedRealtime(), 0L) }
        var open = false
        synchronized(arr) {
            val now = SystemClock.elapsedRealtime()   // 锁内取时间，避免等待锁期间 now 变旧
            if (now - arr[0] > WINDOW_MS) { arr[0] = now; arr[1] = 0L }
            arr[1]++
            if (arr[1] > LIMIT) {
                open = true
                if (arr[1] == LIMIT + 1L) {
                    XposedBridge.log("[Thanox] circuit-open($key): 拦截过频已放行(防 system_server OOM)")
                }
            }
        }
        if (win.size > 800) {
            val cutoff = SystemClock.elapsedRealtime() - WINDOW_MS
            try {
                val it = win.entries.iterator()
                while (it.hasNext()) {
                    val e = it.next()
                    val expired = synchronized(e.value) { e.value[0] < cutoff }
                    if (expired) it.remove()
                }
            } catch (_: Throwable) { }
        }
        return open
    }

    fun log(key: String, msg: () -> String) {
        val now = SystemClock.elapsedRealtime()
        val last = logWin[key]
        if (last != null && now - last < LOG_THROTTLE_MS) return
        logWin[key] = now
        if (logWin.size > 800) {
            val cutoff = now - LOG_THROTTLE_MS
            try {
                val it = logWin.entries.iterator()
                while (it.hasNext()) { val e = it.next(); if (e.value < cutoff) it.remove() }
            } catch (_: Throwable) { }
        }
        XposedBridge.log(msg())
    }
}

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
                WakelockBlockHook.install(lpparam.classLoader)
                PermNotifyHook.install(lpparam.classLoader)
                HideAppsHook.install(lpparam.classLoader)
                OpenAppAskHook.install(lpparam.classLoader)
                PkgQueryBlockHook.install(lpparam.classLoader)
                JobBlockHook.install(lpparam.classLoader)
                SerialSpoofHook.install(lpparam.classLoader)
                XposedServer.install(lpparam.classLoader)
                StartRuleHook.install(lpparam.classLoader)
            } else if (lpparam.packageName == "com.android.phone") {
                DeviceSpoofHook.install(lpparam.classLoader)
            } else if (lpparam.packageName == "com.android.providers.settings") {
                AndroidIdSpoofHook.install(lpparam.classLoader)
            } else if (lpparam.packageName != "com.tomcat927.thanox.pro") {
                // app 级：按配置 property 对目标应用拦截传感器注册/查询
                SensorBlockHook.install(lpparam.classLoader, lpparam.packageName)
            }
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/**
 * 打开其他应用：跨应用 Activity 启动控制（对齐官方 ActivityStackSupervisor 的
 * `addLaunchOtherAppRule` / `setLaunchOtherAppSetting`）。
 *
 * 判定顺序（与 App 侧 core/LaunchRules 保持一致）：
 *  1. 规则文件 `/data/system/thanox_x/openapp_rules`（`MODE 启动者 目标`，`*` 通配）：
 *     DENY 优先 → ASK → ALLOW；同优先级越具体越优先。
 *  2. 级联查询模式（`/data/system/thanox_x/openapp_rules_cascade` 存在）+ ALLOW 命中时，
 *     再查单应用「询问」名单 `/data/system/thanox_x/openapp_ask`，命中则降级为 ASK。
 *  3. 无规则命中时，单应用「询问」名单命中 → ASK。
 * ASK 在本版按「阻止并记录」呈现（无系统级悬浮询问窗，README 已声明该降级）。
 * 名单/规则为空 = no-op（默认放行，避免误拦/开机风险）。
 */
object OpenAppAskHook {
    @Volatile private var lastRead = 0L
    @Volatile private var legacyAsk: Set<String> = emptySet()
    @Volatile private var modes: Map<String, Int> = emptyMap()
    @Volatile private var allowLists: Map<String, Set<String>> = emptyMap()
    @Volatile private var rules: List<Rule> = emptyList()
    @Volatile private var cascade = false
    @Volatile private var enabled = false
    private val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    private const val MODE_IGNORE = -1
    private const val MODE_ALLOW = 0
    private const val MODE_ASK = 1
    private const val MODE_ALLOW_LISTED = 2

    /** 解析后的一行规则（hook 侧轻量版，避免依赖 App 代码）。 */
    private class Rule(val mode: Int, val caller: String, val target: String) {
        val specificity: Int
            get() = (if (caller == "*") 0 else 1) + (if (target == "*") 0 else 1)
        fun matches(c: String, t: String) =
            (caller == "*" || caller == c) && (target == "*" || target == t)
    }

    private fun readLines(path: String): List<String> = try {
        val f = java.io.File(path)
        if (f.exists() && f.canRead()) f.readLines() else emptyList()
    } catch (_: Throwable) { emptyList() }

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            // 旧版：openapp_ask 名单（仅 ASK）——保留兼容
            legacyAsk = readLines("/data/system/thanox_x/openapp_ask")
                .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
            // 单应用设置（allow/ask/allow_listed/ignore）：openapp_modes 每行 `caller|int`
            modes = readLines("/data/system/thanox_x/openapp_modes").mapNotNull { line ->
                val p = line.trim().split("|")
                if (p.size < 2 || p[0].isBlank()) return@mapNotNull null
                val v = p[1].toIntOrNull() ?: when (p[1].uppercase()) {
                    "ALLOW" -> MODE_ALLOW
                    "ASK" -> MODE_ASK
                    "ALLOW_LISTED" -> MODE_ALLOW_LISTED
                    "IGNORE" -> MODE_IGNORE
                    else -> return@mapNotNull null
                }
                p[0] to v
            }.toMap()
            rules = readLines("/data/system/thanox_x/openapp_rules").mapNotNull { line ->
                val p = line.trim().split(Regex("\\s+"))
                if (p.size < 3) return@mapNotNull null
                val mode = when (p[0].uppercase()) {
                    "ALLOW" -> MODE_ALLOW
                    "ASK" -> MODE_ASK
                    "DENY" -> MODE_IGNORE
                    else -> return@mapNotNull null
                }
                Rule(mode, p[1], p[2])
            }
            cascade = java.io.File("/data/system/thanox_x/openapp_rules_cascade").exists()
            enabled = java.io.File("/data/system/thanox_x/openapp_enabled").exists()
            allowLists = readLines("/data/system/thanox_x/openapp_allowlist").mapNotNull { line ->
                val p = line.trim().split("|")
                if (p.size < 2 || p[0].isBlank() || p[1].isBlank()) null else p[0] to p[1]
            }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
        }
    }

    /** 单应用设置结果；null = 未配置（默认允许）。 */
    private fun perApp(caller: String, target: String): Int? {
        val m = modes[caller]
        if (m != null) return when (m) {
            MODE_IGNORE -> MODE_IGNORE
            MODE_ASK -> MODE_ASK
            MODE_ALLOW_LISTED -> if (allowLists[caller]?.contains(target) == true) MODE_ALLOW else MODE_ASK
            else -> null
        }
        val list = allowLists[caller]
        if (list != null) return if (list.contains(target)) MODE_ALLOW else MODE_ASK
        if (legacyAsk.contains(caller)) return MODE_ASK
        return null
    }

    /** 返回命中模式；null = 放行。 */
    private fun decide(caller: String, target: String): Int? {
        val hits = rules.filter { it.matches(caller, target) }
        val deny = hits.filter { it.mode == MODE_IGNORE }.maxByOrNull { it.specificity }
        if (deny != null) return MODE_IGNORE
        val ask = hits.filter { it.mode == MODE_ASK }.maxByOrNull { it.specificity }
        val allow = hits.filter { it.mode == MODE_ALLOW }.maxByOrNull { it.specificity }
        val per = perApp(caller, target)
        if (allow != null) {
            if (cascade && per != null) return per
            if (ask != null && ask.specificity >= allow.specificity) return MODE_ASK
            return MODE_ALLOW
        }
        if (ask != null) return MODE_ASK
        return per
    }

    private fun targetOf(intent: android.content.Intent): String? = try {
        intent.component?.packageName ?: intent.`package`
    } catch (_: Throwable) { null }

    fun install(cl: ClassLoader) {
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    refresh()
                    if (!enabled) return
                    if (legacyAsk.isEmpty() && modes.isEmpty() && rules.isEmpty() && allowLists.isEmpty()) return
                    val intent = param.args.filterIsInstance<android.content.Intent>().firstOrNull() ?: return
                    val target = targetOf(intent) ?: return
                    val caller = param.args.filterIsInstance<String>()
                        .firstOrNull { pkgRe.matches(it) && it != target && it != "android" } ?: return
                    if (target == caller) return
                    val mode = decide(caller, target) ?: return
                    if (mode == MODE_ALLOW) return
                    if (BlockGuard.tripped("openapp|$caller|$target")) return
                    // ASK 无浮窗可弹 → 与 DENY/IGNORE 一样同步阻止，并记录
                    param.setResult(null)
                    val tag = when (mode) {
                        MODE_IGNORE -> "deny"
                        else -> "ask"
                    }
                    BlockGuard.log("openapp|$caller|$target") { "[Thanox] blocked openapp-$tag: $caller -> $target" }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            val atms = XposedHelpers.findClass("com.android.server.wm.ActivityTaskManagerService", cl)
            XposedBridge.hookAllMethods(atms, "startActivity", cb)
            XposedBridge.log("[Thanox] OpenAppAskHook installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/** 通知亮屏：屏幕熄灭时收到通知自动点亮。 */
object NotifWakeHook {
    private val recentRecordKeys = ArrayDeque<Pair<String, Long>>()
    private val recentRecordLock = Any()
    @Volatile private var lastRead = 0L
    @Volatile private var wakeApps: Set<String> = emptySet()

    private fun enabled(): Boolean = try {
        val f = java.io.File("/data/system/thanox_x/notif_wake")
        if (f.exists() && f.canRead()) f.readText().trim() != "0" else true
    } catch (_: Throwable) { true }

    private fun wakeApps(): Set<String> {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            wakeApps = try {
                val f = java.io.File("/data/system/thanox_x/notif_wake_apps")
                if (f.exists() && f.canRead()) f.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet() else emptySet()
            } catch (_: Throwable) { emptySet() }
        }
        return wakeApps
    }

    fun install(cl: ClassLoader) {
        val cb = object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                try {
                    val notification = param.args.filterIsInstance<android.app.Notification>().firstOrNull()
                    if (notification != null) {
                        val pkg = param.args.filterIsInstance<String>().firstOrNull { it.contains('.') } ?: ""
                        val id = notificationId(param)
                        val user = userId(param)
                        val notificationExtras = notification.extras
                        val title = firstText(notificationExtras, "android.title", "android.title.big", "android.subText")
                        val text = firstText(notificationExtras, "android.text", "android.bigText", "android.textLines")
                        val dedupeKey = "$pkg|$user|$id|${notification.`when`}|$title|$text"
                        val now = System.currentTimeMillis()
                        val duplicate = synchronized(recentRecordLock) {
                            recentRecordKeys.removeAll { it.second < now - 5_000L }
                            if (recentRecordKeys.any { it.first == dedupeKey }) {
                                true
                            } else {
                                recentRecordKeys.addLast(dedupeKey to now)
                                if (recentRecordKeys.size > 64) recentRecordKeys.removeFirst()
                                false
                            }
                        }
                        if (!duplicate && NotificationRecords.recordingAllowed(pkg)) {
                            val ticker = notification.tickerText?.toString().orEmpty()
                            val channel = runCatching { notification.channelId }.getOrNull().orEmpty()
                            val foreground =
                                (notification.flags and android.app.Notification.FLAG_FOREGROUND_SERVICE) != 0
                            val autoCancel = (notification.flags and android.app.Notification.FLAG_AUTO_CANCEL) != 0
                            NotificationRecords.record(
                                pkg,
                                notification.`when`.takeIf { it > 0L } ?: System.currentTimeMillis(),
                                user,
                                id,
                                title,
                                text,
                                ticker,
                                channel,
                                notification.visibility,
                                foreground,
                                autoCancel,
                            )
                        }
                    }
                    if (!enabled()) return
                    // per-app 名单：非空则仅这些应用的通知亮屏
                    val apps = wakeApps()
                    if (apps.isNotEmpty()) {
                        val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
                        val pkg = param.args.filterIsInstance<String>().firstOrNull { pkgRe.matches(it) && !it.contains("*") }
                        if (pkg == null || !apps.contains(pkg)) return
                    }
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

    private fun userId(param: XC_MethodHook.MethodHookParam): Int {
        val types = (param.method as? java.lang.reflect.Executable)?.parameterTypes ?: return 0
        val notificationIndex = types.indexOf(android.app.Notification::class.java)
        if (notificationIndex < 0) return 0
        val trailingIntIndex = types.drop(notificationIndex + 1)
            .indexOfFirst { it == Int::class.javaPrimitiveType }
            .takeIf { it >= 0 }
            ?.plus(notificationIndex + 1)
            ?: return 0
        return param.args[trailingIntIndex] as? Int ?: 0
    }

    private fun notificationId(param: XC_MethodHook.MethodHookParam): Int {
        val types = (param.method as? java.lang.reflect.Executable)?.parameterTypes ?: return 0
        val notificationIndex = types.indexOf(android.app.Notification::class.java)
        if (notificationIndex < 0) return 0
        for (i in notificationIndex - 1 downTo 0) {
            if (types[i] == Int::class.javaPrimitiveType) {
                return param.args[i] as? Int ?: 0
            }
        }
        return 0
    }

    private fun firstText(extras: android.os.Bundle?, vararg keys: String): String {
        if (extras == null) return ""
        keys.forEach { key ->
            val value = runCatching { extras.get(key) }.getOrNull()
            val text = when (value) {
                is CharSequence -> value.toString()
                else -> null
            }
            if (!text.isNullOrBlank()) return text
        }
        return ""
    }
}

/**
 * 自启拦截·第一步：进程启动观测（只读，仅打日志）。
 * Hook ProcessList.startProcessLocked 全重载，扫描参数里的 ProcessRecord（取 processName）
 * 与 HostingRecord（取 mType: activity/broadcast/service/contentprovider），用于摸清自启来源。
 * 纯反射 + try/catch，不改变任何行为，零崩溃风险。
 */
object ProcStartObserver {
    /**
     * 引擎/合并包自身包名：永不参与任何进程启动拦截。
     * 说明：单 APK 合并 Phase 4.4 已移除跨进程 PrefsProvider（官方 UI 与引擎同进程直连 Prefs），
     * 但自豁免仍保留——避免引擎服务/Provider/组件自身被后台启动规则拦截，也避免 UI 与 hook 自相残杀。
     */
    private const val SELF_PKG = "com.tomcat927.thanox.pro"
    private val seen = java.util.concurrent.atomic.AtomicInteger(0)
    private val dbg = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var lastRead = 0L
    @Volatile private var autoSet: Set<String> = emptySet()
    @Volatile private var lockSet: Set<String> = emptySet()
    @Volatile private var exemptSet: Set<String> = emptySet()      // 全局白名单/后台保护/前台豁免
    @Volatile private var autoEnabled: Boolean = true              // 后台启动全局开关（false=整体放行）
    @Volatile private var fgPkg: String = ""                        // 当前前台包名

    // 防 OOM 两道闸（日志限流 + 熔断）统一走共享 BlockGuard（见文件顶部）。

    private fun readPkgs(vararg paths: String): Set<String> {
        val set = HashSet<String>()
        for (p in paths) {
            try {
                val f = java.io.File(p)
                if (f.exists() && f.canRead()) f.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { set.add(it) }
            } catch (_: Throwable) { }
        }
        return set
    }

    /** 全局门控哨兵：文件存在且内容为 "1" ⇒ 该功能整体停用（官方全局主开关=关）。默认无文件=启用。 */
    private fun offFlag(path: String): Boolean = try {
        val f = java.io.File(path)
        f.exists() && f.canRead() && f.readText().trim() == "1"
    } catch (_: Throwable) { false }

    /** 3 秒缓存读取两份名单：自启黑名单(仅后台来源) / 应用锁名单(所有来源,含 activity)。 */
    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            autoSet = readPkgs("/data/system/thanox_x/autostart_block", "/data/local/tmp/thanox/autostart_block")
            lockSet = readPkgs("/data/system/thanox_x/applock_block")
            exemptSet = readPkgs("/data/system/thanox_x/exempt_pkgs")
            autoEnabled = !offFlag("/data/system/thanox_x/autostart_block_off")
            fgPkg = runCatching { java.io.File("/data/system/thanox_x/foreground_pkg").readText().trim() }.getOrDefault("")
        }
    }

    /**
     * 追加一条启动记录到 /data/system/thanox_x/start_log（对齐官方 StartRecord：允许/阻止 + 方法 + 来源）。
     * 行格式：`MM-dd HH:mm:ss|allow|pkg|method|starter`；文件超 200KB 时只留最近 500 行。
     * 尽力省电开启（/data/system/thanox_x/start_log_off 存在）时不写入。
     */
    private val recentRec = java.util.HashMap<String, Long>()

    private fun record(result: String, pkg: String, method: String, starter: String) {
        try {
            if (java.io.File("/data/system/thanox_x/start_log_off").exists()) return
            // 同一应用同一方式 60 秒内只留一条，避免高频进程启动把日志刷爆
            val key = "$pkg|$method|$result"
            val now = SystemClock.elapsedRealtime()
            synchronized(recentRec) {
                val last = recentRec[key] ?: 0L
                if (now - last < 60_000L) return
                if (recentRec.size > 400) recentRec.clear()
                recentRec[key] = now
            }
            val f = java.io.File("/data/system/thanox_x/start_log")
            val ts = java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.getDefault())
                .format(java.util.Date())
            f.appendText("$ts|$result|$pkg|$method|${starter.replace("|", "/")}\n")
            if (f.length() > 200_000L) {
                val keep = f.readLines().takeLast(500)
                f.writeText(keep.joinToString("\n") + "\n")
            }
        } catch (_: Throwable) {
        }
    }

    /** 后台启动来源的发起方包名（HostingRecord 的 defining 信息），取不到返回空。 */
    private fun starterOf(param: XC_MethodHook.MethodHookParam): String {
        for (a in param.args) {
            if (a == null || !a.javaClass.name.endsWith("HostingRecord")) continue
            val byMethod = runCatching { XposedHelpers.callMethod(a, "getDefiningProcessName") as? String }.getOrNull()
            if (!byMethod.isNullOrBlank()) return byMethod
            val byField = runCatching { XposedHelpers.getObjectField(a, "mDefiningProcessName") as? String }.getOrNull()
            if (!byField.isNullOrBlank()) return byField
        }
        return ""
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
                    refresh()
                    if (autoSet.isEmpty() && lockSet.isEmpty()) return
                    val (pkg, type) = dataOf(param)
                    if (pkg == null) return
                    // 自豁免：引擎自身（含其 ContentProvider 冷启动）永不被本 hook 拦截
                    if (pkg == SELF_PKG) return
                    val isBg = type == "broadcast" || type == "service" || type == "content provider" || type == "contentprovider"
                    // 豁免：全局白名单/后台保护名单，或该应用当前在前台（对齐官方：只拦真正后台启动）
                    val exempt = exemptSet.contains(pkg) || pkg == fgPkg
                    // 应用锁：名单内禁止任何来源的启动（含 activity 冷启动）
                    if (lockSet.contains(pkg)) {
                        // 应用锁只在后台来源熔断，避免后台服务风暴把前台 activity 的应用锁解除（免锁进）
                        if (isBg && BlockGuard.tripped("applock|$pkg")) return
                        var ok = false
                        runCatching { param.setResult(null); ok = true }
                        BlockGuard.log("applock|$pkg") { "[Thanox] blocked applock: $pkg type=$type setResult=$ok" }
                        record("block", pkg, type, starterOf(param))
                        return
                    }
                    // 自启拦截：仅后台来源
                    // 全局主开关关（autoEnabled=false）时整体放行，即便该应用在名单内
                    if (autoEnabled && autoSet.contains(pkg) && isBg) {
                        if (exempt) {
                            record("allow", pkg, type, starterOf(param))
                        } else {
                            if (BlockGuard.tripped("auto|$pkg")) return
                            var ok = false
                            runCatching { param.setResult(null); ok = true }
                            BlockGuard.log("auto|$pkg") { "[Thanox] blocked autostart: $pkg type=$type setResult=$ok" }
                            record("block", pkg, type, starterOf(param))
                        }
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

/**
 * 唤醒锁拦截：hook PowerManagerService.acquireWakeLockInternal，名单内应用申请 WakeLock 时跳过（不放行）。
 * Android13 签名：acquireWakeLockInternal(IBinder, int flags, String tag, String packageName, WorkSource, String historyTag, int uid, int pid)
 * 名单 /data/system/thanox_x/wakelock_block（默认空=惰性）。
 */
object WakelockBlockHook {
    private val cnt = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var lastRead = 0L
    @Volatile private var set: Set<String> = emptySet()      // 包级：整包拦截
    @Volatile private var tags: Set<String> = emptySet()     // tag 级：pkg#tag
    @Volatile private var enabled = true

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            try {
                val ef = java.io.File("/data/system/thanox_x/wakelock_enabled")
                enabled = !(ef.exists() && ef.canRead() && ef.readText().trim() == "0")
            } catch (_: Throwable) {
                enabled = true
            }
            try {
                val f = java.io.File("/data/system/thanox_x/wakelock_block")
                val lines = if (f.exists() && f.canRead()) f.readLines().map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") } else emptyList()
                // 兼容：pkg（整包）/ pkg#tag（精确）/ 官方导入 pkg-tag（视为整包）
                set = lines.filter { !it.contains("#") }.map { it.substringBefore("-") }.toHashSet()
                tags = lines.filter { it.contains("#") }.toHashSet()
            } catch (_: Throwable) {
                set = emptySet(); tags = emptySet()
            }
        }
    }

    fun install(cl: ClassLoader) {
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    refresh()
                    if (!enabled) return
                    val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
                    var pkg = param.args.filterIsInstance<String>()
                        .firstOrNull { pkgRe.matches(it) && !it.contains("*") }
                    val tag = runCatching { param.args.getOrNull(2) as? String }.getOrNull() ?: ""
                    val n = cnt.incrementAndGet()
                    val blocked = pkg != null && (set.contains(pkg) || tags.contains("$pkg#$tag"))
                    if (n <= 30 && pkg != null) {
                        XposedBridge.log("[Thanox] wake-check: pkg=$pkg tag=$tag block=$blocked enabled=$enabled")
                    }
                    if (pkg != null && blocked) {
                        if (BlockGuard.tripped("wakelock|$pkg")) return
                        var ok = false
                        runCatching { param.setResult(null); ok = true }
                        BlockGuard.log("wakelock|$pkg") { "[Thanox] blocked wakelock: $pkg tag=$tag setResult=$ok" }
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            val pms = XposedHelpers.findClass("com.android.server.power.PowerManagerService", cl)
            XposedBridge.hookAllMethods(pms, "acquireWakeLockInternal", cb)
            XposedBridge.log("[Thanox] WakelockBlockHook installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/**
 * 权限访问提醒：hook AppOpsService.noteOperation / startOperation，监控名单应用的敏感权限使用并记录提醒。
 * 名单 /data/system/thanox_x/perm_notify（每行包名，或 "*" 表示全部；默认空=惰性）。
 */
object PermNotifyHook {
    @Volatile private var lastRead = 0L
    @Volatile private var set: Set<String> = emptySet()
    private val cnt = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var watch: Set<String> = emptySet()

    private fun readSet(path: String): Set<String> = try {
        val f = java.io.File(path)
        if (f.exists() && f.canRead()) f.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet() else emptySet()
    } catch (_: Throwable) { emptySet() }

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            set = readSet("/data/system/thanox_x/perm_notify")
            watch = readSet("/data/system/thanox_x/watch_apps")
        }
    }

    private fun monitored(pkg: String): Boolean =
        set.contains("*") || set.contains(pkg) || watch.contains(pkg)

    private fun sensitive(op: String): Boolean =
        Regex("CAMERA|AUDIO|LOCATION|CONTACT|SMS|CALL|MICROPHONE|CLIPBOARD|RECORD|BODY_SENSORS|READ_|WRITE_")
            .containsMatchIn(op.uppercase())

    @Volatile private var appCtx: android.content.Context? = null
    private val lastNotif = java.util.HashMap<String, Long>()

    private fun ctxOf(o: Any?): android.content.Context? {
        appCtx?.let { return it }
        if (o == null) return null
        val c = runCatching { XposedHelpers.callMethod(o, "getContext") as? android.content.Context }.getOrNull()
            ?: runCatching { XposedHelpers.getObjectField(o, "mContext") as? android.content.Context }.getOrNull()
        appCtx = c
        return c
    }

    private fun remind(ctx: android.content.Context, pkg: String, op: String) {
        synchronized(lastNotif) {
            val now = System.currentTimeMillis()
            val last = lastNotif[pkg] ?: 0L
            if (now - last < 15000) return
            lastNotif[pkg] = now
        }
        try {
            val nm = ctx.getSystemService(android.app.NotificationManager::class.java) ?: return
            val ch = "thanox_watch"
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                runCatching { nm.createNotificationChannel(android.app.NotificationChannel(ch, "受监视提醒", android.app.NotificationManager.IMPORTANCE_HIGH)) }
            }
            val b = if (android.os.Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(ctx, ch) else android.app.Notification.Builder(ctx)
            b.setContentTitle("受监视：$pkg").setContentText("使用了敏感权限 $op").setSmallIcon(android.R.drawable.ic_dialog_alert).setAutoCancel(true)
            nm.notify(("wt_" + pkg).hashCode(), b.build())
            XposedBridge.log("[Thanox] remind posted: $pkg $op")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }

    private fun opName(code: Int): String =
        runCatching {
            val cls = Class.forName("android.app.AppOpsManager")
            cls.getMethod("opToName", Integer.TYPE).invoke(null, code) as? String
        }.getOrNull() ?: "op#$code"

    /** 追加一条敏感权限使用记录到 /data/system/thanox_x/perm_log（供 App 权限管理页读取）。 */
    private fun record(pkg: String, op: String) {
        try {
            val f = java.io.File("/data/system/thanox_x/perm_log")
            val ts = java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
            f.appendText("$ts  $pkg  $op\n")
            if (f.length() > 300_000L) {
                val keep = f.readLines().takeLast(800)
                f.writeText(keep.joinToString("\n") + "\n")
            }
        } catch (_: Throwable) { }
    }

    fun install(cl: ClassLoader) {
        val dbg = java.util.concurrent.atomic.AtomicInteger(0)
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
                    val pkg = param.args.filterIsInstance<String>().firstOrNull { pkgRe.matches(it) && !it.contains("*") }
                    val ints = param.args.filterIsInstance<Int>()
                    val dn = dbg.incrementAndGet()
                    if (dn <= 25) {
                        XposedBridge.log("[Thanox] appops-call ${param.method?.name} pkg=$pkg ints=$ints")
                    }
                    refresh()
                    if ((set.isEmpty() && watch.isEmpty()) || pkg == null) return
                    if (!monitored(pkg)) return
                    val code = ints.firstOrNull { it in 0..300 } ?: return
                    val name = opName(code)
                    if (!sensitive(name)) return
                    runCatching { record(pkg, name) }
                    if (watch.contains(pkg)) ctxOf(param.thisObject)?.let { runCatching { remind(it, pkg, name) } }
                    if (cnt.incrementAndGet() <= 2000) {
                        XposedBridge.log("[Thanox] perm-use: $pkg op=$name")
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            val aos = XposedHelpers.findClass("com.android.server.appop.AppOpsService", cl)
            for (m in arrayOf("noteOperation", "noteOperationUnchecked", "startOperation", "startOperationImpl", "checkOperation")) {
                XposedBridge.hookAllMethods(aos, m, cb)
            }
            XposedBridge.log("[Thanox] PermNotifyHook installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/**
 * 隐匿（隐藏应用）：hook PackageManagerService 的查询/列表 API，返回结果中过滤掉 /data/system/thanox_x/hide_apps 名单内的包。
 * 覆盖 getInstalledPackages / getInstalledApplications(返回 ParceledListSlice) 与 queryIntentActivities*(返回 List<ResolveInfo>)。
 * 名单默认空=惰性。
 */
object HideAppsHook {
    @Volatile private var lastRead = 0L
    @Volatile private var hide: Set<String> = emptySet()

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            hide = try {
                val f = java.io.File("/data/system/thanox_x/hide_apps")
                if (f.exists() && f.canRead()) f.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet() else emptySet()
            } catch (_: Throwable) { emptySet() }
        }
    }

    private fun pkgOf(e: Any?): String? {
        if (e == null) return null
        return try {
            if (e.javaClass.name.endsWith("ResolveInfo")) {
                val ai = XposedHelpers.getObjectField(e, "activityInfo")
                XposedHelpers.getObjectField(ai, "packageName") as? String
            } else {
                XposedHelpers.getObjectField(e, "packageName") as? String
            }
        } catch (_: Throwable) { null }
    }

    private fun filterResult(res: Any, hidden: Set<String>): Any? {
        return try {
            val cn = res.javaClass.name
            if (cn.contains("ParceledListSlice")) {
                val list = res.javaClass.getMethod("getList").invoke(res) as? List<*> ?: return null
                val kept = list.filter { pkgOf(it) !in hidden }
                if (kept.size == list.size) null
                else res.javaClass.getConstructor(List::class.java).newInstance(kept)
            } else if (res is List<*>) {
                val kept = res.filter { pkgOf(it) !in hidden }
                if (kept.size == res.size) null else kept
            } else null
        } catch (_: Throwable) { null }
    }

    fun install(cl: ClassLoader) {
        val dbg = java.util.concurrent.atomic.AtomicInteger(0)
        val cb = object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                try {
                    refresh()
                    val res = param.result ?: return
                    if (dbg.incrementAndGet() <= 12) {
                        val sz = runCatching {
                            when {
                                res.javaClass.name.contains("ParceledListSlice") -> (res.javaClass.getMethod("getList").invoke(res) as? List<*>)?.size
                                res is List<*> -> res.size
                                else -> null
                            }
                        }.getOrNull()
                        XposedBridge.log("[Thanox] hidecheck ${param.method?.name} cls=${res.javaClass.simpleName} size=$sz hide=${hide.size}")
                    }
                    if (hide.isEmpty()) return
                    val filtered = filterResult(res, hide)
                    if (filtered != null) {
                        param.result = filtered
                        XposedBridge.log("[Thanox] hide-filter applied: ${param.method?.name}")
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            val targets = arrayOf(
                "com.android.server.pm.PackageManagerService",
                "com.android.server.pm.ComputerEngine"
            )
            for (tn in targets) {
                val c = runCatching { XposedHelpers.findClass(tn, cl) }.getOrNull() ?: continue
                for (m in arrayOf("getInstalledPackages", "getInstalledApplications", "queryIntentActivitiesInternal", "queryIntentActivities")) {
                    XposedBridge.hookAllMethods(c, m, cb)
                }
            }
            XposedBridge.log("[Thanox] HideAppsHook installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/**
 * 包查询拦截：名单(/data/system/thanox_x/pkg_query_block)内的调用方，查询已安装包/应用列表时返回空（隐私：对指定 App 隐藏系统已装应用）。
 * 依据 Binder.getCallingUid() 判定调用方；名单默认空=惰性。可被 `pm list packages`(caller=com.android.shell) 触发验证。
 */
object PkgQueryBlockHook {
    @Volatile private var lastRead = 0L
    @Volatile private var block: Set<String> = emptySet()
    @Volatile private var clRef: ClassLoader? = null

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            block = try {
                val f = java.io.File("/data/system/thanox_x/pkg_query_block")
                if (f.exists() && f.canRead()) f.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet() else emptySet()
            } catch (_: Throwable) { emptySet() }
        }
    }

    private fun callerPkgs(): Array<String> = try {
        val uid = android.os.Binder.getCallingUid()
        val ag = XposedHelpers.findClass("android.app.AppGlobals", clRef)
        val ipm = XposedHelpers.callStaticMethod(ag, "getPackageManager")
        @Suppress("UNCHECKED_CAST")
        val names = XposedHelpers.callMethod(ipm, "getPackagesForUid", uid) as? Array<String>
        names ?: emptyArray()
    } catch (_: Throwable) { emptyArray() }

    private fun emptyLike(res: Any): Any? = try {
        when {
            res.javaClass.name.contains("ParceledListSlice") ->
                res.javaClass.getConstructor(List::class.java).newInstance(emptyList<Any>())
            res is List<*> -> emptyList<Any>()
            else -> null
        }
    } catch (_: Throwable) { null }

    fun install(cl: ClassLoader) {
        clRef = cl
        val dbg = java.util.concurrent.atomic.AtomicInteger(0)
        val cb = object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                try {
                    refresh()
                    if (block.isEmpty()) return
                    val res = param.result ?: return
                    val callers = callerPkgs()
                    if (callers.isEmpty() || callers.none { block.contains(it) }) return
                    val empty = emptyLike(res) ?: return
                    param.result = empty
                    if (dbg.incrementAndGet() <= 20) {
                        XposedBridge.log("[Thanox] blocked pkg-query caller=${callers.joinToString("/")} method=${param.method?.name}")
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            val targets = arrayOf(
                "com.android.server.pm.PackageManagerService",
                "com.android.server.pm.ComputerEngine"
            )
            for (tn in targets) {
                val c = runCatching { XposedHelpers.findClass(tn, cl) }.getOrNull() ?: continue
                for (m in arrayOf("getInstalledPackages", "getInstalledApplications")) {
                    XposedBridge.hookAllMethods(c, m, cb)
                }
            }
            XposedBridge.log("[Thanox] PkgQueryBlockHook installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/**
 * JobScheduler 拦截：名单(/data/system/thanox_x/job_block)内的应用，系统调度其 Job 时拒绝（RESULT_FAILURE）。
 * hook system_server JobSchedulerService 的 schedule/scheduleAsPackage；名单默认空=惰性、仅打调试日志。
 */
object JobBlockHook {
    @Volatile private var lastRead = 0L
    @Volatile private var block: Set<String> = emptySet()
    private val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            block = try {
                val f = java.io.File("/data/system/thanox_x/job_block")
                if (f.exists() && f.canRead()) f.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet() else emptySet()
            } catch (_: Throwable) { emptySet() }
        }
    }

    fun install(cl: ClassLoader) {
        val dbg = java.util.concurrent.atomic.AtomicInteger(0)
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    refresh()
                    val ji = param.args.filterIsInstance<android.app.job.JobInfo>().firstOrNull()
                    var pkg = runCatching { ji?.service?.packageName }.getOrNull()
                    if (pkg == null) pkg = param.args.filterIsInstance<String>().firstOrNull { pkgRe.matches(it) }
                    if (pkg == null) return
                    val n = dbg.incrementAndGet()
                    if (n <= 60) XposedBridge.log("[Thanox] job-schedule: $pkg")
                    if (block.isNotEmpty() && block.contains(pkg)) {
                        if (BlockGuard.tripped("job|$pkg")) return
                        var ok = false
                        runCatching { param.setResult(0); ok = true }   // JobScheduler.RESULT_FAILURE
                        BlockGuard.log("job|$pkg") { "[Thanox] blocked job-schedule: $pkg setResult=$ok" }
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            var hooked = 0
            val jiCls = android.app.job.JobInfo::class.java
            for (tn in arrayOf(
                "com.android.server.job.JobSchedulerService",
                "com.android.server.job.JobSchedulerService\$JobSchedulerStub"
            )) {
                val c = runCatching { XposedHelpers.findClass(tn, cl) }.getOrNull() ?: continue
                for (m in c.declaredMethods) {
                    if (m.name.contains("schedule", true) && m.parameterTypes.any { it == jiCls }) {
                        runCatching { XposedBridge.hookMethod(m, cb); hooked++ }
                    }
                }
            }
            XposedBridge.log("[Thanox] JobBlockHook installed (hooked=$hooked)")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/**
 * 隐私伪装记录（对齐官方 PrivacyCheatRecord / CheatRecordViewerActivity）：
 * 在 system_server / com.android.phone / providers.settings 进程里把每次伪装命中追加到
 * `/data/system/thanox_x/cheat_log`，行格式 `epochMillis|pkg|op|fakeValue`。
 * 文件由 App 预先创建为 666（见 core/PrivacyRecords.ensure），此处只追加；记录关闭时跳过。
 */
object CheatLog {
    private const val FILE = "/data/system/thanox_x/cheat_log"
    private const val FILE_OFF = "/data/system/thanox_x/cheat_log_off"
    private val recent = java.util.HashMap<String, Long>()

    @Synchronized
    fun write(pkg: String, op: String, value: String) {
        try {
            if (java.io.File(FILE_OFF).exists()) return
            val f = java.io.File(FILE)
            if (!f.exists()) return          // App 未创建/放权 → 不冒险创建 600 文件
            // 同应用同字段 5s 内只记一条，避免高频查询刷爆日志
            val key = "$pkg|$op"
            val now = SystemClock.elapsedRealtime()
            val last = recent[key] ?: 0L
            if (now - last < 5_000L) return
            if (recent.size > 500) recent.clear()
            recent[key] = now
            f.appendText("${System.currentTimeMillis()}|${pkg.replace("|", "/")}|$op|${value.replace("|", "/")}\n")
            if (f.length() > 200_000L) {
                val keep = f.readLines().takeLast(400)
                f.writeText(keep.joinToString("\n") + "\n")
            }
        } catch (_: Throwable) {
        }
    }
}

/**
 * 设备标识伪装（隐私）：在 com.android.phone 进程 hook 设备标识查询方法，对名单(/data/local/tmp/thanox_device_spoof)内调用方返回伪造值。
 * 需模块作用域包含 com.android.phone。名单放 /data/local/tmp（world-readable，phone 进程可读）。
 */
object DeviceSpoofHook {
    private const val KEY = "thanox_device_spoof"
    private const val FAKE = "490154203237518"   // 伪 IMEI
    @Volatile private var lastRead = 0L
    @Volatile private var set: Set<String> = emptySet()
    @Volatile private var clRef: ClassLoader? = null
    @Volatile private var appCtx: android.content.Context? = null
    private val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    private fun ctx(): android.content.Context? {
        appCtx?.let { return it }
        return try {
            val at = XposedHelpers.findClass("android.app.ActivityThread", clRef)
            val cur = XposedHelpers.callStaticMethod(at, "currentActivityThread")
            val c = XposedHelpers.callMethod(cur, "getSystemContext") as? android.content.Context
            appCtx = c; c
        } catch (_: Throwable) { null }
    }

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            set = try {
                val c = ctx() ?: return
                val v = android.provider.Settings.Global.getString(c.contentResolver, KEY) ?: ""
                v.split(',').map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
            } catch (_: Throwable) { emptySet() }
        }
    }

    fun install(cl: ClassLoader) {
        clRef = cl
        val dbg = java.util.concurrent.atomic.AtomicInteger(0)
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    refresh()
                    val pkg = param.args.filterIsInstance<String>().firstOrNull { pkgRe.matches(it) && !it.contains("*") } ?: return
                    val n = dbg.incrementAndGet()
                    if (n <= 30) XposedBridge.log("[Thanox] device-id call: $pkg method=${param.method?.name}")
                    if (set.contains(pkg)) {
                        param.setResult(FAKE)
                        val mn = param.method?.name ?: ""
                        val op = when {
                            mn.contains("Meid", true) -> "MEID"
                            mn.contains("Imei", true) -> "IMEI"
                            mn.contains("SubscriberId", true) -> "IMSI"
                            mn.contains("SimSerial", true) -> "SIM 序列号"
                            else -> "设备 ID"
                        }
                        CheatLog.write(pkg, op, FAKE)
                        XposedBridge.log("[Thanox] spoofed device-id: $pkg method=$mn -> $FAKE")
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            var hooked = 0
            val re = Regex("(DeviceId|Imei|Meid|SubscriberId|SimSerialNumber|UniqueDeviceId|DeviceIdForPhone)", RegexOption.IGNORE_CASE)
            for (tn in arrayOf("com.android.phone.PhoneInterfaceManager", "com.android.internal.telephony.PhoneInterfaceManager")) {
                val c = runCatching { XposedHelpers.findClass(tn, cl) }.getOrNull() ?: continue
                for (m in c.declaredMethods) {
                    if (re.containsMatchIn(m.name) && m.returnType == String::class.java &&
                        m.parameterTypes.any { it == String::class.java }) {
                        runCatching { XposedBridge.hookMethod(m, cb); hooked++ }
                    }
                }
            }
            XposedBridge.log("[Thanox] DeviceSpoofHook installed (hooked=$hooked)")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/**
 * ANDROID_ID 伪装：hook SettingsProvider.call，对名单调用方查询 android_id(GET_secure)时替换返回值为伪造值。
 * 名单走 system property thanox.androidid_spoof（逗号分隔包名）；需模块作用域含 com.android.providers.settings。
 */
object AndroidIdSpoofHook {
    private const val PROP = "thanox.androidid_spoof"
    private const val FAKE = "9774d56d682e549c"
    @Volatile private var lastRead = 0L
    @Volatile private var set: Set<String> = emptySet()
    @Volatile private var clRef: ClassLoader? = null
    private val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    private fun prop(key: String, def: String): String = try {
        val c = XposedHelpers.findClass("android.os.SystemProperties", clRef)
        XposedHelpers.callStaticMethod(c, "get", key, def) as? String ?: def
    } catch (_: Throwable) { def }

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            set = prop(PROP, "").split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        }
    }

    private fun callerPkgs(): Array<String> = try {
        val uid = android.os.Binder.getCallingUid()
        val ag = XposedHelpers.findClass("android.app.AppGlobals", clRef)
        val ipm = XposedHelpers.callStaticMethod(ag, "getPackageManager")
        @Suppress("UNCHECKED_CAST")
        XposedHelpers.callMethod(ipm, "getPackagesForUid", uid) as? Array<String> ?: emptyArray()
    } catch (_: Throwable) { emptyArray() }

    fun install(cl: ClassLoader) {
        clRef = cl
        val dbg = java.util.concurrent.atomic.AtomicInteger(0)
        val cb = object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                try {
                    refresh()
                    if (set.isEmpty()) return
                    val bundle = param.result as? android.os.Bundle ?: return
                    val method = param.args.getOrNull(0) as? String ?: return
                    val name = param.args.getOrNull(1) as? String ?: return
                    if (!name.equals("android_id", true)) return
                    if (!method.equals("GET_secure", true) && !method.lowercase().contains("secure")) return
                    val callers = callerPkgs()
                    if (callers.isEmpty() || callers.none { set.contains(it) }) return
                    bundle.putString("value", FAKE)
                    CheatLog.write(callers.first { set.contains(it) }, "Android ID", FAKE)
                    if (dbg.incrementAndGet() <= 20) {
                        XposedBridge.log("[Thanox] spoofed android_id: ${callers.joinToString("/")} -> $FAKE")
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            var hooked = 0
            val sp = XposedHelpers.findClass("com.android.providers.settings.SettingsProvider", cl)
            for (m in sp.declaredMethods) {
                if (m.name == "call" && m.parameterTypes.size == 3) {
                    runCatching { XposedBridge.hookMethod(m, cb); hooked++ }
                }
            }
            XposedBridge.log("[Thanox] AndroidIdSpoofHook installed (hooked=$hooked)")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/**
 * 序列号伪装：hook system_server DeviceIdentifiersPolicy 的 getSerial/getSerialForPackage，
 * 对名单调用方返回伪造序列号。名单走 system property thanox.serial_spoof（逗号包名）。
 */
object SerialSpoofHook {
    private const val PROP = "thanox.serial_spoof"
    private const val FAKE = "THANOXFAKE01"
    @Volatile private var lastRead = 0L
    @Volatile private var set: Set<String> = emptySet()
    @Volatile private var clRef: ClassLoader? = null
    private val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    private fun prop(key: String, def: String): String = try {
        val c = XposedHelpers.findClass("android.os.SystemProperties", clRef)
        XposedHelpers.callStaticMethod(c, "get", key, def) as? String ?: def
    } catch (_: Throwable) { def }

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead > 3000) {
            lastRead = now
            set = prop(PROP, "").split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        }
    }

    private fun callerPkgs(): Array<String> = try {
        val uid = android.os.Binder.getCallingUid()
        val ag = XposedHelpers.findClass("android.app.AppGlobals", clRef)
        val ipm = XposedHelpers.callStaticMethod(ag, "getPackageManager")
        @Suppress("UNCHECKED_CAST")
        XposedHelpers.callMethod(ipm, "getPackagesForUid", uid) as? Array<String> ?: emptyArray()
    } catch (_: Throwable) { emptyArray() }

    fun install(cl: ClassLoader) {
        clRef = cl
        val dbg = java.util.concurrent.atomic.AtomicInteger(0)
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    refresh()
                    var pkg = param.args.filterIsInstance<String>().firstOrNull { pkgRe.matches(it) }
                    if (pkg == null) pkg = callerPkgs().firstOrNull()
                    val n = dbg.incrementAndGet()
                    if (n <= 20 && pkg != null) XposedBridge.log("[Thanox] serial call: $pkg method=${param.method?.name}")
                    if (set.isNotEmpty() && pkg != null && set.contains(pkg)) {
                        param.setResult(FAKE)
                        CheatLog.write(pkg, "序列号", FAKE)
                        XposedBridge.log("[Thanox] spoofed serial: $pkg -> $FAKE")
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            var hooked = 0
            val c = runCatching {
                XposedHelpers.findClass("com.android.server.os.DeviceIdentifiersPolicyService\$DeviceIdentifiersPolicy", cl)
            }.getOrNull()
            if (c != null) {
                for (m in arrayOf("getSerial", "getSerialForPackage")) {
                    runCatching { XposedBridge.hookAllMethods(c, m, cb); hooked++ }
                }
            }
            XposedBridge.log("[Thanox] SerialSpoofHook installed (hooked=$hooked)")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}

/**
 * app 级传感器拦截：在目标应用进程 hook SystemSensorManager，按 config property thanox.sensor_block(逗号包名)
 * 对该应用注册/查询传感器返回空/阻止。需模块作用域包含目标应用。
 */
object SensorBlockHook {
    private const val PROP = "thanox.sensor_block"
    private const val GKEY = "thanox_sensor_block"

    private fun ctx(cl: ClassLoader): android.content.Context? = try {
        val at = XposedHelpers.findClass("android.app.ActivityThread", cl)
        val app = runCatching { XposedHelpers.callStaticMethod(at, "currentApplication") as? android.content.Context }.getOrNull()
        if (app != null) app else runCatching {
            val cur = XposedHelpers.callStaticMethod(at, "currentActivityThread")
            XposedHelpers.callMethod(cur, "getSystemContext") as? android.content.Context
        }.getOrNull()
    } catch (_: Throwable) { null }

    private fun blocked(cl: ClassLoader, pkg: String): Boolean = try {
        val c = ctx(cl)
        val g = c?.let { runCatching { android.provider.Settings.Global.getString(it.contentResolver, GKEY) }.getOrNull() } ?: ""
        val raw = if (g.isNotBlank()) g else {
            val sp = XposedHelpers.findClass("android.os.SystemProperties", cl)
            XposedHelpers.callStaticMethod(sp, "get", PROP, "") as? String ?: ""
        }
        raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.contains(pkg)
    } catch (_: Throwable) { false }

    fun install(cl: ClassLoader, pkg: String) {
        val dbg = java.util.concurrent.atomic.AtomicInteger(0)
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    val name = param.method?.name ?: return
                    val n = dbg.incrementAndGet()
                    if (n <= 20) XposedBridge.log("[Thanox] sensor call: $pkg method=$name")
                    if (!blocked(cl, pkg)) return
                    // sensor 只做日志限流（不熔断：正常 App 会高频查传感器，熔断会削弱拦截语义）
                    when {
                        name.startsWith("register") -> {
                            param.setResult(false)
                            BlockGuard.log("sensor|$pkg") { "[Thanox] blocked sensor: $pkg method=$name" }
                        }
                        name == "requestTriggerSensor" -> {
                            param.setResult(false)
                            BlockGuard.log("sensor|$pkg") { "[Thanox] blocked sensor: $pkg method=$name" }
                        }
                        name == "createSensorEventQueue" || name == "createDirectChannel" -> {
                            param.setResult(null)
                            BlockGuard.log("sensor|$pkg") { "[Thanox] blocked sensor: $pkg method=$name" }
                        }
                        name == "getDefaultSensor" -> {
                            param.setResult(null)
                            BlockGuard.log("sensor|$pkg") { "[Thanox] blocked sensor: $pkg method=$name" }
                        }
                        name == "getSensorList" || name == "getFullSensorList" -> {
                            param.setResult(emptyList<Any>())
                            BlockGuard.log("sensor|$pkg") { "[Thanox] blocked sensor: $pkg method=$name" }
                        }
                    }
                } catch (_: Throwable) {
                }
            }
        }
        try {
            var installedAny = false
            for (clsName in arrayOf("android.hardware.SystemSensorManager", "android.hardware.SensorManager")) {
                val sm = runCatching { XposedHelpers.findClass(clsName, cl) }.getOrNull() ?: continue
                for (m in arrayOf(
                    "registerListenerImpl", "registerListener",
                    "requestTriggerSensor", "createSensorEventQueue", "createDirectChannel",
                    "getDefaultSensor", "getSensorList", "getFullSensorList"
                )) {
                    runCatching { XposedBridge.hookAllMethods(sm, m, cb) }
                }
                installedAny = true
            }
            XposedBridge.log("[Thanox] SensorBlockHook installed for $pkg (any=$installedAny)")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}
