package com.tomcat927.thanox.pro.ui

import androidx.compose.material3.MaterialTheme

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.tomcat927.thanox.pro.core.NotifLog

private const val WECHAT_PKG = "com.tencent.mm"

/**
 * 微信代收（降级）：展示 NotificationListenerService 监听到的通知，按来源分类（微信/其他），
 * 并提供“开启通知使用权”。不 hook 微信本体。
 */
@Composable
fun WeChatCollectScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var entries by remember { mutableStateOf<List<NotifLog.NEntry>>(emptyList()) }
    var refreshed by remember { mutableStateOf(0) }
    var src by remember { mutableStateOf("全部") }

    androidx.compose.runtime.LaunchedEffect(refreshed) { entries = NotifLog.entries(300) }

    val wechatN = entries.count { it.pkg == WECHAT_PKG }
    val otherN = entries.size - wechatN
    val shown = when (src) {
        "微信" -> entries.filter { it.pkg == WECHAT_PKG }
        "其他" -> entries.filter { it.pkg != WECHAT_PKG }
        else -> entries
    }
    val df = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("微信代收", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { refreshed++ }) { Text("刷新") }
        }
        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("微信代收（降级）", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                Text("通过系统「通知使用权」监听并记录通知，按来源分类（微信 com.tencent.mm / 其他）。不 hook 微信本体；完整代收需 Xposed。",
                    fontSize = 11.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(vertical = 4.dp))
                Button(onClick = {
                    val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { ctx.startActivity(i) }
                }, modifier = Modifier.fillMaxWidth()) { Text("开启通知使用权") }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SrcChip("全部 ${entries.size}", src == "全部") { src = "全部" }
            SrcChip("微信 $wechatN", src == "微信") { src = "微信" }
            SrcChip("其他 $otherN", src == "其他") { src = "其他" }
        }
        if (shown.isEmpty()) {
            Text(if (entries.isEmpty()) "暂无。请先「开启通知使用权」，之后微信等应用的通知会出现在这里。" else "该来源暂无记录。",
                fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
                items(shown) { e ->
                    val srcTag = if (e.pkg == WECHAT_PKG) "微信" else e.pkg
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text("${df.format(java.util.Date(e.timeMs))}  ·  $srcTag", fontSize = 11.sp,
                                color = if (e.pkg == WECHAT_PKG) Color(0xFF2E7D32) else Color(0xFF9AA0B4))
                            Text("${e.title}: ${e.text}", fontSize = 13.sp, color = Color(0xFF3A3F66), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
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
