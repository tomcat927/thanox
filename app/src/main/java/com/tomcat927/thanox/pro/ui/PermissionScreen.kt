package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme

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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Shell
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 权限管理（功能版）：通过 Xposed PermNotifyHook 记录的敏感权限使用日志（/data/system/thanox/perm_log）展示，
 * 并提供“记录开关”（写 perm_notify="*" 开启记录）。
 */
@Composable
fun PermissionScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var recording by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<String>>(emptyList()) }
    var msg by remember { mutableStateOf("") }
    var detailPkg by remember { mutableStateOf<String?>(null) }
    var detailLabel by remember { mutableStateOf("") }
    val ctx = LocalContext.current

    suspend fun loadRecords() {
        rows = withContext(Dispatchers.IO) {
            Shell.runSu("tail -n 200 /data/system/thanox/perm_log 2>/dev/null")
                .lineSequence().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("(") }.toList().asReversed()
        }
    }
    suspend fun loadState() {
        val v = withContext(Dispatchers.IO) { Shell.runSu("cat /data/system/thanox/perm_notify 2>/dev/null") }
        recording = v.contains("*")
    }
    LaunchedEffect(Unit) { loadState(); loadRecords() }

    if (detailPkg != null) {
        AppConfigScreen(detailPkg!!, detailLabel, onBack = { detailPkg = null })
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("权限管理", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { scope.launch { loadRecords(); msg = "已刷新" } }) { Text("刷新") }
        }

        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("记录权限使用", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                    Text("开启后记录应用使用相机/录音/定位/通讯录等敏感权限", fontSize = 11.sp, color = Color(0xFF9AA0B4))
                }
                Switch(checked = recording, onCheckedChange = { v ->
                    recording = v
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            if (v) {
                                Shell.runSu("mkdir -p /data/system/thanox; touch /data/system/thanox/perm_log; chmod 666 /data/system/thanox/perm_log; printf '*' > /data/system/thanox/perm_notify; chmod 644 /data/system/thanox/perm_notify")
                            } else {
                                Shell.runSu(": > /data/system/thanox/perm_notify; chmod 644 /data/system/thanox/perm_notify")
                            }
                        }
                        msg = if (v) "已开启记录" else "已关闭记录"
                        loadRecords()
                    }
                })
            }
        }
        if (msg.isNotBlank()) Text(msg, fontSize = 12.sp, color = Color(0xFF6B5B95), modifier = Modifier.padding(horizontal = 18.dp))

        Text("近期敏感权限使用记录（最新在上）", fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
        if (rows.isEmpty()) {
            Text("暂无记录。开启上方「记录权限使用」后，应用使用敏感权限会出现在这里。", fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 18.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(rows) { line ->
                    val toks = remember(line) { line.split(Regex("\\s+")).filter { it.isNotBlank() } }
                    val pkg = toks.getOrNull(2) ?: ""
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable {
                                if (pkg.contains(".")) { detailLabel = appLabelOf(ctx, pkg); detailPkg = pkg }
                            }
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                    ) {
                        Text(line, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("›", fontSize = 16.sp, color = Color(0xFF9AA0B4))
                    }
                }
            }
        }
    }
}

private fun appLabelOf(ctx: android.content.Context, pkg: String): String = try {
    val pm = ctx.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
} catch (_: Throwable) { pkg }
