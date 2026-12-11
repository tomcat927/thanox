package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Stats

/** 应用锁 解锁历史（完整列表，来自 Stats 运行日志中“应用锁 …”记录）。 */
@Composable
fun AppLockHistoryScreen(onBack: () -> Unit) {
    var rows by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var refresh by remember { mutableStateOf(0) }
    LaunchedEffect(refresh) { rows = Stats.recent().filter { it.second.contains("应用锁") } }
    val df = remember { java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.getDefault()) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("应用锁解锁历史", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { refresh++ }) { Text("刷新") }
        }
        val okN = rows.count { it.second.contains("解锁成功") }
        val failN = rows.count { it.second.contains("解锁失败") }
        val blockN = rows.count { it.second.contains("弹锁屏") }
        Text("共 ${rows.size} 条 · 成功 $okN · 失败 $failN · 拦截弹出 $blockN",
            fontSize = 12.sp, color = Color(0xFF6B5B95), modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
        if (rows.isEmpty()) {
            Text("暂无应用锁记录。", fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(18.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(rows) { (t, m) ->
                    Text(df.format(java.util.Date(t)) + "   " + m, fontSize = 13.sp, color = Color(0xFF3A3F66),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp))
                }
            }
        }
    }
}
