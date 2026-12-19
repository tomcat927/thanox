package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.WakeLocks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 唤醒锁拦截（对齐官方 WakeLockBlockerScreen）：
 * 总开关 + 实验性警告 + 「只看持有中」筛选 + 按应用可展开的 tag 列表 + 逐条勾选 + 展开后批量全选/全放行。
 * 名单 /data/system/thanox/wakelock_block（`pkg#tag` 精确拦截，单写 `pkg` 整包拦截）。
 */
@Composable
fun WakeLockScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(true) }
    var heldOnly by remember { mutableStateOf(false) }
    var typeFilter by remember { mutableStateOf("三方") }
    var query by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(false) }
    var groups by remember { mutableStateOf<List<WakeLocks.Group>>(emptyList()) }
    var blockedPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var blockedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var expanded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }

    suspend fun reload() {
        loading = true
        val g = withContext(Dispatchers.IO) { WakeLocks.groups(ctx, heldOnly, "", typeFilter) }
        groups = g
        blockedPkgs = withContext(Dispatchers.IO) {
            WakeLocks.blockLines().filter { !it.contains("#") }.map { it.substringBefore("-") }.toSet()
        }
        blockedTags = withContext(Dispatchers.IO) { WakeLocks.blockLines().filter { it.contains("#") }.toSet() }
        loading = false
    }

    LaunchedEffect(heldOnly, typeFilter) {
        enabled = withContext(Dispatchers.IO) { WakeLocks.isEnabled() }
        reload()
    }

    val shown = remember(groups, query) {
        if (query.isBlank()) groups else groups.filter { g ->
            g.label.contains(query, true) || g.pkg.contains(query, true) ||
                g.items.any { it.tag.contains(query, true) }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (searchMode) { searchMode = false; query = "" } else onBack() }) { Text("←", fontSize = 22.sp) }
            if (searchMode) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("搜索应用或唤醒锁") }, singleLine = true,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                )
                TextButton(onClick = { query = "" }) { Text("✕", fontSize = 18.sp) }
            } else {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { scope.launch { reload() }; status = "已刷新" }) { Text("刷新", fontSize = 14.sp) }
                TextButton(onClick = { searchMode = true }) { Text("🔍", fontSize = 18.sp) }
            }
        }
        if (!searchMode) {
            Text("唤醒锁拦截", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        // 总开关（官方 SwitchBar）
        Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("使用“唤醒锁拦截”", fontSize = 16.sp, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface)
                Switch(checked = enabled, onCheckedChange = { v ->
                    enabled = v
                    scope.launch {
                        withContext(Dispatchers.IO) { WakeLocks.setEnabled(v) }
                        status = "唤醒锁拦截 -> ${if (v) "开启" else "关闭"}"
                    }
                })
            }
        }

        // 实验性警告（官方 ExperimentalFeatureWarningMessage）
        Text(
            "⚠ 实验性功能：拦截唤醒锁可能导致应用行为异常、消息延迟或通知丢失。\n" +
                "仅建议拦截你确认会异常耗电的应用；某应用异常时请及时放行其唤醒锁。",
            fontSize = 12.sp, color = Color(0xFFB7791F),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp)).background(Color(0xFFFFF6E0)).padding(12.dp)
        )

        // 筛选行（对齐官方：应用集下拉 + 「只看持有中」按钮）
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            var typeOpen by remember { mutableStateOf(false) }
            Box {
                Text("▽ $typeFilter", fontSize = 13.sp, color = Color(0xFF3A3F66),
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFE3E6F2))
                        .clickable { typeOpen = true }.padding(horizontal = 14.dp, vertical = 7.dp))
                DropdownMenu(expanded = typeOpen, onDismissRequest = { typeOpen = false }) {
                    listOf("三方", "系统", "全部").forEach { o ->
                        DropdownMenuItem(text = { Text(o) }, onClick = { typeFilter = o; typeOpen = false })
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            TextButton(onClick = {
                heldOnly = !heldOnly
                status = if (heldOnly) "只看持有中" else "显示全部已见唤醒锁"
            }, modifier = Modifier.clip(RoundedCornerShape(20.dp))
                .background(if (heldOnly) MaterialTheme.colorScheme.secondaryContainer else Color(0xFFEDEFF6))) {
                if (heldOnly) Text("✓ ", fontSize = 13.sp)
                Text("只看持有中", fontSize = 13.sp)
            }
            Spacer(Modifier.weight(1f))
            Text("${shown.size} 应用 / ${shown.sumOf { it.items.size }} 锁",
                fontSize = 12.sp, color = Color(0xFF9AA0B4))
        }
        if (status.isNotBlank()) {
            Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        if (loading) {
            Text("读取中…", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(16.dp))
        } else if (shown.isEmpty()) {
            Text(
                if (heldOnly) "当前没有持有中的唤醒锁（可关闭「只看持有中」查看历史记录）"
                else "暂无记录：唤醒锁数据来自 dumpsys power / batterystats，需等待应用获取过唤醒锁",
                fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(16.dp)
            )
        }

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.pkg }) { g ->
                val isOpen = expanded.contains(g.pkg)
                val pkgBlocked = blockedPkgs.contains(g.pkg)
                val allBlocked = pkgBlocked || g.items.all { blockedTags.contains("${g.pkg}#${it.tag}") }
                val anyBlocked = pkgBlocked || g.items.any { blockedTags.contains("${g.pkg}#${it.tag}") }

                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth()) {
                            // 应用行
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    scope.launch {
                                        expanded = if (isOpen) expanded - g.pkg else expanded + g.pkg
                                    }
                                }.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEDEFF6)), contentAlignment = Alignment.Center) {
                                    val icon = remember(g.pkg) { loadAppIcon(ctx, g.pkg) }
                                    if (icon != null) Image(bitmap = icon, contentDescription = g.label, modifier = Modifier.size(30.dp))
                                    else Text(g.label.take(1), fontSize = 15.sp)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(g.label, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${g.items.size}个唤醒锁" + if (g.hasHeld) " · 持有中" else "",
                                        fontSize = 12.sp, color = if (g.hasHeld) Color(0xFF2E7D32) else Color(0xFF9AA0B4))
                                }
                                if (anyBlocked) Text("🛑", fontSize = 15.sp)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isOpen) "▾" else "▸", fontSize = 15.sp, color = Color(0xFF9AA0B4))
                            }
                            // 展开内容
                            if (isOpen) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        scope.launch {
                                            val desired = !allBlocked
                                            withContext(Dispatchers.IO) { WakeLocks.setBlockAll(g.pkg, desired) }
                                            reload()
                                            status = if (desired) "已拦截「${g.label}」全部唤醒锁" else "已放行「${g.label}」全部唤醒锁"
                                        }
                                    }) { Text(if (allBlocked) "全部放行" else "全部拦截", fontSize = 13.sp) }
                                    Spacer(Modifier.weight(1f))
                                    if (pkgBlocked) Text("整包拦截中", fontSize = 12.sp, color = Color(0xFFC2185B))
                                }
                                for (wl in g.items) {
                                    val key = "${g.pkg}#${wl.tag}"
                                    val checked = pkgBlocked || blockedTags.contains(key)
                                    Row(
                                        Modifier.fillMaxWidth().clickable {
                                            if (pkgBlocked) {
                                                status = "该应用已整包拦截，先「全部放行」再单独选择 tag"
                                            } else {
                                                scope.launch {
                                                    withContext(Dispatchers.IO) { WakeLocks.setBlock(g.pkg, wl.tag, !checked) }
                                                    reload()
                                                    status = "${if (!checked) "拦截" else "放行"}：${wl.tag}"
                                                }
                                            }
                                        }.padding(start = 8.dp, end = 14.dp, top = 2.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(checked = checked, enabled = !pkgBlocked,
                                            colors = CheckboxDefaults.colors(), onCheckedChange = { v ->
                                                scope.launch {
                                                    withContext(Dispatchers.IO) { WakeLocks.setBlock(g.pkg, wl.tag, v) }
                                                    reload()
                                                    status = "${if (v) "拦截" else "放行"}：${wl.tag}"
                                                }
                                            })
                                        Text(if (checked) "🛑" else "📄", fontSize = 13.sp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(wl.tag, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f))
                                        if (wl.held) Text("持有中", fontSize = 10.sp, color = Color(0xFF2E7D32),
                                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFFE1F2E3))
                                                .padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
