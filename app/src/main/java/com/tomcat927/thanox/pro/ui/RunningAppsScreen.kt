package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.ProcApp
import com.tomcat927.thanox.pro.core.ProcManage
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 进程管理（复刻官方 Thanox ProcessManage）：运行中/缓存中/未在运行 + 每应用内存/CPU/运行时长。 */
@Composable
fun RunningAppsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var thirdOnly by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf<List<ProcApp>>(emptyList()) }
    var cached by remember { mutableStateOf<List<ProcApp>>(emptyList()) }
    var notRunning by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<ProcApp?>(null) }

    suspend fun refresh() {
        loading = true
        val r = withContext(Dispatchers.IO) { ProcManage.load(ctx, thirdOnly) }
        running = r.first
        cached = r.second
        notRunning = r.third
        loading = false
    }

    LaunchedEffect(thirdOnly) { refresh() }

    fun filtered(list: List<ProcApp>): List<ProcApp> =
        if (query.isBlank()) list
        else list.filter { it.label.contains(query, ignoreCase = true) || it.pkg.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showSearch = !showSearch; if (!showSearch) query = "" }) {
                Icon(Icons.Filled.Search, contentDescription = "搜索", tint = Color(0xFF6B5B95))
            }
            TextButton(onClick = { scope.launch { refresh() } }) { Text("刷新") }
        }
        Text("进程管理", fontSize = 30.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        if (showSearch) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("搜索应用") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(selected = !thirdOnly, onClick = { thirdOnly = false }, label = { Text("全部") })
            FilterChip(selected = thirdOnly, onClick = { thirdOnly = true }, label = { Text("三方") })
        }

        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (loading) {
                Text("读取中…", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(16.dp))
            } else {
                val run = filtered(running)
                val cache = filtered(cached)
                LazyColumn(Modifier.fillMaxSize()) {
                    item { SectionHeader("运行中 - ${run.size}") }
                    items(run, key = { "r-" + it.pkg }) { ProcRow(ctx, it) { detail = it } }
                    item { SectionHeader("缓存中 - ${cache.size}") }
                    items(cache, key = { "c-" + it.pkg }) { ProcRow(ctx, it) { detail = it } }
                    item { SectionHeader("未在运行 - $notRunning") }
                    item { Spacer(Modifier.height(90.dp)) }
                }
            }
            FloatingActionButton(
                onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { Rules.cleanBackground() }
                        Stats.log("进程管理 Boost 清理后台")
                        android.widget.Toast.makeText(ctx, "已经清理部分后台任务", android.widget.Toast.LENGTH_SHORT).show()
                        refresh()
                    }
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
            ) { Icon(Icons.Filled.Bolt, contentDescription = "Boost") }
        }
    }

    detail?.let { a ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(a.label) },
            text = {
                Text(
                    "包名：${a.pkg}\n进程数：${a.procCount}  服务数：${a.serviceCount}\n状态：${if (a.running) "运行中" else "缓存中"}\n" +
                            "内存：${a.memMb} MB\nCPU：${a.cpuPct}%\n已运行：${a.runTime}"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { AppOps.forceStop(listOf(a.pkg)) }
                        Stats.log("进程管理 停止 ${a.pkg}")
                        detail = null
                        refresh()
                    }
                }) { Text("停止") }
            },
            dismissButton = { TextButton(onClick = { detail = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, fontSize = 13.sp, color = Color(0xFF9AA0B4), fontWeight = FontWeight.Medium,
        modifier = Modifier.fillMaxWidth().background(Color(0xFFF2F3F7)).padding(horizontal = 18.dp, vertical = 10.dp))
}

@Composable
private fun ProcRow(ctx: android.content.Context, a: ProcApp, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEDEFF6)),
            contentAlignment = Alignment.Center
        ) {
            val icon = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
            if (icon != null) Image(bitmap = icon, contentDescription = a.label, modifier = Modifier.size(36.dp))
            else Text(a.label.take(1), fontSize = 16.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(a.label, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val procSvc = if (a.serviceCount > 0) "${a.procCount}个进程和${a.serviceCount}个服务" else "${a.procCount}个进程"
            Text("$procSvc · 已运行 ${a.runTime}", fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("${a.memMb} MB", fontSize = 13.sp, color = Color(0xFF3A3F66))
            Text("CPU ${a.cpuPct}%", fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
    }
}
