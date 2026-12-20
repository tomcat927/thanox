package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Profile
import com.tomcat927.thanox.pro.core.Profiles
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.ServiceControl
import com.tomcat927.thanox.pro.core.Stats
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun triggerLabel(t: String) = when (t) {
    "screen_off" -> "灭屏"
    "screen_on" -> "亮屏"
    "charging" -> "充电"
    "power_disconnected" -> "断电"
    "headset_plug" -> "耳机插入"
    "headset_unplug" -> "耳机拔出"
    "unlock" -> "解锁"
    "bluetooth_connected" -> "蓝牙连接"
    "bluetooth_disconnected" -> "蓝牙断开"
    "foreground" -> "前台App"
    else -> t
}

private fun actionLabel(a: String) = when (a) {
    "restrict" -> "压"
    "allow" -> "放"
    else -> "强停"
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp)
            Text(subtitle, fontSize = 12.sp, color = OxColors.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ChipBtn(label: String, active: Boolean, onClick: () -> Unit) {
    FilterChip(label, active, onClick)
}

@Composable
fun AutomationScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var serviceOn by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_SERVICE_ENABLED, false)) }
    var lockOn by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_LOCK_ENABLED, false)) }
    var delay by remember { mutableStateOf(Prefs.getInt(Prefs.KEY_LOCK_DELAY, 5)) }
    var swipeOn by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_SWIPE_ENABLED, false)) }
    var swipeScope by remember { mutableStateOf(Prefs.getStr(Prefs.KEY_SWIPE_SCOPE, "watch")) }
    var bootOn by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_BOOT_REPLAY, true)) }
    var keepFg by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_RUN_KEEP_FG, true)) }
    var keepNotif by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_RUN_KEEP_NOTIF, false)) }
    var keepRecent by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_RUN_KEEP_RECENT, false)) }
    var showNotif by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_RUN_SHOW_NOTIF, false)) }
    var keepAudio by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_RUN_KEEP_AUDIO, false)) }
    var profiles by remember { mutableStateOf(Profiles.load()) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var lockKillOn by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_LOCK_KILL_ENABLED, false)) }
    var lockKillSec by remember { mutableStateOf(Prefs.getInt(Prefs.KEY_LOCK_KILL_DELAY_SEC, 4)) }
    var lockKillSet by remember { mutableStateOf(Prefs.lockKill().toSet()) }
    var lockKillPick by remember { mutableStateOf(false) }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Profile?>(null) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
    }

    fun ensureService() {
        if (!serviceOn) {
            serviceOn = true
            ServiceControl.start(ctx)
        }
    }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "自动化", onBack = onBack, actions = {})
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp)) {
          OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                SwitchRow("后台守护服务", "锁屏清理 / 划卡即停 / 场景 需保持开启", serviceOn) { v ->
                    serviceOn = v
                    if (v) ServiceControl.start(ctx) else ServiceControl.stop(ctx)
                }
                SwitchRow("锁屏延时清理", "息屏后延迟清理后台（白名单 App 保留），亮屏则取消", lockOn) { v ->
                    lockOn = v
                    Prefs.putBool(Prefs.KEY_LOCK_ENABLED, v)
                    if (v) ensureService()
                }
                Text("锁屏后延迟：$delay 分钟", fontSize = 14.sp, color = OxColors.onSurface)
                Slider(
                    value = delay.toFloat(),
                    onValueChange = {
                        delay = it.toInt().coerceIn(1, 60)
                        Prefs.putInt(Prefs.KEY_LOCK_DELAY, delay)
                    },
                    valueRange = 1f..60f
                )
                SwitchRow("划卡即停", "从最近任务划掉即强停（可限名单或全局）", swipeOn) { v ->
                    swipeOn = v
                    Prefs.putBool(Prefs.KEY_SWIPE_ENABLED, v)
                    if (v) ensureService()
                }
                if (swipeOn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChipBtn("仅任务清理名单", swipeScope == "watch") {
                            swipeScope = "watch"
                            Prefs.putStr(Prefs.KEY_SWIPE_SCOPE, "watch")
                        }
                        ChipBtn("全部应用（白名单豁免）", swipeScope == "global") {
                            swipeScope = "global"
                            Prefs.putStr(Prefs.KEY_SWIPE_SCOPE, "global")
                        }
                    }
                    Text(
                        if (swipeScope == "global")
                            "全局：任何第三方 App 从最近任务划掉即强停；后台运行白名单 / 后台保护名单中的 App 保留。"
                        else "仅「任务清理」名单中的 App 从最近任务划掉即强停。",
                        fontSize = 12.sp,
                        color = OxColors.onSurfaceVariant
                    )
                }
                SwitchRow("开机自动重放", "开机后恢复白名单（允许后台）规则", bootOn) { v ->
                    bootOn = v
                    Prefs.putBool(Prefs.KEY_BOOT_REPLAY, v)
                }
            }
          }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp)) {
          OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("后台运行策略（一键加速/锁屏清理时保留）", fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = OxColors.onSurface, modifier = Modifier.padding(vertical = 6.dp))
                SwitchRow("不清理前台应用", "正在前台使用的应用保留", keepFg) { v -> keepFg = v; Prefs.putBool(Prefs.KEY_RUN_KEEP_FG, v) }
                SwitchRow("不清理有通知应用", "有未读通知的应用保留", keepNotif) { v -> keepNotif = v; Prefs.putBool(Prefs.KEY_RUN_KEEP_NOTIF, v) }
                SwitchRow("不清理最近任务里的应用", "最近任务列表内的应用保留", keepRecent) { v -> keepRecent = v; Prefs.putBool(Prefs.KEY_RUN_KEEP_RECENT, v) }
                SwitchRow("不清理音频", "正在播放音频的应用保留", keepAudio) { v -> keepAudio = v; Prefs.putBool(Prefs.KEY_RUN_KEEP_AUDIO, v) }
                SwitchRow("显示通知", "清理掉应用后显示一个通知", showNotif) { v -> showNotif = v; Prefs.putBool(Prefs.KEY_RUN_SHOW_NOTIF, v) }
            }
          }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp)) {
          OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                SwitchRow("锁屏后停止指定名单", "息屏 N 秒后停止(force-stop)名单内应用；再打开会正常重启；白名单/后台保护豁免", lockKillOn) { v ->
                    lockKillOn = v
                    Prefs.putBool(Prefs.KEY_LOCK_KILL_ENABLED, v)
                    if (v) ensureService()
                }
                if (lockKillOn) {
                    Text("锁屏后延时：$lockKillSec 秒", fontSize = 14.sp, color = OxColors.onSurface)
                    Slider(
                        value = lockKillSec.toFloat(),
                        onValueChange = { lockKillSec = it.toInt().coerceIn(1, 60); Prefs.putInt(Prefs.KEY_LOCK_KILL_DELAY_SEC, lockKillSec) },
                        valueRange = 1f..60f
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("名单：${lockKillSet.size} 个应用", fontSize = 14.sp, color = OxColors.onSurface, modifier = Modifier.weight(1f))
                        TextButton(onClick = { lockKillPick = true }) { Text("选择应用", fontSize = 14.sp, color = OxColors.primary) }
                    }
                }
            }
          }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp)) {
          OxCard(tonal = true) {
            Row(
                Modifier.fillMaxWidth().clickable {
                    scope.launch {
                        val n = withContext(Dispatchers.IO) { Rules.killAll() }
                        Stats.log("手动清理 $n 个")
                    }
                }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) { Text("立即清理后台", fontSize = 16.sp, color = OxColors.primary) }
          }
        }

        OxSectionHeader("场景")
        if (profiles.isEmpty()) {
            Text(
                "暂无场景。可添加：灭屏时清理某组 App、充电时放行、切到某 App 时压制等。",
                fontSize = 12.sp,
                color = OxColors.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 2.dp, end = 16.dp, bottom = 6.dp)
            )
        }
        profiles.forEach { p ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 3.dp)) {
              OxCard(tonal = true, onClick = { editing = p; editorOpen = true }) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontSize = 16.sp, color = OxColors.onSurface)
                        val extra = if (p.foregroundPkg.isNotBlank()) " · ${p.foregroundPkg}" else ""
                        Text(
                            "${triggerLabel(p.trigger)} · ${actionLabel(p.action)} · ${p.pkgs.size} 个 App$extra",
                            fontSize = 12.sp,
                            color = OxColors.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { Profiles.remove(p.id); profiles = Profiles.load() }) {
                        Text("删除", fontSize = 14.sp, color = OxColors.error)
                    }
                }
              }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp)) {
            TextButton(onClick = { editing = null; editorOpen = true }) { Text("添加场景", fontSize = 14.sp, color = OxColors.primary) }
        }
        Spacer(Modifier.height(24.dp))
        }
    }

    if (lockKillPick) {
        AppPicker(
            apps = apps,
            initial = lockKillSet,
            onDismiss = { lockKillPick = false },
            onConfirm = { sel -> lockKillSet = sel; Prefs.setLockKill(sel); lockKillPick = false }
        )
    }

    if (editorOpen) {
        ProfileEditor(
            initial = editing,
            apps = apps,
            onDismiss = { editorOpen = false },
            onSave = { p ->
                if (editing == null) Profiles.add(p) else Profiles.update(p)
                profiles = Profiles.load()
                editorOpen = false
            }
        )
    }
}

