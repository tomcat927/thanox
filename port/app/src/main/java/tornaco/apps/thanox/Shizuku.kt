/*
 * P0 移植桩（本移植新增，非上游代码）。
 * 原类型 tornaco.apps.thanox.* 位于私有 shizuku 模块（Thanox-Internal/:shizuku:*），公开仓不含。
 * 个人版后端走 Xposed/IPC（我们的 XposedServer），Shizuku 通道整体 no-op。
 */
package tornaco.apps.thanox

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.Composable
import github.tornaco.android.thanos.core.pm.AppInfo
import github.tornaco.android.thanos.core.pm.Pkg

class ThanosShizuku {
    companion object {
        fun init(context: Context) {}

        var installShortcut: ((Context, AppInfo) -> Unit)? = null

        fun launchShortcut(pkg: Pkg) {}
    }
}

class ThanosShizukuMainActivity : Activity()

@Composable
fun MainGraph() {
    // Shizuku 模式主界面在个人版不启用（走 Xposed 模式），占位为空。
}
