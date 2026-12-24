package com.tomcat927.thanox.pro.core

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * 微信代收（降级实现）：通过系统 NotificationListenerService 监听通知并记录（重点微信 com.tencent.mm）。
 * 需用户在系统设置授予本应用“通知使用权”。不 hook 微信本体，仅收集其通知内容。
 */
class WeChatCollectorService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        try {
            if (sbn == null) return
            Prefs.init(this)
            val pkg = sbn.packageName ?: return
            // 重点收集微信；其余也记录以便验证/通用
            val n = sbn.notification ?: return
            val e = n.extras ?: return
            val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            val text = e.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
            if (title.isBlank() && text.isBlank()) return
            NotifLog.append(pkg, title, text)
        } catch (_: Throwable) { }
    }
}
