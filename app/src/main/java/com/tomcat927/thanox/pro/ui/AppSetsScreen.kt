package com.tomcat927.thanox.pro.ui

import android.content.pm.ApplicationInfo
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.AppSet
import com.tomcat927.thanox.pro.core.AppSets
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Shell
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 应用集内置预设（只读，展示成员与计数）。 */
private data class PresetSet(val name: String, val pkgs: Set<String>, val desc: String = "")

@Composable
fun AppSetsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<AppSet>>(emptyList()) }
    var allApps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var expanded by remember { mutableStateOf<String?>(null) }
    var pickingFor by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    fun reload() { groups = AppSets.load() }
    LaunchedEffect(Unit) {
        reload()
        allApps = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
    }

    if (pickingFor != null) {
        AppPicker(group = pickingFor!!, onBack = { pickingFor = null; reload() })
        return
    }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "应用集", onBack = onBack, actions = {
            TextButton(onClick = { newName = ""; showCreate = true }) { Text("＋ 新建", fontSize = 14.sp, color = OxColors.primary) }
        })
        Text("把多个 App 分成一组，对整组一键：允许后台 / 加入任务清理名单 / 立即清理",
            fontSize = 12.sp, color = OxColors.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 6.dp))
        if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = OxColors.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))

        // 官方「应用集」内置预设集（全部/三方/系统/白名单/已冻结）：带「包含N个应用」+「预设」标签，可展开
        val allowSet = Prefs.allow().toSet()
        val freezeSet = Prefs.freeze().toSet()
        val presets = listOf(
            PresetSet("全部", allApps.map { it.pkg }.toSet(), "全部可启动应用"),
            PresetSet("三方", allApps.filter { !it.system }.map { it.pkg }.toSet(), "第三方应用"),
            PresetSet("系统", allApps.filter { it.system }.map { it.pkg }.toSet(), "系统应用"),
            PresetSet("白名单", allowSet, "后台运行白名单（免清理）"),
            PresetSet("已冻结", freezeSet, "智能冻结成员")
        )
        presets.forEach { p ->
            val open = expanded == "preset:${p.name}"
            Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp)) {
              OxCard(tonal = true) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(Modifier.fillMaxWidth().clickable { expanded = if (open) null else "preset:${p.name}" }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(p.name, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = OxColors.onSurface)
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(OxColors.primaryContainer).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                    Text("预设", fontSize = 11.sp, color = OxColors.onPrimaryContainer)
                                }
                            }
                            Text("包含${p.pkgs.size}个应用" + if (p.desc.isNotBlank()) " · ${p.desc}" else "", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                        }
                        Text(if (open) "▾" else "▸", fontSize = 16.sp, color = OxColors.onSurfaceVariant)
                    }
                    if (open) {
                        Spacer(Modifier.size(6.dp))
                        p.pkgs.take(50).forEach { pkg ->
                            Text(appLabel(ctx, pkg), fontSize = 14.sp, color = OxColors.onSurface, modifier = Modifier.padding(vertical = 4.dp))
                        }
                    }
                }
              }
            }
        }

        if (groups.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp)) {
                OxCard(tonal = true) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("暂无应用集", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = OxColors.onSurface)
                        Text("点右上「＋ 新建」创建分组，再「添加应用」。", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(groups, key = { it.name }) { g ->
                    val open = expanded == g.name
                    Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp)) {
                      OxCard(tonal = true) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(Modifier.fillMaxWidth().clickable { expanded = if (open) null else g.name },
                                verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(g.name, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = OxColors.onSurface)
                                    Text("${g.pkgs.size} 个应用", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                                }
                                Text(if (open) "▾" else "▸", fontSize = 16.sp, color = OxColors.onSurfaceVariant)
                            }
                            if (open) {
                                Spacer(Modifier.size(6.dp))
                                g.pkgs.toList().forEach { pkg ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(OxColors.surfaceContainer), contentAlignment = Alignment.Center) {
                                            val ic = remember(pkg) { loadAppIcon(ctx, pkg) }
                                            if (ic != null) Image(bitmap = ic, contentDescription = null, modifier = Modifier.size(28.dp))
                                            else Text(pkg.take(1), fontSize = 14.sp)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Text(appLabel(ctx, pkg), fontSize = 14.sp, color = OxColors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { AppSets.removeMember(g.name, pkg); reload() }) { Text("移除", fontSize = 13.sp, color = OxColors.primary) }
                                    }
                                }
                                Column(Modifier.padding(top = 6.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = { pickingFor = g.name }) { Text("添加应用", fontSize = 14.sp, color = OxColors.primary) }
                                        TextButton(onClick = {
                                            scope.launch {
                                                val pk = g.pkgs.toList()
                                                withContext(Dispatchers.IO) {
                                                    val s = Prefs.allow(); s.addAll(pk); Prefs.setAllow(s)
                                                    for (p in pk) {
                                                        AppOps.setOp(p, "RUN_IN_BACKGROUND", "allow")
                                                        AppOps.setOp(p, "RUN_ANY_IN_BACKGROUND", "allow")
                                                        AppOps.setOp(p, "WAKE_LOCK", "allow")
                                                        AppOps.setStandby(p, "active")
                                                    }
                                                }
                                                Stats.log("应用集[${g.name}] 允许后台 ${pk.size} 个"); status = "已允许后台 ${pk.size} 个"
                                            }
                                        }) { Text("允许后台", fontSize = 13.sp) }
                                        TextButton(onClick = {
                                            val t = Prefs.taskClean(); t.addAll(g.pkgs); Prefs.setTaskClean(t)
                                            Stats.log("应用集[${g.name}] 任务清理 ${g.pkgs.size} 个"); status = "已加入任务清理 ${g.pkgs.size} 个"
                                        }) { Text("任务清理", fontSize = 13.sp) }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) { AppOps.forceStop(g.pkgs.toList()) }
                                                Stats.log("应用集[${g.name}] 清理 ${g.pkgs.size} 个"); status = "已清理 ${g.pkgs.size} 个"
                                            }
                                        }) { Text("清理", fontSize = 13.sp) }
                                        TextButton(onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) { for (p in g.pkgs) com.tomcat927.thanox.pro.core.Freeze.freeze(p) }
                                                Stats.log("应用集[${g.name}] 冻结 ${g.pkgs.size} 个"); status = "已冻结 ${g.pkgs.size} 个"
                                            }
                                        }) { Text("冻结", fontSize = 14.sp, color = OxColors.primary) }
                                        TextButton(onClick = { AppSets.remove(g.name); expanded = null; reload() }) { Text("删除", fontSize = 14.sp, color = OxColors.error) }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) { applyXposedList("/data/system/thanox_x/autostart_block", g.pkgs) }
                                                Stats.log("应用集[${g.name}] 自启拦截 ${g.pkgs.size} 个"); status = "已加入自启拦截 ${g.pkgs.size} 个"
                                            }
                                        }) { Text("自启拦截", fontSize = 13.sp) }
                                        TextButton(onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) { applyXposedList("/data/system/thanox_x/wakelock_block", g.pkgs) }
                                                Stats.log("应用集[${g.name}] 唤醒锁拦截 ${g.pkgs.size} 个"); status = "已加入唤醒锁拦截 ${g.pkgs.size} 个"
                                            }
                                        }) { Text("唤醒锁拦截", fontSize = 13.sp) }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) { applyXposedList("/data/system/thanox_x/bg_restrict", g.pkgs) }
                                                Stats.log("应用集[${g.name}] 后台限制 ${g.pkgs.size} 个"); status = "已加入后台限制 ${g.pkgs.size} 个"
                                            }
                                        }) { Text("后台限制", fontSize = 13.sp) }
                                        TextButton(onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) { applyXposedList("/data/system/thanox_x/hide_apps", g.pkgs) }
                                                Stats.log("应用集[${g.name}] 隐藏 ${g.pkgs.size} 个"); status = "已加入隐藏 ${g.pkgs.size} 个"
                                            }
                                        }) { Text("隐藏", fontSize = 13.sp) }
                                    }
                                }
                            }
                        }
                      }
                    }
                }
                item { Spacer(Modifier.size(20.dp)) }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("新建应用集") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("名称") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val ok = AppSets.create(newName)
                    showCreate = false
                    if (ok) { reload(); status = "已创建「${newName.trim()}」" }
                    else status = "名称无效或已存在"
                }) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun AppPicker(group: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var members by remember { mutableStateOf<Set<String>>(emptySet()) }
    var typeFilter by remember { mutableStateOf("三方") }
    var sortBy by remember { mutableStateOf("默认") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
        members = AppSets.load().firstOrNull { it.name == group }?.pkgs?.toSet() ?: emptySet()
    }
    val shown = remember(apps, query, typeFilter, sortBy) {
        val f = apps.filter { a ->
            (query.isBlank() || a.label.contains(query, true) || a.pkg.contains(query, true)) &&
                when (typeFilter) { "系统" -> a.system; "全部" -> true; else -> !a.system }
        }
        when (sortBy) {
            "名称" -> f.sortedBy { it.label.lowercase() }
            "包名" -> f.sortedBy { it.pkg }
            else -> f
        }
    }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "「$group」选择应用", onBack = onBack, actions = {})
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("搜索") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 4.dp))
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DropChip("▽", typeFilter, listOf("三方", "系统", "全部")) { typeFilter = it }
            DropChip("≡", sortBy, listOf("默认", "名称", "包名")) { sortBy = it }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.pkg }) { a ->
                val checked = members.contains(a.pkg)
                Row(Modifier.fillMaxWidth().clickable {
                        if (checked) { AppSets.removeMember(group, a.pkg); members = members - a.pkg }
                        else { AppSets.addMember(group, a.pkg); members = members + a.pkg }
                    }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = checked, onCheckedChange = {
                        if (it) { AppSets.addMember(group, a.pkg); members = members + a.pkg }
                        else { AppSets.removeMember(group, a.pkg); members = members - a.pkg }
                    })
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(OxColors.surfaceContainer), contentAlignment = Alignment.Center) {
                        val ic = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
                        if (ic != null) Image(bitmap = ic, contentDescription = null, modifier = Modifier.size(30.dp))
                        else Text(a.label.take(1), fontSize = 15.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(a.label, fontSize = 16.sp, color = OxColors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private fun appLabel(ctx: android.content.Context, pkg: String): String {
    return try {
        val pm = ctx.packageManager
        val ai = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(ai).toString()
    } catch (_: Throwable) { pkg }
}

/** 把一组包名幂等地追加进 /data/system/thanox_x 下的某名单文件（root）。 */
private fun applyXposedList(file: String, pkgs: Collection<String>) {
    if (pkgs.isEmpty()) return
    val sb = StringBuilder("mkdir -p /data/system/thanox_x; touch ").append(file).append("; ")
    for (p in pkgs) {
        sb.append("grep -qxF '").append(p).append("' ").append(file).append(" || echo ").append(p).append(" >> ").append(file).append("; ")
    }
    sb.append("chmod 644 ").append(file)
    Shell.exec(sb.toString())
}

@Composable
private fun DropChip(prefix: String, current: String, options: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.clip(RoundedCornerShape(14.dp)).background(OxColors.surfaceContainer)
                .clickable { open = true }.padding(horizontal = 16.dp, vertical = 9.dp)
        ) { Text("$prefix $current", fontSize = 14.sp, color = OxColors.onSurface) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { onPick(o); open = false })
            }
        }
    }
}
