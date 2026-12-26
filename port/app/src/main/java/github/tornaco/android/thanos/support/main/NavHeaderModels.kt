/*
 * P0 移植桩（本移植新增，非上游代码）。
 * 原类型位于私有子模块 :modules:module_sub（Thanox-Internal），公开仓不含。
 *
 * 顶部状态栏数据模型 + NavHeaderContent 实现。
 * 这里按老版复刻首页的 CPU 单环 + Mem/Swap 双环布局实现，
 * 点击回调只由卡片触发，避免组合期误开进程页。
 */
package github.tornaco.android.thanos.support.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import github.tornaco.android.thanos.core.pm.AppInfo
import github.tornaco.android.thanos.module.compose.common.theme.LocalThanoxColorSchema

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
    Card(
        modifier = modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = LocalThanoxColorSchema.current.cardBgColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Ring(percent = headerInfo.cpu.totalPercent)
            Spacer(Modifier.weight(1f))
            MemSwapRing(
                memPercent = headerInfo.memory.memUsagePercent,
                swapEnabled = headerInfo.swap.isEnabled,
                swapPercent = headerInfo.swap.memUsagePercent,
            )
            Spacer(Modifier.weight(1f))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Legend(
                    color = MaterialTheme.colorScheme.primary,
                    text = "Mem ${headerInfo.memory.memUsagePercent}%",
                )
                Text(
                    text = "(可用 ${headerInfo.memory.memAvailableSizeString})",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 15.dp),
                )
                Legend(
                    color = MaterialTheme.colorScheme.tertiary,
                    text = if (headerInfo.swap.isEnabled) {
                        "Swap ${headerInfo.swap.memUsagePercent}%"
                    } else {
                        "Swap 0%"
                    },
                )
                Text(
                    text = if (headerInfo.swap.isEnabled) {
                        "(可用 ${headerInfo.swap.memAvailableSizeString})"
                    } else {
                        "(不可用)"
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 15.dp),
                )
            }
        }
    }
}

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.size(6.dp))
        Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

/** 老版复刻首页同款 CPU 单环。 */
@Composable
private fun Ring(percent: Int) {
    val size = 82.dp
    val stroke = 14.dp
    val pct = percent.coerceIn(0, 100) / 100f
    val trackColor = MaterialTheme.colorScheme.primaryContainer
    val progressColor = MaterialTheme.colorScheme.primary
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val strokePx = stroke.toPx()
            val inset = Offset(strokePx / 2, strokePx / 2)
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(strokePx, cap = StrokeCap.Round),
                topLeft = inset,
                size = arcSize,
            )
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * pct,
                useCenter = false,
                style = Stroke(strokePx, cap = StrokeCap.Round),
                topLeft = inset,
                size = arcSize,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("CPU", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "${percent.coerceIn(0, 100)}%",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** 老版复刻首页同款 Mem/Swap 双环。 */
@Composable
private fun MemSwapRing(memPercent: Int, swapEnabled: Boolean, swapPercent: Int) {
    val box = 82.dp
    val outerStroke = 14.dp
    val innerStroke = 8.dp
    val mem = memPercent.coerceIn(0, 100) / 100f
    val swap = if (swapEnabled) swapPercent.coerceIn(0, 100) / 100f else 0f
    val trackColor = MaterialTheme.colorScheme.primaryContainer
    val memColor = MaterialTheme.colorScheme.primary
    val swapColor = MaterialTheme.colorScheme.tertiary
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(box)) {
        Canvas(Modifier.size(box)) {
            val outerStrokePx = outerStroke.toPx()
            val innerStrokePx = innerStroke.toPx()
            val outerInset = Offset(outerStrokePx / 2, outerStrokePx / 2)
            val outerSize = Size(
                this.size.width - outerStrokePx,
                this.size.height - outerStrokePx,
            )
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(outerStrokePx, cap = StrokeCap.Round),
                topLeft = outerInset,
                size = outerSize,
            )
            drawArc(
                color = memColor,
                startAngle = -90f,
                sweepAngle = 360f * mem,
                useCenter = false,
                style = Stroke(outerStrokePx, cap = StrokeCap.Round),
                topLeft = outerInset,
                size = outerSize,
            )
            val innerPad = outerStrokePx + 3.dp.toPx() + innerStrokePx / 2
            val innerInset = Offset(innerPad, innerPad)
            val innerSize = Size(
                this.size.width - 2 * innerPad,
                this.size.height - 2 * innerPad,
            )
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(innerStrokePx, cap = StrokeCap.Round),
                topLeft = innerInset,
                size = innerSize,
            )
            drawArc(
                color = swapColor,
                startAngle = -90f,
                sweepAngle = 360f * swap,
                useCenter = false,
                style = Stroke(innerStrokePx, cap = StrokeCap.Round),
                topLeft = innerInset,
                size = innerSize,
            )
        }
        Text("Mem", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}
