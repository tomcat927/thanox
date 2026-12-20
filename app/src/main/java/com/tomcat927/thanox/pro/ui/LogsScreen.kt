package com.tomcat927.thanox.pro.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
fun LogsScreen(onBack: () -> Unit) {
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

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "运行记录", onBack = onBack, actions = {
            TextButton(onClick = { exportLauncher.launch("thanox-log.txt") }) { Text("导出", fontSize = 14.sp, color = OxColors.primary) }
            TextButton(onClick = { logs = Stats.recent() }) { Text("刷新", fontSize = 14.sp, color = OxColors.primary) }
            TextButton(onClick = { Stats.clear(); logs = Stats.recent() }) { Text("清空", fontSize = 14.sp, color = OxColors.primary) }
        })
        if (logs.isEmpty()) {
            Text("暂无记录", fontSize = 13.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(logs) { pair ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(fmt.format(Date(pair.first)), fontSize = 12.sp,
                            color = OxColors.onSurfaceVariant)
                        Text(pair.second, fontSize = 14.sp, color = OxColors.onSurface)
                    }
                }
            }
        }
    }
}