@Composable
private fun ProfileEditor(
    initial: Profile?,
    apps: List<AppEntry>,
    onDismiss: () -> Unit,
    onSave: (Profile) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var trigger by remember { mutableStateOf(initial?.trigger ?: "screen_off") }
    var action by remember { mutableStateOf(initial?.action ?: "cleanup") }
    var fgPkg by remember { mutableStateOf(initial?.foregroundPkg ?: "") }
    var selected by remember { mutableStateOf<Set<String>>(initial?.pkgs?.toSet() ?: emptySet()) }
    var pickerOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val nm = name.ifBlank { triggerLabel(trigger) + "-" + actionLabel(action) }
                onSave(
                    Profile(
                        id = initial?.id ?: System.currentTimeMillis().toString(),
                        name = nm,
                        trigger = trigger,
                        foregroundPkg = if (trigger == "foreground") fgPkg.trim() else "",
                        action = action,
                        pkgs = selected.toList()
                    )
                )
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        title = { Text(if (initial == null) "添加场景" else "编辑场景") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it },
                    label = { Text("场景名") }, singleLine = true
                )
                Text("触发条件", fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChipBtn("灭屏", trigger == "screen_off") { trigger = "screen_off" }
                    ChipBtn("充电", trigger == "charging") { trigger = "charging" }
                    ChipBtn("前台App", trigger == "foreground") { trigger = "foreground" }
                }
                if (trigger == "foreground") {
                    OutlinedTextField(
                        value = fgPkg, onValueChange = { fgPkg = it },
                        label = { Text("前台包名，如 com.tencent.mm") }, singleLine = true
                    )
                }
                Text("执行动作", fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChipBtn("压", action == "restrict") { action = "restrict" }
                    ChipBtn("放", action == "allow") { action = "allow" }
                    ChipBtn("强停", action == "cleanup") { action = "cleanup" }
                }
                Text("目标 App：已选 ${selected.size} 个", fontSize = 13.sp)
                TextButton(onClick = { pickerOpen = true }) {
                    Text("图形化选择 App", fontSize = 14.sp, color = OxColors.primary)
                }
            }
        }
    )

    if (pickerOpen) {
        AppPicker(
            apps = apps,
            initial = selected,
            onDismiss = { pickerOpen = false },
            onConfirm = { selected = it; pickerOpen = false }
        )
    }
}

@Composable
private fun AppPicker(
    apps: List<AppEntry>,
    initial: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit
) {
    var sel by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }
    val shown = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter {
            it.label.contains(query, true) || it.pkg.contains(query, true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = { onConfirm(sel) }) { Text("确定(${sel.size})") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        title = { Text("选择 App") },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text("搜索") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(shown, key = { it.pkg }) { a ->
                        val checked = sel.contains(a.pkg)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { sel = if (checked) sel - a.pkg else sel + a.pkg }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = checked, onCheckedChange = {
                                sel = if (it) sel + a.pkg else sel - a.pkg
                            })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(a.label, fontSize = 14.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text(a.pkg, fontSize = 11.sp,
                                    color = OxColors.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    )
}
