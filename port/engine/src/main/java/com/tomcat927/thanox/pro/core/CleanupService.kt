package com.tomcat927.thanox.pro.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.tomcat927.thanox.pro.LockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * 后台守护服务（v0.3+）：
 *  - 锁屏延时清理：息屏后延迟 N 分钟清理后台第三方应用（白名单豁免），亮屏则取消
 *  - 划卡即停：轮询最近任务，检测「从最近任务划掉」的 App 即强停；
 *    范围可选「仅任务清理名单」或「全部应用（后台运行白名单/后台保护豁免）」
 *  - 场景触发：灭屏 / 充电 / 指定前台 App 时执行 Profile
 */
class CleanupService : Service() {

    companion object {
        const val CHANNEL = "thanox_guard"
        const val NOTIF_ID = 1001
        const val ACTION_CLEANUP_NOW = "com.tomcat927.thanox.pro.CLEANUP_NOW"

        @JvmStatic
        fun cleanupIntent(context: Context): Intent =
            Intent(context, CleanupService::class.java)
                .setAction(ACTION_CLEANUP_NOW)
    }

    private val main = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null
    private var pendingKill: Runnable? = null
    private var pendingFreeze: Runnable? = null
    private var scope: CoroutineScope? = null

    // 第三方应用集合缓存（全局划卡即停用，60s 刷新一次）
    private var thirdAt = 0L
    private var thirdCache: Set<String> = emptySet()
    private fun thirdPartyCached(): Set<String> {
        val now = System.currentTimeMillis()
        if (now - thirdAt > 60_000L) {
            thirdCache = try {
                (Xposed.packages("third") ?: "")
                    .lineSequence().map { it.removePrefix("package:").trim() }
                    .filter { it.isNotBlank() }.toSet()
            } catch (_: Throwable) { thirdCache }
            thirdAt = now
        }
        return thirdCache
    }

