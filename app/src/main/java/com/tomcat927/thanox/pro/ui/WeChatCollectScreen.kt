package com.tomcat927.thanox.pro.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.NotifLog

/**
 * 微信代收（降级实现）：展示 NotificationListenerService 监听到的通知（重点微信），
 * 并提供“开启通知使用权”。不 hook 微信本体。
 */
@Composable
fun WeChatCollectScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var rows by remember { mutableStateOf<List<String>>(emptyList()) }
    var refreshed by remember { mutableStateOf(0) }

    androidx.compose.runtime.LaunchedEffect(refreshed) { rows = NotifLog.recent(200) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("微信代收", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { refreshed++ }) { Text("刷新") }
        }
        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE8EAF3))) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("微信代收（降级）", fontSize = 15.sp, color = Color(0xFF3A3F66))
                Text("通过系统「通知使用权」监听并记录通知（重点微信 com.tencent.mm）。不 hook 微信本体；完整代收需 Xposed。",
                    fontSize = 11.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(vertical = 4.dp))
                Button(onClick = {
                    val i = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { ctx.startActivity(i) }
                }, modifier = Modifier.fillMaxWidth()) { Text("开启通知使用权") }
            }
        }
        Text("已代收通知（最新在上，共 ${rows.size} 条）", fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 18.dp))
        if (rows.isEmpty()) {
            Text("暂无。请先「开启通知使用权」，之后微信等应用的通知会出现在这里。", fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(rows) { line ->
                    Text(line, fontSize = 13.sp, color = Color(0xFF3A3F66), maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp))
                }
            }
        }
    }
}
