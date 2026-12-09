package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppsScreen(onBack: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(Prefs.restricted()) }
    var query by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("准备就绪") }
    var restrictedCount by remember { mutableStateOf(Prefs.restricted().size) }
    var detailPkg by remember { mutableStateOf<String?>(null) }
    var detailLabel by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val list = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
        apps = list
        status = "共 ${list.size} 个可启动应用"
    }

    if (detailPkg != null) {
        AppConfigScreen(detailPkg!!, detailLabel, onBack = { detailPkg = null; restrictedCount = Prefs.restricted().size })
        return
    }

    val shown = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter {
            it.label.contains(query, true) || it.pkg.contains(query, true)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("全部应用", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { searchMode = !searchMode }) { Text("🔍", fontSize = 18.sp) }
        }
        Text("已选 ${selected.size} · 压名单 $restrictedCount · $status", fontSize = 13.sp)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { selected = shown.map { it.pkg }.toSet() }) { Text("全选") }
            Button(onClick = { selected = emptySet() }) { Text("清空") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val sel = selected.toList()
                scope.launch {
                    status = "压制 ${sel.size} 个…"
                    withContext(Dispatchers.IO) { AppOps.restrict(sel) }
                    val r = Prefs.restricted(); r.addAll(sel); Prefs.setRestricted(r)
                    restrictedCount = r.size
                    Stats.log("压制 ${sel.size} 个并加入压名单")
                    status = "已压 ${sel.size} 个（加入压名单）"
                }
            }) { Text("压所选") }
            Button(onClick = {
                val sel = selected.toList()
                scope.launch {
                    status = "放行 ${sel.size} 个…"
                    withContext(Dispatchers.IO) { AppOps.allow(sel) }
                    val r = Prefs.restricted(); r.removeAll(sel.toSet()); Prefs.setRestricted(r)
                    restrictedCount = r.size
                    Stats.log("放行 ${sel.size} 个并移出压名单")
                    status = "已放行 ${sel.size} 个（移出压名单）"
                }
            }) { Text("放所选") }
            Button(onClick = {
                scope.launch {
                    val n = withContext(Dispatchers.IO) { Rules.killAll() }
                    Stats.log("手动清理 $n 个")
                    status = "已强停压名单 $n 个"
                }
            }) { Text("立即清理") }
        }

        if (searchMode) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("搜索应用名或包名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.pkg }) { a ->
                val checked = selected.contains(a.pkg)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { detailPkg = a.pkg; detailLabel = a.label }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = { c ->
                        selected = if (c) selected + a.pkg else selected - a.pkg
                    })
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFEDEFF6)),
                        contentAlignment = Alignment.Center
                    ) {
                        val icon = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
                        if (icon != null) Image(bitmap = icon, contentDescription = a.label, modifier = Modifier.size(30.dp))
                        else Text(a.label.take(1), fontSize = 15.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(a.label + if (a.system) "  [系统]" else "", fontSize = 15.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(a.pkg, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun AppDetail(pkg: String, label: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf("读取中…") }
    var bgIgn by remember { mutableStateOf(false) }
    var anyIgn by remember { mutableStateOf(false) }
    var wakeIgn by remember { mutableStateOf(false) }
    var standbyRestricted by remember { mutableStateOf(false) }
    var disabled by remember { mutableStateOf(false) }
    var suspended by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var confirmDisable by remember { mutableStateOf(false) }

    suspend fun refresh() {
        withContext(Dispatchers.IO) {
            state = AppOps.readState(pkg)
            bgIgn = AppOps.readOp(pkg, "RUN_IN_BACKGROUND").contains("ignore")
            anyIgn = AppOps.readOp(pkg, "RUN_ANY_IN_BACKGROUND").contains("ignore")
            wakeIgn = AppOps.readOp(pkg, "WAKE_LOCK").contains("ignore")
            val b = AppOps.readBucket(pkg)
            standbyRestricted = b.contains("restricted") || b.trim().contains("45")
            disabled = AppOps.isDisabled(pkg)
            suspended = AppOps.isSuspended(pkg)
        }
    }

    LaunchedEffect(pkg) { refresh() }

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← 返回") }
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEDEFF6)),
                contentAlignment = Alignment.Center
            ) {
                val ic = remember(pkg) { loadAppIcon(ctx, pkg) }
                if (ic != null) Image(bitmap = ic, contentDescription = label, modifier = Modifier.size(32.dp))
                else Text(label.take(1), fontSize = 16.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(label, fontSize = 18.sp)
                Text(pkg, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("当前状态（读回）", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(state, fontSize = 13.sp)

        Text("逐项控制", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SwitchRow("后台运行（忽略）", bgIgn) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "RUN_IN_BACKGROUND", if (v) "ignore" else "default") }
                status = "后台运行 = " + (if (v) "忽略" else "默认"); refresh()
            }
        }
        SwitchRow("后台任意（忽略）", anyIgn) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "RUN_ANY_IN_BACKGROUND", if (v) "ignore" else "default") }
                status = "后台任意 = " + (if (v) "忽略" else "默认"); refresh()
            }
        }
        SwitchRow("唤醒锁（忽略）", wakeIgn) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "WAKE_LOCK", if (v) "ignore" else "allow") }
                status = "唤醒锁 = " + (if (v) "忽略" else "允许"); refresh()
            }
        }
        SwitchRow("待机桶受限", standbyRestricted) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setStandby(pkg, if (v) "restricted" else "active") }
                status = "待机桶 = " + (if (v) "受限" else "active"); refresh()
            }
        }

        Text("快捷操作", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { AppOps.restrict(listOf(pkg)) }
                    val r = Prefs.restricted(); r.add(pkg); Prefs.setRestricted(r)
                    Stats.log("详情压 $pkg"); status = "已压（加入压名单）"; refresh()
                }
            }) { Text("压全部") }
            Button(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { AppOps.allow(listOf(pkg)) }
                    val r = Prefs.restricted(); r.remove(pkg); Prefs.setRestricted(r)
                    Stats.log("详情放 $pkg"); status = "已放行（移出压名单）"; refresh()
                }
            }) { Text("放全部") }
            Button(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { AppOps.forceStop(listOf(pkg)) }
                    Stats.log("详情强停 $pkg"); status = "已强停"; refresh()
                }
            }) { Text("强停") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val ok = AppOps.launch(ctx, pkg)
                status = if (ok) "已请求打开" else "打开失败"
            }) { Text("打开") }
            if (disabled) {
                Button(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { AppOps.enableApp(pkg) }
                        Stats.log("启用 $pkg"); status = "已启用"; refresh()
                    }
                }) { Text("启用应用") }
            } else {
                Button(onClick = { confirmDisable = true }) { Text("停用应用") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (suspended) {
                Button(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { AppOps.unsuspendApp(pkg) }
                        Stats.log("解冻 $pkg"); status = "已解冻"; refresh()
                    }
                }) { Text("解冻") }
            } else {
                Button(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { AppOps.suspendApp(pkg) }
                        Stats.log("冻结 $pkg"); status = "已冻结"; refresh()
                    }
                }) { Text("冻结") }
            }
            Text(if (suspended) "当前：已冻结" else "当前：正常", fontSize = 13.sp)
        }
        if (status.isNotBlank()) Text(status, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
        Text(
            "提示：压全部=后台运行/任意/唤醒锁 忽略 + 待机受限 + 强停；停用应用=pm disable-user（可在此启用）。",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (confirmDisable) {
        AlertDialog(
            onDismissRequest = { confirmDisable = false },
            title = { Text("停用应用？") },
            text = { Text("将执行 pm disable-user 停用 $pkg，可随时在此启用；系统关键应用已受保护。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisable = false
                    scope.launch {
                        withContext(Dispatchers.IO) { AppOps.disableApp(pkg) }
                        Stats.log("停用 $pkg"); status = "已请求停用"; refresh()
                    }
                }) { Text("停用") }
            },
            dismissButton = { TextButton(onClick = { confirmDisable = false }) { Text("取消") } }
        )
    }
}