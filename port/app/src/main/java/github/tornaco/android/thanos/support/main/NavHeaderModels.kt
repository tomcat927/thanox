/*
 * P0 移植桩（本移植新增，非上游代码）。
 * 原类型位于私有子模块 :modules:module_sub（Thanox-Internal），公开仓不含。
 *
 * 顶部状态栏数据模型 + NavHeaderContent 实现。
 * P2 起用真实 StatusHeaderInfo 渲染（运行应用数 / 内存 / 交换 / CPU）；
 * onClick 仅在点击卡片时触发。注意：P0 占位版曾在组合期直接调用 content()，
 * 导致首页每次重组都会拉起「进程管理」页（实测一次启动连开 4 个进程页）——
 * 这里改为点击回调，绝不在组合期调用。
 */
package github.tornaco.android.thanos.support.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.tornaco.android.thanos.core.pm.AppInfo
import github.tornaco.android.thanos.module.compose.common.widget.CircularProgressBar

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
    onClick: () -> Unit = {},
) {
    Card(modifier = modifier.fillMaxWidth().clickable { onClick() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${headerInfo.runningAppsCount}",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "个应用运行中",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    text = "CPU ${headerInfo.cpu.totalPercent}%",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                UsageRing(
                    label = "内存",
                    percent = headerInfo.memory.memUsagePercent,
                    detail = "${headerInfo.memory.memUsageSizeString} / ${headerInfo.memory.memTotalSizeString}",
                )
                if (headerInfo.swap.isEnabled) {
                    UsageRing(
                        label = "交换",
                        percent = headerInfo.swap.memUsagePercent,
                        detail = "${headerInfo.swap.memUsageSizeString} / ${headerInfo.swap.memTotalSizeString}",
                    )
                } else {
                    UsageRing(
                        label = "可用",
                        percent = 100 - headerInfo.memory.memUsagePercent,
                        detail = "${headerInfo.memory.memAvailableSizeString} 可用",
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageRing(label: String, percent: Int, detail: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(76.dp)) {
            CircularProgressBar(
                modifier = Modifier.size(76.dp),
                progress = percent.coerceIn(0, 100).toFloat(),
                progressBarColor = MaterialTheme.colorScheme.primary,
                progressBarWidth = 6.dp,
                backgroundProgressBarColor = MaterialTheme.colorScheme.surfaceVariant,
                backgroundProgressBarWidth = 6.dp,
                roundBorder = true,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "${percent.coerceIn(0, 100)}%",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Text(
            text = detail,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
