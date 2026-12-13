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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.ProcApp
import com.tomcat927.thanox.pro.core.ProcManage
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.Shell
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
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(showSearch) {
        if (showSearch) { focusRequester.requestFocus(); keyboard?.show() }
    }

    suspend fun refresh() {
        loading = true
        val r = withContext(Dispatchers.IO) { ProcManage.load(ctx, thirdOnly) }
        running = r.first
        cached = r.second
        notRunning = r.third
        loading = false
    }

    LaunchedEffect(thirdOnly) { refresh() }

    detail?.let { a ->
        ProcDetailScreen(a.pkg, a.label, onBack = { detail = null })
        return
    }

    fun filtered(list: List<ProcApp>): List<ProcApp> =
        if (query.isBlank()) list
        else list.filter { it.label.contains(query, ignoreCase = true) || it.pkg.contains(query, ignoreCase = true) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (showSearch) { showSearch = false; query = "" } else onBack() }) { Text("←", fontSize = 22.sp) }
            if (showSearch) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("搜索应用") },
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp).focusRequester(focusRequester)
                )
                TextButton(onClick = { query = "" }) { Text("✕", fontSize = 18.sp) }
            } else {
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showSearch = true }) {
                    Icon(Icons.Filled.Search, contentDescription = "搜索", tint = Color(0xFF6B5B95))
                }
                TextButton(onClick = { scope.launch { refresh() } }) { Text("刷新") }
            }
        }
        if (!showSearch) {
            Text("进程管理", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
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

/** 应用运行状态详情（对齐官方 RunningAppStateDetailsActivity）：进程(id/内存) + 服务列表 + 停止。 */
@Composable
private fun ProcDetailScreen(pkg: String, label: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var procs by remember { mutableStateOf<List<Triple<Int, Long, String>>>(emptyList()) }
    var services by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var confirmStop by remember { mutableStateOf(false) }

    LaunchedEffect(pkg) {
        val r = withContext(Dispatchers.IO) {
            val ps = Shell.exec("ps -A -o PID,RSS,NAME").lineSequence()
                .map { it.trim().split(Regex("\\s+")) }
                .filter { it.size >= 3 && (it[2] == pkg || it[2].startsWith("$pkg.")) }
                .map { Triple(it[0].toIntOrNull() ?: 0, ((it[1].toLongOrNull() ?: 0L) / 1024), it[2]) }
                .toList()
            val svc = Shell.exec("dumpsys activity services $pkg").lineSequence()
                .mapNotNull { line ->
                    Regex("ServiceRecord\\{[^ ]+ \\S+ ([^/]+)/([^}]+)\\}").find(line)?.let { m ->
                        if (m.groupValues[1] == pkg) m.groupValues[2] else null
                    }
                }.toList()
            Pair(ps, svc)
        }
        procs = r.first
        services = r.second
        loading = false
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text(label, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
        }
        if (loading) {
            Text("读取中…", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(16.dp))
        } else {
            SectionHeader("进程 - ${procs.size}")
            if (procs.isEmpty()) {
                Text("无进程", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(18.dp))
            }
            procs.forEach { (pid, mem, name) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("id: $pid · 运行中", fontSize = 11.sp, color = Color(0xFF9AA0B4))
                    }
                    Text("$mem MB", fontSize = 13.sp, color = Color(0xFF3A3F66))
                }
            }
            SectionHeader("服务 - ${services.size}")
            if (services.isEmpty()) {
                Text("无服务", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(18.dp))
            }
            services.forEach { cls ->
                Text(cls.substringAfterLast('.'), fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth().padding(20.dp)) {
                Button(onClick = { confirmStop = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("停止 $label")
                }
            }
        }
    }

    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            title = { Text("停止 $label") },
            text = { Text("将强制停止该应用（am force-stop），你确定吗？") },
            confirmButton = {
                TextButton(onClick = {
                    confirmStop = false
                    scope.launch {
                        withContext(Dispatchers.IO) { AppOps.forceStop(listOf(pkg)) }
                        Stats.log("进程详情 停止 $pkg")
                        onBack()
                    }
                }) { Text("停止") }
            },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("取消") } }
        )
    }
}
