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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.tomcat927.thanox.pro.core.ShizukuManager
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
    var backendHint by remember { mutableStateOf<String?>(null) }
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
        // 后端可用性提示：列表为空且 Shizuku 不可用时，多半是执行后端（Shizuku/root）没起来
        backendHint = if (running.isEmpty() && cached.isEmpty()) {
            val ready = try { ShizukuManager.canExec() } catch (_: Throwable) { false }
            if (!ready) "未检测到 Shizuku 或 root 执行权限，无法读取进程。请先启动 Shizuku（或授予 root），再点『刷新』。" else null
        } else null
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
                    if (backendHint != null) {
                        item {
                            Card(
                                Modifier.fillMaxWidth().padding(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1EF)),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("⚠ ${backendHint!!}", fontSize = 13.sp, color = Color(0xFFB23A2E))
                                    Spacer(Modifier.height(8.dp))
                                    TextButton(onClick = { scope.launch { refresh() } }) { Text("刷新") }
                                }
                            }
                        }
                    }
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

/** 应用运行状态详情（对齐官方 RunningAppStateDetailsActivity）：按进程分卡片 — 进程(id/内存/CPU)+进程名+运行中 + N个服务(短名/由应用启动·已运行/完整组件名) + 停止；右上 ⚙ 进应用配置页。 */
@Composable
private fun ProcDetailScreen(pkg: String, label: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<ProcGroup>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var confirmStop by remember { mutableStateOf(false) }
    var showConfig by remember { mutableStateOf(false) }

    suspend fun reload() {
        groups = withContext(Dispatchers.IO) { loadProcGroups(pkg) }
    }

    LaunchedEffect(pkg) {
        reload()
        loading = false
    }

    if (showConfig) {
        AppConfigScreen(pkg, label, onBack = { showConfig = false })
        return
    }

    Box(Modifier.fillMaxSize().background(Color(0xFFF2F3F5))) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("←", fontSize = 22.sp, color = Color(0xFF222222)) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showConfig = true }) { Text("⚙", fontSize = 22.sp, color = Color(0xFF222222)) }
            }
            Text(label, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp))
            if (loading) {
                Text("读取中…", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(16.dp))
            } else {
                if (groups.isEmpty()) {
                    Text("无进程", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(18.dp))
                }
                groups.forEach { g ->
                    ProcCard(
                        ctx, pkg, g,
                        onStopProcess = { pid ->
                            scope.launch {
                                val out = withContext(Dispatchers.IO) { runPrivileged("kill -9 $pid") }
                                Stats.log("进程详情 停止进程 $pkg pid=$pid -> ${out.take(60)}")
                                android.widget.Toast.makeText(ctx, "停止进程 $pid: ${out.take(40)}", android.widget.Toast.LENGTH_SHORT).show()
                                reload()
                            }
                        },
                        onStopService = { full ->
                            scope.launch {
                                val out = withContext(Dispatchers.IO) { runPrivileged("am stopservice -n " + full.replace("$", "\\$")) }
                                Stats.log("进程详情 停止服务 $full -> ${out.take(60)}")
                                android.widget.Toast.makeText(ctx, "停止服务: ${out.take(40)}", android.widget.Toast.LENGTH_SHORT).show()
                                reload()
                            }
                        },
                        onCopy = { text -> copyToClipboard(ctx, text) }
                    )
                }
                Button(onClick = { confirmStop = true }, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("停止 $label")
                }
                Spacer(Modifier.height(10.dp))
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

/** 单个进程卡片（对齐官方 RunningAppStateDetails 的每进程卡片：进程头带菜单、主进程标记、缓存中、服务子列表带菜单）。 */
@Composable
private fun ProcCard(
    ctx: android.content.Context,
    pkg: String,
    g: ProcGroup,
    onStopProcess: (Int) -> Unit,
    onStopService: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            var procMenu by remember { mutableStateOf(false) }
            Box(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("▶ 进程", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF222222))
                    if (g.name == pkg) {
                        Spacer(Modifier.width(6.dp))
                        Pill("主进程", Color(0xFFE6F0FF), Color(0xFF2F6BFF))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("(id: ${g.pid})", fontSize = 12.sp, color = Color(0xFF9AA0B4))
                    Spacer(Modifier.weight(1f))
                    Pill("${g.memMb} MB", Color(0xFFE6EAFF), Color(0xFF3D5AFE))
                    Spacer(Modifier.width(6.dp))
                    Pill("CPU ${g.cpuPct}%", Color(0xFFEDEFF3), Color(0xFF6B7280))
                }
                DropdownMenu(expanded = procMenu, onDismissRequest = { procMenu = false }) {
                    DropdownMenuItem(text = { Text("复制进程名") }, onClick = { onCopy(g.name); procMenu = false })
                    DropdownMenuItem(text = { Text("停止该进程") }, onClick = { onStopProcess(g.pid); procMenu = false })
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().clickable { procMenu = true }, verticalAlignment = Alignment.CenterVertically) {
                IconBox(ctx, pkg, g.name, 26)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(g.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color(0xFF222222))
                    Text(if (g.cached) "缓存中" else "运行中", fontSize = 11.sp, color = Color(0xFF9AA0B4))
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("${g.services.size}个服务", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF222222))
            if (g.services.isEmpty()) {
                Text("无运行中的服务", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(vertical = 8.dp))
            }
            g.services.forEach { s -> SvcRow(ctx, pkg, s, onStopService, onCopy) }
        }
    }
}

