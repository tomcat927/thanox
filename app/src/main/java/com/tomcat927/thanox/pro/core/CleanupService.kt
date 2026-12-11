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
import androidx.core.content.ContextCompat
import com.tomcat927.thanox.pro.MainActivity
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
 *  - 划卡即停：轮询最近任务，「任务清理名单」里的 App 从最近列表消失即强停
 *  - 场景触发：灭屏 / 充电 / 指定前台 App 时执行 Profile
 */
class CleanupService : Service() {

    companion object {
        const val CHANNEL = "thanox_guard"
        const val NOTIF_ID = 1001
        const val ACTION_CLEANUP_NOW = "com.tomcat927.thanox.pro.CLEANUP_NOW"
    }

    private val main = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null
    private var scope: CoroutineScope? = null

    private val sysReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> onScreenOff()
                Intent.ACTION_SCREEN_ON -> onScreenOn()
                Intent.ACTION_POWER_CONNECTED -> runProfiles("charging")
                android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED -> runProfiles("bluetooth_connected")
                android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED -> runProfiles("bluetooth_disconnected")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        createChannel()
        startForegroundCompat("守护中")
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        ContextCompat.registerReceiver(this, sysReceiver, f, ContextCompat.RECEIVER_NOT_EXPORTED)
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
        cancelPending()
        scope?.cancel()
        scope = null
        Stats.log("守护服务已停止")
        super.onDestroy()
    }

    // ---- 锁屏延时清理 ----
    private fun onScreenOff() {
        runProfiles("screen_off")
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
    }

    private fun cancelPending() {
        pending?.let { main.removeCallbacks(it) }
        pending = null
    }

    // ---- 划卡即停 / 前台场景轮询 ----
    private fun startPolling() {
        scope?.launch {
            var lastRecents = emptySet<String>()
            var lastFg = ""
            while (isActive) {
                try {
                    if (Prefs.getBool(Prefs.KEY_SWIPE_ENABLED, false)) {
                        val watch = Prefs.taskClean()
                        val recents = Recents.packages()
                        for (gone in lastRecents - recents) {
                            if (gone == packageName) continue
                            if (watch.contains(gone)) {
                                Shell.exec("am force-stop $gone")
                                Stats.log("划卡清理：$gone")
                            }
                        }
                        lastRecents = recents
                    } else {
                        lastRecents = emptySet()
                    }

                    val fg = Recents.foregroundPkg()
                    if (fg.isNotBlank() && fg != lastFg) {
                        lastFg = fg
                        runProfilesForeground(fg)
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
    private fun doCleanup(reason: String) {        val n = Rules.cleanBackground()
        Stats.log("[$reason] 已清理 $n 个后台应用（白名单保留）")
        updateNotif("最近清理 $n 个（$reason）")
    }

    // ---- 场景 ----
    private fun runProfiles(trigger: String) {
        if (!Prefs.getBool(Prefs.KEY_SCENES_MASTER, true)) return
        val list = Profiles.load().filter { it.trigger == trigger && it.enabled }
        if (list.isEmpty()) return
        scope?.launch { for (p in list) execProfile(p) }
    }

    private fun runProfilesForeground(fg: String) {
        if (!Prefs.getBool(Prefs.KEY_SCENES_MASTER, true)) return
        val list = Profiles.load().filter { it.trigger == "foreground" && it.foregroundPkg == fg && it.enabled }
        if (list.isEmpty()) return
        scope?.launch { for (p in list) execProfile(p) }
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
                "freeze" -> { for (x in p.pkgs) AppOps.suspendApp(x); Stats.log("场景[${p.name}] 冻结 ${p.pkgs.size} 个") }
                "hide" -> {
                    if (p.pkgs.isNotEmpty()) {
                        val sb = StringBuilder("mkdir -p /data/system/thanox; touch /data/system/thanox/hide_apps; ")
                        for (x in p.pkgs) sb.append("grep -qxF '").append(x).append("' /data/system/thanox/hide_apps || echo ").append(x).append(" >> /data/system/thanox/hide_apps; ")
                        sb.append("chmod 644 /data/system/thanox/hide_apps")
                        Shell.runSu(sb.toString())
                    }
                    Stats.log("场景[${p.name}] 隐藏 ${p.pkgs.size} 个")
                }
                "cleanall" -> { val n = Rules.cleanBackground(); Stats.log("场景[${p.name}] 清理后台 $n 个（白名单保留）") }
                else -> {
                    for (x in p.pkgs) Shell.exec("am force-stop $x")
                    Stats.log("场景[${p.name}] 清理 ${p.pkgs.size} 个")
                }
            }
        }
    }

    // ---- 通知 ----
    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(CHANNEL, "Thanox 守护", NotificationManager.IMPORTANCE_LOW)
        ch.setShowBadge(false)
        nm.createNotificationChannel(ch)
    }

    private fun buildNotification(text: String): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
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
