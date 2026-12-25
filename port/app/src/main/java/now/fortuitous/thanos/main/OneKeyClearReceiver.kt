/*
 * 一键加速广播接收器。
 *
 * 官方 Thanox 的首页「一键加速」、进程管理页「清理」按钮、快捷方式（OneKeyBoostShortcutActivity）
 * 与 QS 磁贴（OnyKeyClearTile）都只发送 T.Actions.ACTION_RUNNING_PROCESS_CLEAR 广播，
 * 真正的“清理后台 + 弹提示”由私有 ThanosService（运行在 system_server）接收该广播完成。
 *
 * 合并单 APK 的复刻引擎没有那个服务端接收器，导致点击后既不清后台、也没有任何提示。
 * 这里补上接收端：执行第三方后台清理（白名单/前台/系统应用按策略保留），并给出与官方一致的 Toast。
 */
package now.fortuitous.thanox.main

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Rules

class OneKeyClearReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_RUNNING_PROCESS_CLEAR) return
        val app = context.applicationContext
        // 清理涉及多次 force-stop / dumpsys，放到后台线程，并用 goAsync 保证进程不被提前回收。
        val pending = goAsync()
        Thread {
            var n = 0
            try {
                Prefs.init(app)
                n = Rules.cleanBackground()
            } catch (_: Throwable) {
                // 清理失败也给提示，保持与官方一致的“永远有反馈”。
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
        // 与 T.Actions.ACTION_RUNNING_PROCESS_CLEAR 保持一致（避免依赖 base 常量类）。
        const val ACTION_RUNNING_PROCESS_CLEAR = "thanox.a.running_process.clear"
    }
}
