package com.tomcat927.thanox.pro.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Stats

/**
 * 运行记录（对齐官方「运行记录」）：展示 Stats 环形日志（最多 300 条，最新在前）。
 * 支持刷新 / 全部复制 / 清空。
 */
@Composable
fun LogsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var lines by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var refreshed by remember { mutableStateOf(0) }

    LaunchedEffect(refreshed) { lines = Stats.recent() }
    val df = remember { java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.getDefault()) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface) }
            Text("运行记录", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { refreshed++ }) { Text("刷新") }
            TextButton(onClick = {
                val text = lines.joinToString("\n") { "${df.format(java.util.Date(it.first))}  ${it.second}" }.ifBlank { "(无记录)" }
                try {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("thanox_stats", text))
                } catch (_: Throwable) {}
            }) { Text("复制") }
            TextButton(onClick = { Stats.clear(); refreshed++ }) { Text("清空") }
        }
        Text("最近 ${lines.size} 条运行日志（最多 300 条，最新在上）", fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 18.dp))

        if (lines.isEmpty()) {
            Text("暂无运行记录", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(18.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
                items(lines) { e ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 5.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(df.format(java.util.Date(e.first)), fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            Text(e.second, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                item { Spacer(Modifier.padding(20.dp)) }
            }
        }
    }
}