@Composable
private fun SvcRow(
    ctx: android.content.Context,
    pkg: String,
    s: ProcSvcInfo,
    onStopService: (String) -> Unit,
    onCopy: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable { menu = true }.padding(top = 10.dp), verticalAlignment = Alignment.Top) {
            IconBox(ctx, pkg, null, 26)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(s.short, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color(0xFF222222), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("由应用启动 • 已运行 ${s.runTime}", fontSize = 11.sp, color = Color(0xFF9AA0B4))
                Text(s.full, fontSize = 10.sp, color = Color(0xFFB0B4C0), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("复制服务名") }, onClick = { onCopy(s.full); menu = false })
            DropdownMenuItem(text = { Text("停止该服务") }, onClick = { onStopService(s.full); menu = false })
        }
    }
}

@Composable
private fun IconBox(ctx: android.content.Context, pkg: String, name: String?, sizeDp: Int) {
    Box(
        Modifier.size(sizeDp.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFFEDEFF6)),
        contentAlignment = Alignment.Center
    ) {
        val ic = remember(pkg) { loadAppIcon(ctx, pkg) }
        if (ic != null) Image(bitmap = ic, contentDescription = name, modifier = Modifier.size((sizeDp - 4).dp))
        else Text(name?.take(1) ?: "•", fontSize = 12.sp)
    }
}

@Composable
private fun Pill(text: String, bg: Color, fg: Color) {
    Text(text, fontSize = 11.sp, color = fg,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp))
}

private data class ProcSvcInfo(val short: String, val full: String, val startedByApp: Boolean, val runTime: String)
private data class ProcGroup(val pid: Int, val name: String, val memMb: Long, val cpuPct: String, val services: List<ProcSvcInfo>, val cached: Boolean = false)

