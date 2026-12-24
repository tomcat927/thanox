package com.tomcat927.thanox.pro.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

/** 清理提醒通知（后台运行策略「显示通知」）。 */
object Notify {
    private const val CHANNEL = "thanox_cleanup_notice"
    private const val NOTIF_ID = 9901

    fun postClean(n: Int) {
        try {
            val ctx: Context = Prefs.appCtx
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Thanox 清理提醒", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) }
            )
            val ntf = Notification.Builder(ctx, CHANNEL)
                .setContentTitle("Thanox")
                .setContentText("已清理 $n 个后台应用")
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setAutoCancel(true)
                .build()
            nm.notify(NOTIF_ID, ntf)
            Stats.log("显示通知：已清理 $n 个后台")
        } catch (_: Throwable) {
        }
    }

    /** 自动配置模板后显示通知。 */
    fun postTemplate(pkg: String, summary: String) {
        try {
            val ctx: Context = Prefs.appCtx
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Thanox 清理提醒", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) }
            )
            val ntf = Notification.Builder(ctx, CHANNEL)
                .setContentTitle("Thanox 已套用模板")
                .setContentText("$pkg：$summary")
                .setSmallIcon(android.R.drawable.ic_menu_manage)
                .setAutoCancel(true)
                .build()
            nm.notify(9902, ntf)
        } catch (_: Throwable) {
        }
    }
}
