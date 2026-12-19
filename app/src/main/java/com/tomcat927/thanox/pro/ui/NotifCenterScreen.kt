package com.tomcat927.thanox.pro.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.NotifLog

/**
 * 通知记录（对齐官方通知记录器）：通过 NotificationListenerService 采集全部应用通知，
 * 按应用筛选/计数，支持搜索与清空。数据仅本地保存最近 200 条，不 hook 应用本体。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotifCenterScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var entries by remember { mutableStateOf<List<NotifLog.NEntry>>(emptyList()) }
    var refreshed by remember { mutableStateOf(0) }
    var sel by remember { mutableStateOf("全部") }
    var query by remember { mutableStateOf("") }
    var labels by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var detail by remember { mutableStateOf<NotifLog.NEntry?>(null) }
    var byStats by remember { mutableStateOf(false) }
    var pendingDel by remember { mutableStateOf<NotifLog.NEntry?>(null) }

    LaunchedEffect(refreshed) {
        entries = NotifLog.entries(200)
        if (labels.isEmpty()) {
            labels = runCatching {
                AppOps.listLaunchable(ctx).associate { it.pkg to it.label }
            }.getOrDefault(emptyMap())
        }
        if (sel != "全部" && entries.none { it.pkg == sel }) sel = "全部"
    }

    fun labelOf(pkg: String) = labels[pkg] ?: pkg

    val counts = entries.groupingBy { it.pkg }.eachCount()
    val pkgs = counts.entries.sortedByDescending { it.value }.map { it.key }
    val shown = entries.filter { e ->
        (sel == "全部" || e.pkg == sel) &&
            (query.isBlank() || e.title.contains(query, true) || e.text.contains(query, true) ||
                labelOf(e.pkg).contains(query, true) || e.pkg.contains(query, true))
    }
    val df = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("通知记录", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { refreshed++ }) { Text("刷新") }
            TextButton(onClick = {
                val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
                val sb = StringBuilder()
                for (e in entries) {
                    sb.append(fmt.format(java.util.Date(e.timeMs))).append("  [").append(labelOf(e.pkg)).append("]  ")
                        .append(e.title).append(": ").append(e.text).append("\n")
                }
                val text = sb.toString().ifBlank { "(无通知记录)" }
                try {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("thanox_notif", text))
                } catch (_: Throwable) {}
                try {
                    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    ctx.startActivity(Intent.createChooser(i, "导出/分享通知记录").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Throwable) {}
            }) { Text("导出") }
            TextButton(onClick = { NotifLog.clear(); refreshed++ }) { Text("清空") }
        }

        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("搜索标题 / 内容 / 应用") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
        )

        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("通知记录（降级）", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                Text("通过系统「通知使用权」记录所有应用的通知，按应用筛选/统计；仅本地保存最近 200 条。不 hook 应用本体，完整拦截需 Xposed。",
                    fontSize = 11.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(vertical = 4.dp))
                Button(onClick = {
                    val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { ctx.startActivity(i) }
                }, modifier = Modifier.fillMaxWidth()) { Text("开启通知使用权") }
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SrcChip("全部 ${entries.size}", sel == "全部") { sel = "全部" }
            for (p in pkgs) {
                SrcChip("${labelOf(p)} ${counts[p] ?: 0}", sel == p) { sel = p }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SrcChip("时间线", !byStats) { byStats = false }
            SrcChip("统计", byStats) { byStats = true }
        }

        if (byStats) {
            val stat = entries.groupingBy { it.pkg }.eachCount().entries.sortedByDescending { it.value }
            val maxCount = (stat.firstOrNull()?.value ?: 1).coerceAtLeast(1)
            LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
                items(stat) { s ->
                    val p = s.key
                    val c = s.value
                    Column(Modifier.fillMaxWidth().clickable { sel = p; byStats = false }.padding(horizontal = 18.dp, vertical = 8.dp)) {
                        Text("${labelOf(p)}    $c", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp)
                            .clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            Box(Modifier.fillMaxWidth((c.toFloat() / maxCount)).height(6.dp)
                                .clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.primary))
                        }
                    }
                }
            }
        } else if (shown.isEmpty()) {
            Text(
                if (entries.isEmpty()) "暂无记录。请先「开启通知使用权」，之后各应用通知会出现在这里。" else "无匹配记录。",
                fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(16.dp)
            )
        } else {
            val groups = remember(shown) {
                val m = LinkedHashMap<String, MutableList<NotifLog.NEntry>>()
                for (e in shown) m.getOrPut(dayLabel(e.timeMs)) { mutableListOf() }.add(e)
                m
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
                groups.forEach { (label, list) ->
                    item(key = "h_$label") {
                        Text("$label · ${list.size} 条", fontSize = 12.sp, fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
                    }
                    items(list) { e ->
                        Row(Modifier.fillMaxWidth().combinedClickable(onClick = { detail = e }, onLongClick = { pendingDel = e }).padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text("${df.format(java.util.Date(e.timeMs))}  ·  ${labelOf(e.pkg)}",
                                    fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                Text("${e.title}: ${e.text}", fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    val d = detail
    if (d != null) {
        val df2 = remember { java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text("通知详情") },
            text = {
                Column {
                    Text(df2.format(java.util.Date(d.timeMs)), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${labelOf(d.pkg)}  (${d.pkg})", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(vertical = 4.dp))
                    Text(d.title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(d.text, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("notif", "${d.title}: ${d.text}"))
                    detail = null
                }) { Text("复制") }
            },
            dismissButton = { TextButton(onClick = { detail = null }) { Text("关闭") } }
        )
    }

    val pd = pendingDel
    if (pd != null) {
        AlertDialog(
            onDismissRequest = { pendingDel = null },
            title = { Text("删除该条记录") },
            text = { Text("${labelOf(pd.pkg)}: ${pd.title}") },
            confirmButton = {
                TextButton(onClick = { NotifLog.remove(pd); pendingDel = null; refreshed++ }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { pendingDel = null }) { Text("取消") } }
        )
    }
}

private fun dayLabel(ms: Long): String {
    val fmtDay = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault())
    val cal = java.util.Calendar.getInstance()
    val today = fmtDay.format(cal.time)
    cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
    val yesterday = fmtDay.format(cal.time)
    val k = fmtDay.format(java.util.Date(ms))
    return when (k) {
        today -> "今天"
        yesterday -> "昨天"
        else -> java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date(ms))
    }
}

@Composable
private fun SrcChip(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (active) Color(0xFF6B5B95) else Color(0xFFE3E6F2))
            .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(text, fontSize = 13.sp, color = if (active) Color.White else Color(0xFF3A3F66)) }
}