    private val sysReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> onScreenOff()   // onScreenOff 内部已 runProfiles("screen_off")
                Intent.ACTION_SCREEN_ON -> { onScreenOn(); runProfiles("screen_on") }
                Intent.ACTION_POWER_CONNECTED -> runProfiles("charging")
                Intent.ACTION_POWER_DISCONNECTED -> runProfiles("power_disconnected")
                Intent.ACTION_USER_PRESENT -> runProfiles("unlock")
                Intent.ACTION_HEADSET_PLUG -> {
                    val st = intent.getIntExtra("state", -1)
                    if (st == 1) runProfiles("headset_plug") else if (st == 0) runProfiles("headset_unplug")
                }
                android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED -> runProfiles(
                    "bluetooth_connected",
                    mapOf("btConnectionStateChanged" to true, "btConnectionStateConnected" to true, "btConnectionStateDisconnected" to false)
                )
                android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED -> runProfiles(
                    "bluetooth_disconnected",
                    mapOf("btConnectionStateChanged" to true, "btConnectionStateConnected" to false, "btConnectionStateDisconnected" to true)
                )
            }
        }
    }

    // 运行时接收 PACKAGE_ADDED/RESTARTED（manifest 接收器在 O+ 收不到该隐式广播）：新装 App 自动套模板；进程被杀触发规则
    private val pkgAddedReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_PACKAGE_ADDED -> {
                    intent.data?.schemeSpecificPart?.let { applyAutoConfig(ctx, it) }
                }
                Intent.ACTION_PACKAGE_RESTARTED -> {
                    val pkg = intent.data?.schemeSpecificPart
                    if (!pkg.isNullOrBlank()) {
                        runProfiles("pkg_killed", mapOf("pkgKilled" to true, "pkgName" to pkg))
                    }
                }
            }
        }
    }

    // 划卡即时通道：system_server hook 在 RecentTasks 回调里推送包名（task_removed 文件仍作兜底）
    private val taskRemovedReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            val pkg = intent.getStringExtra("thanox.a.task.removed.pkg")
            if (!pkg.isNullOrBlank()) onSwipeEvent(pkg)
        }
    }
    // 最近已即时处理过的包（避免 5s 兜底轮询重复强停/重复记日志）
    private val handledAt = java.util.concurrent.ConcurrentHashMap<String, Long>()
    // 即时通道处理后的防重窗口：期内兜底轮询不再对同一包重复强停/重复记日志
    private val SWIPE_DEDUP_MS = 15_000L

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        createChannel()
        startForegroundCompat("守护中")
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        ContextCompat.registerReceiver(this, sysReceiver, f, ContextCompat.RECEIVER_NOT_EXPORTED)
        val pf = IntentFilter(Intent.ACTION_PACKAGE_ADDED).apply {
            addDataScheme("package")
            addAction(Intent.ACTION_PACKAGE_RESTARTED)
        }
        ContextCompat.registerReceiver(this, pkgAddedReceiver, pf, ContextCompat.RECEIVER_NOT_EXPORTED)
        try {
            ContextCompat.registerReceiver(
                this, taskRemovedReceiver,
                IntentFilter("thanox.a.task.removed"),
                ContextCompat.RECEIVER_EXPORTED
            )
        } catch (_: Throwable) {
        }
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        startPolling()
        Stats.log("守护服务已启动")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CLEANUP_NOW) {
            scope?.launch { doCleanup("手动") }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        try { unregisterReceiver(sysReceiver) } catch (_: Throwable) {}
        try { unregisterReceiver(pkgAddedReceiver) } catch (_: Throwable) {}
        try { unregisterReceiver(taskRemovedReceiver) } catch (_: Throwable) {}
        cancelPending()
        cancelPendingKill()
        cancelPendingFreeze()
        scope?.cancel()
        scope = null
        Stats.log("守护服务已停止")
        super.onDestroy()
    }

    // ---- 锁屏延时清理 ----
    private fun onScreenOff() {
        runProfiles("screen_off")
        // 应用锁·锁屏后重新验证：清除所有免锁宽限时间戳
        if (Prefs.getBool(Prefs.KEY_APPLOCK_RELOCK_SCREEN, true)) Prefs.clearApplockUnlocks()
        // 锁屏后整理（官方 SmartFreezeSettings「锁屏后整理/延时」）：灭屏 N 分钟后冻结冻名单
        if (Prefs.getBool(Prefs.KEY_FREEZE_SCREEN_OFF, false)) {
            val list = Prefs.freeze()
            if (list.isNotEmpty()) {
                val minutes = Prefs.getInt(Prefs.KEY_FREEZE_SCREEN_OFF_DELAY, 3).coerceIn(0, 60)
                cancelPendingFreeze()
                val r = Runnable {
                    scope?.launch { Freeze.freezeList() }
                }
                pendingFreeze = r
                main.postDelayed(r, minutes * 60_000L)
                Stats.log("息屏：${minutes} 分钟后整理冻结 ${list.size} 个")
            }
        }
        // 锁屏后停止指定名单（秒级 force-stop；应用再次打开会正常重启，等同 Hail su_stop 的临时效果）
        if (Prefs.getBool(Prefs.KEY_LOCK_KILL_ENABLED, false)) {
            val list = Prefs.lockKill()
            if (list.isNotEmpty()) {
                val sec = Prefs.getInt(Prefs.KEY_LOCK_KILL_DELAY_SEC, 4).coerceIn(1, 300)
                cancelPendingKill()
                val r = Runnable {
                    scope?.launch {
                        val allow = Prefs.allow(); val prot = Prefs.protect()
                        var n = 0
                        for (p in list) {
                            if (p == packageName || allow.contains(p) || prot.contains(p)) continue
                            AppOps.forceStop(listOf(p)); n++
                        }
                        Stats.log("锁屏停止名单：$n 个（${sec} 秒后）")
                    }
                }
                pendingKill = r
                main.postDelayed(r, sec * 1000L)
                Stats.log("息屏：${sec} 秒后停止名单 ${list.size} 个")
            }
        }
        if (!Prefs.getBool(Prefs.KEY_LOCK_ENABLED, false)) return
        val minutes = Prefs.getInt(Prefs.KEY_LOCK_DELAY, 5).coerceIn(1, 120)
        cancelPending()
        val r = Runnable {
            scope?.launch { doCleanup("锁屏 $minutes 分") }
        }
        pending = r
        main.postDelayed(r, minutes * 60_000L)
        Stats.log("息屏：${minutes} 分钟后清理后台（白名单保留）")
    }

    private fun onScreenOn() {
        if (pending != null) Stats.log("亮屏：取消锁屏清理计时")
        cancelPending()
        cancelPendingKill()
        cancelPendingFreeze()
    }

    private fun cancelPending() {
        pending?.let { main.removeCallbacks(it) }
        pending = null
    }

    private fun cancelPendingKill() {
        pendingKill?.let { main.removeCallbacks(it) }
        pendingKill = null
    }

    private fun cancelPendingFreeze() {
        pendingFreeze?.let { main.removeCallbacks(it) }
        pendingFreeze = null
    }

    // ---- 划卡即停 / 前台场景轮询 ----
    /**
     * 即时划卡处理：hook 推送事件后延迟 ~800ms（等 recents 落定 + 防抖）再做一次复核并强停。
     * 所有老防护保留：范围/白名单/后台保护/前台/有声通知VPN跳过/复核读不到或仍在都不杀。
     */
    private fun onSwipeEvent(pkg: String) {
        scope?.launch {
            val swipeOn = Prefs.getBool(Prefs.KEY_SWIPE_ENABLED, false)
            val freezeOnRemove = Prefs.getBool(Prefs.KEY_FREEZE_TASK_REMOVED, false)
            if (!swipeOn && !freezeOnRemove) return@launch
            delay(800)
            val now = System.currentTimeMillis()
            if (now - (handledAt[pkg] ?: 0L) < 4000L) return@launch
            if (pkg == packageName) return@launch
            val global = Prefs.getStr(Prefs.KEY_SWIPE_SCOPE, "watch") == "global"
            val allow = Prefs.allow()
            val protect = Prefs.protect()
            if (allow.contains(pkg) || protect.contains(pkg)) return@launch
            if (AppOps.protectedSystemPkgs().contains(pkg)) return@launch
            val inScope = if (global) thirdPartyCached().contains(pkg) else Prefs.taskClean().contains(pkg)
            if (!inScope) return@launch
            if (pkg == Recents.foregroundPkg()) return@launch
            if (TaskClean.skipped().contains(pkg)) return@launch
            // 强停前复核：读不到最近任务(null) 或 仍在列表 → 不杀（陈旧事件/又被重开）
            val rec = Recents.packagesOrNull() ?: return@launch
            if (rec.contains(pkg)) return@launch
            handledAt[pkg] = now
            if (swipeOn) {
                AppOps.forceStop(listOf(pkg))
                Stats.log(if (global) "划卡清理(即时·全局)：$pkg" else "划卡清理(即时)：$pkg")
            }
            if (freezeOnRemove && Prefs.freeze().contains(pkg)) {
                if (Freeze.method() == Freeze.METHOD_SUSPEND) AppOps.suspendApp(pkg) else AppOps.disableApp(pkg)
                Stats.log("划卡冻结(即时)：$pkg（${Freeze.methodLabel()}）")
            }
        }
    }

    private fun startPolling() {
        scope?.launch {
            // 划卡即停检测：knownRecents=上一轮已知在最近任务的包；missing=连续缺席计数（防误杀）
            var knownRecents = emptySet<String>()
            val missing = HashMap<String, Int>()
            var prevRecentsLock = emptySet<String>()
            var lastFg = ""
            var lastFgWritten = ""
            var lastExemptSig = ""
            while (isActive) {
                try {
                    val swipeOn = Prefs.getBool(Prefs.KEY_SWIPE_ENABLED, false)
                    val freezeOnRemove = Prefs.getBool(Prefs.KEY_FREEZE_TASK_REMOVED, false)
                    var removedTaskEvents: Set<String> = emptySet()
                    // 「划卡即停」与官方「划卡冻结」都需要跟踪最近任务
                    if (swipeOn || freezeOnRemove) {
                        val global = Prefs.getStr(Prefs.KEY_SWIPE_SCOPE, "watch") == "global"
                        // 统一连续缺席 2 轮才动手（避免 dumpsys 偶发抖动/截断被当成“刚被划掉”而秒杀）
                        val threshold = 2
                        val watch = if (global || !swipeOn) emptySet() else Prefs.taskClean()
                        // 名单模式同样尊重「后台运行白名单 / 后台保护」：白名单应用绝不被划卡误杀（本 bug 根因之一）
                        val allow = Prefs.allow()
                        val protect = Prefs.protect()
                        val third = if (global) thirdPartyCached() else emptySet()
                        val curN = Recents.packagesOrNull()
                        val removedEvents = XposedFiles.lines("task_removed")
                        if (removedEvents.isNotEmpty()) removedTaskEvents = removedEvents
                        // 读取失败（binder 失败 / dump 超时 / 输出被截断，或“原本有最近任务却读到空”）：
                        // 视为不可信，本轮不做缺席统计与强停；保留 task_removed 事件等下一轮读取正常再消费。
                        val trackingOk = curN != null && !(curN.isEmpty() && knownRecents.isNotEmpty())
                        if (trackingOk) {
                            val cur = curN!!
                            if (removedEvents.isNotEmpty()) XposedFiles.clear("task_removed")

                            // 更新连续缺席计数：仍在的保留计数，重新出现的清零
                            missing.keys.retainAll(knownRecents - cur)
                            for (p in knownRecents - cur) missing[p] = (missing[p] ?: 0) + 1
                            // RecentTasks 回调的精确移除事件：仅在“确实已不在最近任务里”时才算达到阈值
                            // （避免“刚被移除→用户/系统立刻重开”的陈旧事件把新进程秒杀；本条也是 com.yujian 被杀的直接原因之一）
                            for (p in removedEvents) if (p !in cur) missing[p] = maxOf(missing[p] ?: 0, threshold)

                            // 当前前台包名：前台应用绝不强停
                            val fgNow = Recents.foregroundPkg()

                            // 达到阈值即视为「从最近任务划掉」，按范围规则强停（仅划卡即停开启时）
                            if (swipeOn) {
                                // 任务清理设置（对齐官方）：跳过有通知 / 在播放音频 / VPN 应用
                                val skipped = runCatching { TaskClean.skipped() }.getOrDefault(emptySet())
                                val victims = ArrayList<String>()
                                val nowPoll = System.currentTimeMillis()
                                for (p in missing.keys.toList()) {
                                    // 已被即时通道处理过（防重窗口内）：停止跟踪，避免 5s 兜底对同一次划卡重复强停/重复记日志
                                    if (nowPoll - (handledAt[p] ?: 0L) <= SWIPE_DEDUP_MS) { missing.remove(p); continue }
                                    val cnt = missing[p] ?: 0
                                    if (cnt < threshold || p == packageName || p == fgNow) continue
                                    val eligible = if (global) {
                                        third.contains(p) && !allow.contains(p) && !protect.contains(p)
                                    } else {
                                        watch.contains(p) && !allow.contains(p) && !protect.contains(p)
                                    }
                                    if (eligible && !skipped.contains(p)) victims.add(p)
                                }
                                if (victims.isNotEmpty()) {
                                    // 强停前用一次全新读取复核：仍在最近任务里的（上一轮可能被截断漏读）一律不杀
                                    val confirm = Recents.packagesOrNull()
                                    for (p in victims) {
                                        if (p == fgNow) continue
                                        if (confirm != null && confirm.contains(p)) { missing[p] = 0; continue }
                                        AppOps.forceStop(listOf(p))
                                        Stats.log(if (global) "划卡清理(全局)：$p" else "划卡清理：$p")
                                        missing.remove(p)
                                    }
                                }
                            }
                            // 划卡冻结（官方 smart_freeze_on_task_removed）：冻名单内应用被划掉 → 立即冻结
                            if (freezeOnRemove) {
                                val fz = Prefs.freeze()
                                val nowPollFz = System.currentTimeMillis()
                                for (p in missing.keys.toList()) {
                                    if (nowPollFz - (handledAt[p] ?: 0L) <= SWIPE_DEDUP_MS) { missing.remove(p); continue }
                                    val cnt = missing[p] ?: 0
                                    if (cnt < threshold || p == packageName || p == fgNow || !fz.contains(p)) continue
                                    if (Freeze.method() == Freeze.METHOD_SUSPEND) AppOps.suspendApp(p) else AppOps.disableApp(p)
                                    Stats.log("划卡冻结：$p（${Freeze.methodLabel()}）")
                                    missing.remove(p)
                                }
                            }
                            knownRecents = cur + missing.keys
                        }
                        // trackingOk == false：本轮保持 knownRecents / 缺席计数不变，等下一轮读取正常再处理
                    } else {
                        knownRecents = emptySet()
                        missing.clear()
                    }

                    // 应用锁·任务移除重新验证：被锁应用从最近任务消失 → 清除其免锁宽限
                    if (Prefs.getBool(Prefs.KEY_APPLOCK_RELOCK_TASK, true)) {
                        // 读取失败时不要按“空集合”处理，否则会把所有被锁应用误判为“已移除”而重新上锁
                        val recN = Recents.packagesOrNull()
                        if (recN != null) {
                            val gone = (prevRecentsLock - recN) + removedTaskEvents
                            for (p in gone) if (Prefs.applockLocal().contains(p)) Prefs.clearApplockUnlock(p)
                            prevRecentsLock = recN
                        }
                    } else {
                        prevRecentsLock = emptySet()
                    }

                    val fg = Recents.foregroundPkg()
                    // 供 Xposed hook 做「前台/白名单豁免」（对齐官方：只拦真正后台启动）
                    if (fg.isNotBlank() && fg != lastFgWritten) {
                        lastFgWritten = fg
                        val rf = try { Xposed.request(Prefs.appCtx, "filewrite", "/data/system/thanox_x/foreground_pkg|$fg") } catch (_: Throwable) { null }
                    }
                    val ex = Prefs.allow() + Prefs.protect()
                    val exSig = ex.sorted().joinToString(",")
                    if (exSig != lastExemptSig) {
                        lastExemptSig = exSig
                        val content = ex.joinToString("\n").trim()
                        val rex = try { Xposed.request(Prefs.appCtx, "filewrite", "/data/system/thanox_x/exempt_pkgs|$content") } catch (_: Throwable) { null }
                    }
                    if (fg.isNotBlank() && fg != lastFg) {
                        // 应用锁·应用切换重新验证：已解锁应用回到后台 → 清除其免锁宽限
                        if (Prefs.getBool(Prefs.KEY_APPLOCK_RELOCK_SWITCH, true) && lastFg.isNotBlank() && Prefs.applockLocal().contains(lastFg)) {
                            Prefs.clearApplockUnlock(lastFg)
                        }
                        lastFg = fg
                        if (Prefs.logger().contains(fg)) Stats.log("记录器：$fg 前台")
                        runProfilesForeground(fg, lastFg)
                        maybeLock(fg)
                    }
                } catch (_: Throwable) {
                }
                delay(5000)
            }
        }
    }

    // ---- 应用锁：前台被锁应用 → 弹锁屏 ----
    private fun maybeLock(fg: String) {
        try {
            if (fg == packageName) return
            val locked = Prefs.applockLocal()
            if (!locked.contains(fg)) return
            val until = Prefs.getStr("applock_unlock_" + fg, "").toLongOrNull() ?: 0L
            if (System.currentTimeMillis() < until) return
            val i = Intent(this, LockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            i.putExtra("pkg", fg)
            i.putExtra("label", appLabelOf(fg))
            startActivity(i)
            Stats.log("应用锁 弹锁屏 $fg")
        } catch (t: Throwable) {
            Stats.log("应用锁 弹锁屏失败: ${t.message}")
        }
    }

    private fun appLabelOf(pkg: String): String = try {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Throwable) { pkg }

    // ---- 清理 ----
    private fun doCleanup(reason: String) {
        val n = Rules.cleanBackground()
        Stats.log("[$reason] 已清理 $n 个后台应用（白名单保留）")
        if (reason == "手动") {
            main.post {
                val msg = if (n > 0) "已经清理部分后台任务（$n 个）" else "已经清理部分后台任务"
                try { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() } catch (_: Throwable) {}
            }
        }
        updateNotif("最近清理 $n 个（$reason）")
    }

    // ---- 场景 ----
    /** 条件表达式求值（DSL 子集，委托 SceneFacts）：空=无条件。 */
    private fun conditionMet(c: String): Boolean = SceneFacts.eval(this, c)

    private fun runProfiles(trigger: String, eventVars: Map<String, Any?> = emptyMap()) {
        if (!Prefs.getBool(Prefs.KEY_SCENES_MASTER, true)) return
        runProfileRules(trigger, eventVars)
        val list = Profiles.load().filter { it.trigger == trigger && it.enabled && conditionMet(it.condition) }
        if (list.isEmpty()) return
        scope?.launch { for (p in list) execProfile(p) }
    }

    private fun runProfilesForeground(fg: String, previousFg: String) {
        if (!Prefs.getBool(Prefs.KEY_SCENES_MASTER, true)) return
        runProfiles("front_pkg", mapOf("frontPkgChanged" to true, "from" to previousFg, "to" to fg))
        val list = Profiles.load().filter { it.trigger == "foreground" && it.foregroundPkg == fg && it.enabled && conditionMet(it.condition) }
        if (list.isEmpty()) return
        scope?.launch { for (p in list) execProfile(p) }
    }

    private fun runProfileRules(trigger: String, eventVars: Map<String, Any?> = emptyMap()) {
        scope?.launch {
            val lines = try {
                ProfileRules.run(this@CleanupService, trigger, eventVars)
            } catch (t: Throwable) {
                listOf("规则执行失败: ${t.message ?: "?"}")
            }
            if (lines.isNotEmpty()) Stats.log("规则[$trigger] ${lines.joinToString(" | ")}")
        }
    }

    private fun execProfile(p: Profile) {
        val acts = if (p.actions.isNotEmpty()) p.actions else listOf(p.action)
        for (a in acts) {
            when (a) {
                "restrict" -> { AppOps.restrict(p.pkgs); Stats.log("场景[${p.name}] 压制 ${p.pkgs.size} 个") }
                "allow", "allow_bg" -> {
                    val s = Prefs.allow(); s.addAll(p.pkgs); Prefs.setAllow(s)
                    for (x in p.pkgs) {
                        AppOps.setOp(x, "RUN_IN_BACKGROUND", "allow")
                        AppOps.setOp(x, "RUN_ANY_IN_BACKGROUND", "allow")
                        AppOps.setOp(x, "WAKE_LOCK", "allow")
                        AppOps.setStandby(x, "active")
                    }
                    Stats.log("场景[${p.name}] 允许后台 ${p.pkgs.size} 个")
                }
                "task_clean" -> { val t = Prefs.taskClean(); t.addAll(p.pkgs); Prefs.setTaskClean(t); Stats.log("场景[${p.name}] 任务清理 ${p.pkgs.size} 个") }
                "freeze" -> { for (x in p.pkgs) Freeze.freeze(x); Stats.log("场景[${p.name}] 冻结 ${p.pkgs.size} 个") }
                "hide" -> {
                    if (p.pkgs.isNotEmpty()) { appendList("/data/system/thanox_x/hide_apps", p.pkgs) }
                    Stats.log("场景[${p.name}] 隐藏 ${p.pkgs.size} 个")
                }
                "cleanall" -> { val n = Rules.cleanBackground(); Stats.log("场景[${p.name}] 清理后台 $n 个（白名单保留）") }
                "bg_restrict" -> {
                    if (p.pkgs.isNotEmpty()) { appendList("/data/system/thanox_x/bg_restrict", p.pkgs) }
                    Stats.log("场景[${p.name}] 后台限制 ${p.pkgs.size} 个")
                }
                "autostart" -> {
                    if (p.pkgs.isNotEmpty()) { appendList("/data/system/thanox_x/autostart_block", p.pkgs) }
                    Stats.log("场景[${p.name}] 禁止自启 ${p.pkgs.size} 个")
                }
                "applock" -> { val s = Prefs.applockLocal(); s.addAll(p.pkgs); Prefs.setApplockLocal(s); Stats.log("场景[${p.name}] 应用锁 ${p.pkgs.size} 个") }
                "wakelock" -> {
                    if (p.pkgs.isNotEmpty()) { appendList("/data/system/thanox_x/wakelock_block", p.pkgs) }
                    Stats.log("场景[${p.name}] 唤醒锁拦截 ${p.pkgs.size} 个")
                }
                "perm_notify" -> {
                    if (p.pkgs.isNotEmpty()) { appendList("/data/system/thanox_x/perm_notify", p.pkgs) }
                    Stats.log("场景[${p.name}] 权限提醒 ${p.pkgs.size} 个")
                }
                "notif_wake" -> {
                    if (p.pkgs.isNotEmpty()) { appendList("/data/system/thanox_x/notif_wake_apps", p.pkgs) }
                    Stats.log("场景[${p.name}] 通知亮屏 ${p.pkgs.size} 个")
                }
                "protect" -> { val s = Prefs.protect(); s.addAll(p.pkgs); Prefs.setProtect(s); Stats.log("场景[${p.name}] 后台保护 ${p.pkgs.size} 个") }
                else -> {
                    for (x in p.pkgs) AppOps.forceStop(listOf(x))
                    Stats.log("场景[${p.name}] 清理 ${p.pkgs.size} 个")
                }
            }
        }
    }

    // ---- 通知 ----
    /** 名单追加：binder fileappend 优先，失败回退 root shell。 */
    private fun appendList(path: String, pkgs: Collection<String>) {
        for (x in pkgs) {
            val r = try { Xposed.request(Prefs.appCtx, "fileappend", "$path|$x") } catch (_: Throwable) { null }
        }
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(CHANNEL, "Thanox 守护", NotificationManager.IMPORTANCE_LOW)
        ch.setShowBadge(false)
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(text: String): Notification {
        // 单 APK 合并（Phase 4.4）：守护通知点击打开本应用（官方 UI 主入口）。
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        val pi = launch?.let {
            PendingIntent.getActivity(
                this, 0, it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("Thanox")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
    }

    private fun startForegroundCompat(text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, buildNotification(text), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, buildNotification(text))
        }
    }

    private fun updateNotif(text: String) {
        try {
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text))
        } catch (_: Throwable) {
        }
    }
}

/** UI 侧控制服务启停。 */
object ServiceControl {
    fun start(ctx: Context) {
        Prefs.init(ctx)
        Prefs.putBool(Prefs.KEY_SERVICE_ENABLED, true)
        ContextCompat.startForegroundService(ctx, Intent(ctx, CleanupService::class.java))
    }

    fun stop(ctx: Context) {
        Prefs.init(ctx)
        Prefs.putBool(Prefs.KEY_SERVICE_ENABLED, false)
        ctx.stopService(Intent(ctx, CleanupService::class.java))
    }
}
