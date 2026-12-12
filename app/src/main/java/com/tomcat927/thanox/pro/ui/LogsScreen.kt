package com.tomcat927.thanox.pro.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Stats
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogsScreen() {
    val ctx = LocalContext.current
    var logs by remember { mutableStateOf(Stats.recent()) }
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            try {
                val text = logs.joinToString("\n") { fmt.format(Date(it.first)) + "  " + it.second }
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            } catch (_: Throwable) {}
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("运行记录", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { exportLauncher.launch("thanox-log.txt") }) { Text("导出") }
            TextButton(onClick = { logs = Stats.recent() }) { Text("刷新") }
            TextButton(onClick = { Stats.clear(); logs = Stats.recent() }) { Text("清空") }
        }
        if (logs.isEmpty()) {
            Text("暂无记录", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(logs) { pair ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(fmt.format(Date(pair.first)), fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(pair.second, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}
