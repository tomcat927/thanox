/*
 * 一键加速广播接收器（放在引擎 core 包：该包已被 proguard `-keep com.tomcat927.thanox.pro.core.** {*;}`
 * 强制保留原名；放在 app 的 now.fortuitous.thanos.main 包会被 release 的 `-repackageclasses` 改名，
 * 导致 Manifest 里声明的组件运行时 ClassNotFoundException）。
 *
 * 官方 UI 的首页「一键加速」、进程管理页「清理」、快捷方式、QS 磁贴都只发送
 * thanox.a.running_process.clear 广播，真正的清理+提示由私有 ThanosService(system_server) 完成；
 * 合并单 APK 复刻引擎没有该服务端，这里补上接收端：执行后台清理并弹官方同款 Toast。
 */
package com.tomcat927.thanox.pro.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast

class OneKeyClearReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RUNNING_PROCESS_CLEAR) return
        val app = context.applicationContext
        val pending = goAsync()
        Thread {
            var n = 0
            try {
                Prefs.init(app)
                n = Rules.cleanBackground()
            } catch (_: Throwable) {
                // 清理失败也给提示，保持“点击必有反馈”。
            } finally {
                Handler(Looper.getMainLooper()).post {
                    val msg = if (n > 0) "已经清理部分后台任务（$n 个）" else "已经清理部分后台任务"
                    try { Toast.makeText(app, msg, Toast.LENGTH_SHORT).show() } catch (_: Throwable) {}
                }
                pending.finish()
            }
        }.apply { isDaemon = true }.start()
    }

    companion object {
        // 与 T.Actions.ACTION_RUNNING_PROCESS_CLEAR 保持一致。
        const val ACTION_RUNNING_PROCESS_CLEAR = "thanox.a.running_process.clear"
    }
}