/** 读取某应用的进程与按进程归属的服务（ps + top CPU + dumpsys activity services）。 */
private fun loadProcGroups(pkg: String): List<ProcGroup> {
    // CPU 映射 pid -> 百分比字符串
    val cpuMap = HashMap<Int, String>()
    try {
        Shell.exec("top -b -n 1 -o PID,%CPU,RES,CMDLINE").lineSequence().forEach { line ->
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size >= 2) {
                val pid = parts[0].toIntOrNull()
                if (pid != null && parts[1].matches(Regex("[0-9]+(\\.[0-9]+)?"))) cpuMap[pid] = parts[1]
            }
        }
    } catch (_: Throwable) { }
    // 进程列表（ps NAME 可能是完整进程名，如 com.tencent.mm / com.tencent.mm:push）
    val procs = ArrayList<Triple<Int, Long, String>>()
    try {
        Shell.exec("ps -A -o PID,RSS,NAME").lineSequence().forEach { line ->
            val p = line.trim().split(Regex("\\s+"))
            if (p.size >= 3) {
                val pid = p[0].toIntOrNull()
                val name = p[2]
                if (pid != null && (name == pkg || name.startsWith("$pkg:"))) {
                    procs.add(Triple(pid, (p[1].toLongOrNull() ?: 0L) / 1024, name))
                }
            }
        }
    } catch (_: Throwable) { }
    // 每进程 oom_score_adj（用于区分 运行中/缓存中：>=900 视为缓存）
    val oom = HashMap<Int, Int>()
    if (procs.isNotEmpty()) {
        try {
            val cmd = "for p in " + procs.joinToString(" ") { it.first.toString() } +
                    "; do echo \"\$p \$(cat /proc/\$p/oom_score_adj 2>/dev/null)\"; done"
            for (line in Shell.exec(cmd).lineSequence()) {
                val t = line.trim().split(" ")
                if (t.size >= 2) {
                    val pid = t[0].toIntOrNull(); val adj = t[1].toIntOrNull()
                    if (pid != null && adj != null) oom[pid] = adj
                }
            }
        } catch (_: Throwable) { }
    }
    // 每进程 PSS（对齐官方内存口径；root/shell 读 /proc/<pid>/smaps_rollup）
    val pssKb = HashMap<Int, Long>()
    if (procs.isNotEmpty()) {
        try {
            val cmd = "for p in " + procs.joinToString(" ") { it.first.toString() } +
                    "; do echo \"P \$p \$(grep '^Pss:' /proc/\$p/smaps_rollup 2>/dev/null | head -1)\"; done"
            Regex("P (\\d+) Pss:\\s+(\\d+)").findAll(Shell.exec(cmd)).forEach { m ->
                val pid = m.groupValues[1].toIntOrNull()
                val kb = m.groupValues[2].toLongOrNull()
                if (pid != null && kb != null) pssKb[pid] = kb
            }
        } catch (_: Throwable) { }
    }
    // 服务：解析 dumpsys activity services 的每个 ServiceRecord 块，按 processName 归属
    val svcByProc = HashMap<String, MutableList<ProcSvcInfo>>()
    var comp: String? = null
    var procName: String? = null
    var createTime: String? = null
    var startRequested = false
    fun flush() {
        val c = comp; val pn = procName
        if (c != null && pn != null) {
            svcByProc.getOrPut(pn) { ArrayList<ProcSvcInfo>() }
                .add(ProcSvcInfo(c.substringAfterLast('.'), c, startRequested, fmtDur(createTime ?: "")))
        }
        comp = null; procName = null; createTime = null; startRequested = false
    }
    try {
        Shell.exec("dumpsys activity services $pkg").lineSequence().forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("* ServiceRecord{") -> {
                    flush()
                    Regex("ServiceRecord\\{[^ ]+ \\S+ ([^/\\s}]+/[^\\s}]+)").find(line)?.let { comp = it.groupValues[1] }
                }
                line.startsWith("processName=") -> procName = line.removePrefix("processName=").trim()
                line.startsWith("createTime=") -> createTime = line.removePrefix("createTime=").trim().split(" ").firstOrNull()
                line.startsWith("startRequested=") -> startRequested = line.removePrefix("startRequested=").trim().startsWith("true")
            }
        }
        flush()
    } catch (_: Throwable) { }

    return procs.map { (pid, mem, name) ->
        val memMb = if (pssKb.containsKey(pid)) (pssKb[pid]!! / 1024) else mem
        ProcGroup(pid, name, memMb, cpuMap[pid] ?: "0", svcByProc[name] ?: emptyList(), (oom[pid] ?: 0) >= 900)
    }
}

/** 优先 Shizuku(shell/root) 执行；遇权限类错误再回退 root su。 */
private fun runPrivileged(cmd: String): String {
    val a = try { Shell.exec(cmd) } catch (_: Throwable) { "" }
    val denied = a.contains("not permitted", true) || a.contains("denied", true) ||
            a.contains("Operation not allowed", true) || a.contains("错误(su)")
    return if (denied) {
        try { Shell.runSu(cmd) } catch (_: Throwable) { a }
    } else a
}

/** 把 dumpsys createTime 负时长（如 -1d2h55m6s803ms）换算成 [H:]MM:SS。 */
private fun fmtDur(dur: String): String {
    if (dur.isBlank()) return "00:00"
    val s = dur.removePrefix("-")
    val re = Regex("(\\d+)(ms|d|h|m|s)")
    var days = 0; var hours = 0; var mins = 0; var secs = 0
    for (m in re.findAll(s)) {
        val v = m.groupValues[1].toIntOrNull() ?: 0
        when (m.groupValues[2]) {
            "d" -> days = v
            "h" -> hours = v
            "m" -> mins = v
            "s" -> secs = v
        }
    }
    val total = days * 86400 + hours * 3600 + mins * 60 + secs
    val hh = total / 3600
    val mm = (total % 3600) / 60
    val ss = total % 60
    val mmss = String.format("%02d:%02d", mm, ss)
    return if (hh > 0) String.format("%d:%s", hh, mmss) else mmss
}
