package com.tomcat927.thanox.pro.ui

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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun triggerLabel(t: String) = when (t) {
    "screen_off" -> "灭屏"
    "charging" -> "充电"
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
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ChipBtn(label: String, active: Boolean, onClick: () -> Unit) {
    if (active) Button(onClick = onClick) { Text(label) }
    else OutlinedButton(onClick = onClick) { Text(label) }
}

@Composable
fun AutomationScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var serviceOn by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_SERVICE_ENABLED, false)) }
    var lockOn by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_LOCK_ENABLED, false)) }
    var delay by remember { mutableStateOf(Prefs.getInt(Prefs.KEY_LOCK_DELAY, 5)) }
    var swipeOn by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_SWIPE_ENABLED, false)) }
    var bootOn by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_BOOT_REPLAY, true)) }
    var profiles by remember { mutableStateOf(Profiles.load()) }
    var showDialog by remember { mutableStateOf(false) }

    fun ensureService() {
        if (!serviceOn) {
            serviceOn = true
            ServiceControl.start(ctx)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("自动化", style = MaterialTheme.typography.titleMedium)

        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                SwitchRow("后台守护服务", "锁屏清理 / 划卡即停 / 场景 需保持开启", serviceOn) { v ->
                    serviceOn = v
                    if (v) ServiceControl.start(ctx) else ServiceControl.stop(ctx)
                }
                SwitchRow("锁屏延时清理", "息屏后延迟强停压名单，亮屏则取消", lockOn) { v ->
                    lockOn = v
                    Prefs.putBool(Prefs.KEY_LOCK_ENABLED, v)
                    if (v) ensureService()
                }
                Text("锁屏后延迟：$delay 分钟", fontSize = 14.sp)
                Slider(
                    value = delay.toFloat(),
                    onValueChange = {
                        delay = it.toInt().coerceIn(1, 60)
                        Prefs.putInt(Prefs.KEY_LOCK_DELAY, delay)
                    },
                    valueRange = 1f..60f
                )
                SwitchRow("划卡即停（压名单）", "压名单 App 从最近任务划掉即强停", swipeOn) { v ->
                    swipeOn = v
                    Prefs.putBool(Prefs.KEY_SWIPE_ENABLED, v)
                    if (v) ensureService()
                }
                SwitchRow("开机自动重放", "开机后恢复压名单规则", bootOn) { v ->
                    bootOn = v
                    Prefs.putBool(Prefs.KEY_BOOT_REPLAY, v)
                }
            }
        }

        Button(
            onClick = {
                scope.launch {
                    val n = withContext(Dispatchers.IO) { Rules.killAll() }
                    Stats.log("手动清理 $n 个")
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("立即清理压名单") }

        Text("场景 Profiles", style = MaterialTheme.typography.titleSmall)
        if (profiles.isEmpty()) {
            Text(
                "暂无场景。可添加：灭屏时清理某组 App、充电时放行、切到某 App 时压制等。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        profiles.forEach { p ->
            Card {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, fontSize = 15.sp)
                        val extra = if (p.foregroundPkg.isNotBlank()) " · ${p.foregroundPkg}" else ""
                        Text(
                            "${triggerLabel(p.trigger)} · ${actionLabel(p.action)} · ${p.pkgs.size} 个 App$extra",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { Profiles.remove(p.id); profiles = Profiles.load() }) {
                        Text("删除")
                    }
                }
            }
        }
        Button(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("添加场景") }
        Spacer(Modifier.height(4.dp))
    }

    if (showDialog) {
        ProfileDialog(
            onDismiss = { showDialog = false },
            onSave = { p -> Profiles.add(p); profiles = Profiles.load(); showDialog = false }
        )
    }
}

@Composable
private fun ProfileDialog(onDismiss: () -> Unit, onSave: (Profile) -> Unit) {
    var name by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("screen_off") }
    var action by remember { mutableStateOf("cleanup") }
    var fgPkg by remember { mutableStateOf("") }
    var pkgsText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val pkgs = pkgsText.split('\n', ',', '，', ' ')
                    .map { it.trim() }.filter { it.isNotBlank() }.distinct()
                val nm = name.ifBlank { triggerLabel(trigger) + "-" + actionLabel(action) }
                onSave(
                    Profile(
                        id = System.currentTimeMillis().toString(),
                        name = nm,
                        trigger = trigger,
                        foregroundPkg = if (trigger == "foreground") fgPkg.trim() else "",
                        action = action,
                        pkgs = pkgs
                    )
                )
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        title = { Text("添加场景") },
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
                OutlinedTextField(
                    value = pkgsText, onValueChange = { pkgsText = it },
                    label = { Text("目标包名（每行一个）") }, minLines = 3
                )
            }
        }
    )
}
