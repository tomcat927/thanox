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
            Intent.ACTION_PACKAGE_ADDED -> {
                // 策略「启用自动配置」：对新安装的三方 App 套用模板
                val pkg = intent.data?.schemeSpecificPart
                if (!pkg.isNullOrBlank() && pkg != ctx.packageName && !pkg.contains(":")) {
                    if (Prefs.getBool(Prefs.KEY_AUTO_CONFIG, false)) {
                        val flags = Prefs.templateFlags()
                        if (flags.isNotEmpty()) Thread {
                            val isSys = try {
                                val ai = ctx.packageManager.getApplicationInfo(pkg, 0)
                                (ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                            } catch (_: Throwable) { false }
                            if (!isSys) {
                                val sum = Rules.applyTemplate(pkg, flags)
                                Stats.log("自动配置模板：$pkg ← $sum")
                                if (Prefs.getBool(Prefs.KEY_TEMPLATE_NOTIFY, true)) Notify.postTemplate(pkg, sum)
                            }
                        }.start()
                    }
                }
            }
        }
    }
}
