/*
 * P0 移植桩（本移植新增，非上游代码）。
 * 原类型位于私有子模块 :modules:module_sub（Thanox-Internal），公开仓不含。
 * 顶部状态栏数据模型 + NavHeaderContent 占位实现，保证官方 UI 可编译；真实渲染后续补齐。
 */
package github.tornaco.android.thanos.support.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import github.tornaco.android.thanos.core.pm.AppInfo

enum class MemType { MEMORY, SWAP }

data class CpuUsage(val totalPercent: Int = 0)

data class MemUsage(
    val memType: MemType,
    val memTotalSizeString: String = "",
    val memUsagePercent: Int = 0,
    val memUsageSizeString: String = "",
    val memAvailableSizeString: String = "",
    val isEnabled: Boolean = false,
)

data class StatusHeaderInfo(
    val runningAppsCount: Int = 0,
    val runningApps: List<AppInfo> = emptyList(),
    val memory: MemUsage = MemUsage(MemType.MEMORY),
    val swap: MemUsage = MemUsage(MemType.SWAP),
    val cpu: CpuUsage = CpuUsage(),
)

val defaultStatusHeaderInfo: StatusHeaderInfo = StatusHeaderInfo()

@Composable
fun NavHeaderContent(
    modifier: Modifier = Modifier,
    headerInfo: StatusHeaderInfo,
    content: @Composable () -> Unit = {},
) {
    // P0 占位：暂不渲染统计信息，仅提供点击区域承载。
    Box(modifier = modifier.fillMaxWidth()) {
        content()
    }
}
