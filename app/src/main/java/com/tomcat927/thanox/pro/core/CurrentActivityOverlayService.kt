package com.tomcat927.thanox.pro.core

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

/**
 * 开发者工具「显示当前活动」(降级实现)：悬浮窗持续显示系统顶层 Activity（pkg/activity）。
 * 顶层活动通过 root/Shizuku 执行 `dumpsys activity activities` 解析 topResumedActivity 得到。
 * 需要 SYSTEM_ALERT_WINDOW（可 root appops 授予）。官方为 system_server 级悬浮，本版为应用悬浮窗降级。
 */
class CurrentActivityOverlayService : Service() {
    private var wm: WindowManager? = null
    private var view: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    @Volatile private var running = false
    @Volatile private var last = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            running = false
            stopSelf()
            return START_NOT_STICKY
        }
        startOverlay()
        return START_STICKY
    }

    private fun startOverlay() {
        if (running) return
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        running = true
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val tv = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 11f
            setBackgroundColor(Color.parseColor("#CC000000"))
            setPadding(28, 14, 28, 14)
            text = "当前活动: 读取中…"
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 140
        }
        try {
            wm!!.addView(tv, lp)
            view = tv
        } catch (_: Throwable) {
            running = false
            stopSelf()
            return
        }
        handler.postDelayed(poll, 700)
    }

    private val poll = object : Runnable {
        override fun run() {
            if (!running) return
            Thread {
                val out = try {
                    (Xposed.dumpsys("activity", "activities") ?: Shell.execPriv("dumpsys activity activities | grep -m1 topResumedActivity"))
                } catch (_: Throwable) { "" }
                val m = Regex("topResumedActivity=ActivityRecord\\{[^ ]+ [^ ]+ ([^ ]+) ").find(out)
                val comp = m?.groupValues?.get(1)?.trim()
                    ?: out.trim().takeIf { it.isNotEmpty() } ?: "未知"
                if (comp != last) {
                    last = comp
                    handler.post { view?.text = "当前活动: $comp" }
                }
            }.start()
            if (running) handler.postDelayed(this, 1000)
        }
    }

    private fun removeOverlay() {
        handler.removeCallbacksAndMessages(null)
        try { view?.let { wm?.removeView(it) } } catch (_: Throwable) {}
        view = null
    }

    override fun onDestroy() {
        running = false
        removeOverlay()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.tomcat927.thanox.pro.STOP_CURRENT_ACTIVITY_OVERLAY"
        const val PREF_KEY = "show_current_activity"

        fun start(ctx: Context) {
            try {
                ctx.startService(Intent(ctx, CurrentActivityOverlayService::class.java))
            } catch (_: Throwable) {}
        }

        fun stop(ctx: Context) {
            try {
                ctx.startService(
                    Intent(ctx, CurrentActivityOverlayService::class.java).setAction(ACTION_STOP)
                )
            } catch (_: Throwable) {
                try { ctx.stopService(Intent(ctx, CurrentActivityOverlayService::class.java)) } catch (_: Throwable) {}
            }
        }
    }
}
