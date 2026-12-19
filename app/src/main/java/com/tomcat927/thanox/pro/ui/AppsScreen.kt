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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Thanox 式「查看全部应用」浏览列表：
 *   ← / 🔍  ·  标题「查看全部应用」  ·  [▽ 三方] [≡ 默认] 筛选  ·  应用图标列表（点进详情）  ·  右下「应用集」FAB
 */
@Composable
fun AppsScreen(onBack: () -> Unit = {}) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(false) }
    var typeFilter by remember { mutableStateOf("三方") }
    var sortBy by remember { mutableStateOf("默认") }
    var detailPkg by remember { mutableStateOf<String?>(null) }
    var detailLabel by remember { mutableStateOf("") }
    var showSets by remember { mutableStateOf(false) }
    var showFreeze by remember { mutableStateOf(false) }
    var showFreezeSettings by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(searchMode) {
        if (searchMode) { focusRequester.requestFocus(); keyboard?.show() }
    }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
    }

    if (showSets) {
        AppSetsScreen(onBack = { showSets = false })
        return
    }

    if (showFreeze) {
        AppToggleScreen("智能冻结", "freeze", onBack = { showFreeze = false }, onOpenSettings = { showFreeze = false; showFreezeSettings = true })
        return
    }
    if (showFreezeSettings) {
        FreezeSettingsScreen(onBack = { showFreezeSettings = false })
        return
    }

    if (detailPkg != null) {
        AppConfigScreen(detailPkg!!, detailLabel, onBack = { detailPkg = null })
        return
    }

    val shown = remember(apps, query, typeFilter, sortBy) {
        val filtered = apps.filter { a ->
            val hitQ = query.isBlank() || a.label.contains(query, true) || a.pkg.contains(query, true)
            val hitT = when (typeFilter) {
                "系统" -> a.system
                "全部" -> true
                else -> !a.system
            }
            hitQ && hitT
        }
        when (sortBy) {
            "名称" -> filtered.sortedBy { it.label.lowercase() }
            "包名" -> filtered.sortedBy { it.pkg }
            else -> filtered
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 12.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (searchMode) { searchMode = false; query = "" } else onBack() }) { Text("←", fontSize = 22.sp) }
                if (searchMode) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it },
                        placeholder = { Text("搜索应用") }, singleLine = true,
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp).focusRequester(focusRequester)
                    )
                    TextButton(onClick = { query = "" }) { Text("✕", fontSize = 18.sp) }
                } else {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { searchMode = true }) { Text("🔍", fontSize = 18.sp) }
                }
            }
            if (!searchMode) {
                Text("查看全部应用", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DropChip("▽", typeFilter, listOf("三方", "系统", "全部")) { typeFilter = it }
                DropChip("≡", sortBy, listOf("默认", "名称", "包名")) { sortBy = it }
            }

            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(shown, key = { it.pkg }) { a ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { detailPkg = a.pkg; detailLabel = a.label }
                            .padding(horizontal = 6.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFEDEFF6)),
                            contentAlignment = Alignment.Center) {
                            val icon = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
                            if (icon != null) Image(bitmap = icon, contentDescription = a.label, modifier = Modifier.size(40.dp))
                            else Text(a.label.take(1), fontSize = 17.sp)
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.label + if (a.system) "  [系统]" else "", fontSize = 16.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val showPkg = Prefs.getBool("app_list_show_pkg", false)
                            val showVer = Prefs.getBool("app_list_show_version", false)
                            if (showPkg) Text(a.pkg, fontSize = 11.sp, color = Color(0xFF9AA0B4),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (showVer) {
                                val ver = remember(a.pkg) {
                                    try { ctx.packageManager.getPackageInfo(a.pkg, 0).versionName ?: "" } catch (_: Throwable) { "" }
                                }
                                if (ver.isNotBlank()) Text("版本 $ver", fontSize = 11.sp, color = Color(0xFF9AA0B4))
                            }
                        }
                    }
                }
                item { Spacer(Modifier.size(90.dp)) }
            }
        }

        // 右下 FAB：仅「应用集」(对齐官方 查看全部应用 单 FAB；官方无冻结 FAB)
        Column(
            Modifier.align(Alignment.BottomEnd).padding(20.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFFDDE3F5))
                    .clickable { showSets = true }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) { Text("应用集", fontSize = 14.sp, color = Color(0xFF3A3F66)) }
        }
    }
}

@Composable
private fun DropChip(prefix: String, current: String, options: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFE3E6F2))
                .clickable { open = true }.padding(horizontal = 16.dp, vertical = 9.dp)
        ) { Text("$prefix $current  ▾", fontSize = 14.sp, color = Color(0xFF3A3F66)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { onPick(o); open = false })
            }
        }
    }
}
