package com.tomcat927.thanox.pro.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/** 开机 / 应用更新后：重放压名单规则，并按需拉起守护服务。 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Prefs.init(ctx)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                if (Prefs.getBool(Prefs.KEY_BOOT_REPLAY, true)) {
                    Thread {
                        val n = Rules.reapplyAll()
                        Stats.log("开机重放：已恢复 $n 个 App 的压制规则")
                    }.start()
                }
                if (Prefs.getBool(Prefs.KEY_SERVICE_ENABLED, false)) {
                    try {
                        ContextCompat.startForegroundService(ctx, Intent(ctx, CleanupService::class.java))
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }
}
