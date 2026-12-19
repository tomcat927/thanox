package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.StartRecords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.sqrt

private data class Slice(val pkg: String, val count: Int, val start: Float, val sweep: Float)

/**
 * 启动记录图表（对齐官方 ComposeStartChartActivity / StartChartScreen）：
 *  - 顶栏 ← / 标题「启动记录」 / 清空（只清当前分类，对齐 clearRecordsForCurrentCategory）
 *  - 分类下拉：允许 / 阻止 / 合并（官方 Category）
 *  - 环形图（官方 PieChart）：每应用一段，中心显示总次数；点扇区→该应用详细记录
 *  - 图例（官方 Legend）：每行 应用名 + 次数，点击同样进入该应用记录
 *  - 排除 android / com.android.systemui，按次数降序，最多 24 段（官方 subList(0, min(size,24))）
 */
@Composable
fun StartChartScreen(onBack: () -> Unit, onDetail: (String?) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var category by remember { mutableStateOf("合并") }
    var entries by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val labels = remember { HashMap<String, String>() }

    fun labelOf(pkg: String): String {
        labels[pkg]?.let { return it }
        val l = try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Throwable) { pkg }
        labels[pkg] = l
        return l
    }

    fun load() {
        scope.launch {
            loading = true
            val cat = category
            entries = withContext(Dispatchers.IO) {
                when (cat) {
                    "允许" -> StartRecords.counts(allow = true, blocked = false)
                    "阻止" -> StartRecords.counts(allow = false, blocked = true)
                    else -> StartRecords.counts(allow = true, blocked = true)
                }
            }
            loading = false
        }
    }

    LaunchedEffect(category) { load() }

    val total = remember(entries) { entries.sumOf { it.second } }
    val slices = remember(entries) {
        val top = entries.take(24)
        val sum = top.sumOf { it.second }.coerceAtLeast(1)
        var acc = 0f
        top.map { (pkg, n) ->
            val sweep = 360f * n / sum
            Slice(pkg, n, acc, sweep).also { acc += sweep }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = {
                scope.launch {
                    val cat = category
                    withContext(Dispatchers.IO) {
                        when (cat) {
                            // 清空「当前分类」的记录：保留另一类（对齐官方 resetStartRecordsAllowed/Blocked）
                            "允许" -> StartRecords.clearOf(setOf("block"))
                            "阻止" -> StartRecords.clearOf(setOf("allow"))
                            else -> StartRecords.clear()
                        }
                    }
                    status = "已清空「$cat」记录"
                    load()
                }
            }) { Text("清空", fontSize = 14.sp) }
        }
        Text("启动记录", fontSize = 26.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))

        // 分类选择（允许 / 阻止 / 合并）
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            for (c in listOf("允许", "阻止", "合并")) {
                val on = c == category
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp))
                        .background(if (on) Color(0xFF3D5AFE).copy(alpha = 0.12f) else Color(0xFFEDEFF6))
                        .clickable { category = c }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (on) "▽ $c" else c, fontSize = 13.sp,
                        color = if (on) Color(0xFF3D5AFE) else Color(0xFF6B7080)
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            Spacer(Modifier.weight(1f))
            Text("$total 次", fontSize = 12.sp, color = Color(0xFF9AA0B4))
        }
        if (status.isNotBlank()) {
            Text(status, fontSize = 12.sp, color = Color(0xFF6B5B95),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("统计中…", fontSize = 13.sp, color = Color(0xFF9AA0B4))
            }
            return@Column
        }

        if (slices.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "该分类暂无记录：需 Xposed 模块生效后才会记录后台启动；\n" +
                        "若已开启「尽力省电」会暂停记录。",
                    fontSize = 13.sp, color = Color(0xFF9AA0B4)
                )
            }
            return@Column
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 环形图 + 中心总数（点中心=查看全部记录，对齐官方 onCenterSelected；点扇区=该应用）
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth(0.56f).aspectRatio(1f)) {
                    Canvas(
                        Modifier.fillMaxSize().padding(8.dp).pointerInput(slices) {
                            detectTapGestures { off ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val dx = off.x - cx
                                val dy = off.y - cy
                                val dist = sqrt(dx * dx + dy * dy)
                                val outer = size.width / 2f
                                // 仅环带命中扇区，中心区域留给「查看全部记录」
                                if (dist > outer * 0.42f && dist <= outer) {
                                    var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                                    if (deg < 0f) deg += 360f
                                    slices.firstOrNull { deg >= it.start && deg < it.start + it.sweep }
                                        ?.let { onDetail(it.pkg) }
                                }
                            }
                        }
                    ) {
                        val sw = 34.dp.toPx()
                        val inset = sw / 2
                        val sz = Size(size.width - sw, size.height - sw)
                        slices.forEachIndexed { idx, s ->
                            drawArc(
                                color = ChartPalette.colorOf(idx),
                                startAngle = -90f + s.start, sweepAngle = s.sweep,
                                useCenter = false, style = Stroke(width = sw),
                                topLeft = Offset(inset, inset), size = sz
                            )
                        }
                    }
                    // 中心总数（点击=查看详细记录）
                    Box(
                        Modifier.align(Alignment.Center).fillMaxSize(0.42f)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .clickable { onDetail(null) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$total", fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("点击扇区查看该应用详细记录，点击中心查看全部记录",
                fontSize = 11.sp, color = Color(0xFF9AA0B4))

            // 图例：应用名 + 次数（可点进该应用记录）
            Card(
                Modifier.fillMaxWidth().padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                    entries.take(24).forEachIndexed { idx, (pkg, n) ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { onDetail(pkg) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(12.dp).clip(RoundedCornerShape(3.dp))
                                    .background(ChartPalette.colorOf(idx))
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                labelOf(pkg), fontSize = 14.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text("$n", fontSize = 13.sp, color = Color(0xFF6B7080))
                        }
                    }
                }
            }
        }
    }
}

/** 与官方 TrendChart 相近的调色板（循环取色）。 */
private object ChartPalette {
    private val colors = listOf(
        Color(0xFF3D5AFE), Color(0xFF00BFA5), Color(0xFFFFA726), Color(0xFFEC407A),
        Color(0xFF7E57C2), Color(0xFF26A69A), Color(0xFFEF5350), Color(0xFF42A5F5),
        Color(0xFF9CCC65), Color(0xFFFF7043), Color(0xFFAB47BC), Color(0xFF5C6BC0),
    )
    fun colorOf(index: Int): Color = colors[index.mod(colors.size)]
}
