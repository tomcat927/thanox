package com.tomcat927.thanox.pro.ui

import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Profile
import com.tomcat927.thanox.pro.core.Profiles
import com.tomcat927.thanox.pro.core.AppSets
import com.tomcat927.thanox.pro.core.SceneFacts
import com.tomcat927.thanox.pro.core.Stats
import androidx.compose.ui.platform.LocalContext

private fun triggerLabel(t: String, fg: String): String = when (t) {
    "screen_off" -> "灭屏"
    "screen_on" -> "亮屏"
    "charging" -> "充电"
    "power_disconnected" -> "断电"
    "headset_plug" -> "耳机插入"
    "headset_unplug" -> "耳机拔出"
    "unlock" -> "解锁"
    "bluetooth_connected" -> "蓝牙连接"
    "bluetooth_disconnected" -> "蓝牙断开"
    "foreground" -> "前台${if (fg.isBlank()) "" else "：$fg"}"
    else -> t
}

private fun condLabel(c: String): String = when (c) {
    "charging" -> "充电中"; "!charging" -> "未充电"; "screenOn" -> "亮屏"; "!screenOn" -> "灭屏"; else -> ""
}

private fun actLabel(a: String): String = when (a) {
    "cleanall" -> "清理后台"
    "allow_bg" -> "允许后台"
    "task_clean" -> "任务清理"
    "freeze" -> "冻结"
    "hide" -> "隐藏"
    "restrict" -> "压制"
    "bg_restrict" -> "后台限制"
    "autostart" -> "禁止自启"
    "applock" -> "应用锁"
    "wakelock" -> "唤醒锁拦截"
    "perm_notify" -> "权限提醒"
    "notif_wake" -> "通知亮屏"
    "protect" -> "后台保护"
    else -> a
}

private fun actionLabel(a: String, n: Int): String = when (a) {
    "restrict" -> "压制 $n 个应用"
    "allow" -> "放行 $n 个应用"
    "cleanall" -> "清理后台（白名单保留）"
    else -> "清理 $n 个应用"
}

/** Thanox 式「情景模式」：总开关 + 场景卡片(名称/作者/#v1/描述/开关/移除) + ＋新建。 */
@Composable
fun SceneScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var scenes by remember { mutableStateOf<List<Profile>>(emptyList()) }
    var master by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_SCENES_MASTER, true)) }
    var showAdd by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newTrigger by remember { mutableStateOf("screen_off") }
    var newSet by remember { mutableStateOf("") }
    var newFg by remember { mutableStateOf("") }
    var selActs by remember { mutableStateOf(setOf("cleanall")) }
    var newCond by remember { mutableStateOf("") }
    var newPkgs by remember { mutableStateOf("") }
    var testMsg by remember { mutableStateOf("") }
    var showScript by remember { mutableStateOf(false) }
    var showJson by remember { mutableStateOf(false) }

    fun reload() { scenes = Profiles.load() }
    androidx.compose.runtime.LaunchedEffect(Unit) { reload() }

    if (showScript) {
        SceneScriptScreen(onBack = { showScript = false })
        return
    }
    if (showJson) {
        SceneJsonScreen(onBack = { showJson = false })
        return
    }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "情景模式", onBack = onBack, actions = {
            TextButton(onClick = { showScript = true }) { Text("脚本", fontSize = 14.sp, color = OxColors.primary) }
            TextButton(onClick = { showJson = true }) { Text("JSON", fontSize = 14.sp, color = OxColors.primary) }
            TextButton(onClick = { newName = "场景${scenes.size + 1}"; newTrigger = "screen_off"; newSet = ""; newFg = ""; selActs = setOf("cleanall"); newCond = ""; newPkgs = ""; showAdd = true }) {
                Text("＋ 新建", fontSize = 14.sp, color = OxColors.primary)
            }
            Box {
                TextButton(onClick = { menuOpen = true }) { Text("⋮", fontSize = 22.sp, color = OxColors.onSurfaceVariant) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("全部启用") }, onClick = {
                        scenes.forEach { Profiles.update(it.copy(enabled = true)) }; reload(); Stats.log("情景模式 全部启用"); menuOpen = false
                    })
                    DropdownMenuItem(text = { Text("全部停用") }, onClick = {
                        scenes.forEach { Profiles.update(it.copy(enabled = false)) }; reload(); Stats.log("情景模式 全部停用"); menuOpen = false
                    })
                }
            }
        })

        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            OxSwitchBar(title = "使用“情景模式”", isChecked = master, onCheckChange = { it -> master = it; Prefs.putBool(Prefs.KEY_SCENES_MASTER, it) })
        }

        if (scenes.isEmpty()) {
            Text("暂无情景。点右上「＋ 新建」新建：灭屏/充电时自动清理后台（白名单保留）。",
                fontSize = 12.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp))
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(scenes, key = { it.id.ifBlank { it.name + it.trigger } }) { p ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 6.dp)) {
                  OxCard {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = OxColors.onSurface, modifier = Modifier.weight(1f))
                            Switch(checked = p.enabled, onCheckedChange = { v -> Profiles.update(p.copy(enabled = v)); reload() })
                        }
                        Text("Thanox", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                        Text("v1", fontSize = 12.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                        val actText = (if (p.actions.isNotEmpty()) p.actions else listOf(p.action)).joinToString(" + ") { actLabel(it) }
                        Text(triggerLabel(p.trigger, p.foregroundPkg) + " → " + actText + (if (p.pkgs.isNotEmpty()) " · ${p.pkgs.size} 个应用" else "") + (if (p.condition.isNotBlank()) " · 条件:${condLabel(p.condition)}" else ""),
                            fontSize = 13.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { Profiles.remove(p.id); reload() }) { Text("移除", fontSize = 13.sp, color = OxColors.primary) }
                        }
                    }
                  }
                }
            }
            item { Spacer(Modifier.size(20.dp)) }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("新建情景") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.size(8.dp))
                    Text("触发条件", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("灭屏", newTrigger == "screen_off") { newTrigger = "screen_off" }
                        TriggerChip("亮屏", newTrigger == "screen_on") { newTrigger = "screen_on" }
                        TriggerChip("解锁", newTrigger == "unlock") { newTrigger = "unlock" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("充电", newTrigger == "charging") { newTrigger = "charging" }
                        TriggerChip("断电", newTrigger == "power_disconnected") { newTrigger = "power_disconnected" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("耳机插入", newTrigger == "headset_plug") { newTrigger = "headset_plug" }
                        TriggerChip("耳机拔出", newTrigger == "headset_unplug") { newTrigger = "headset_unplug" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("蓝牙连接", newTrigger == "bluetooth_connected") { newTrigger = "bluetooth_connected" }
                        TriggerChip("蓝牙断开", newTrigger == "bluetooth_disconnected") { newTrigger = "bluetooth_disconnected" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("前台App", newTrigger == "foreground") { newTrigger = "foreground" }
                    }
                    if (newTrigger == "foreground") {
                        OutlinedTextField(value = newFg, onValueChange = { newFg = it },
                            label = { Text("前台包名，如 com.tencent.mm") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                    }
                    Spacer(Modifier.size(8.dp))
                    Text("附加条件（可选，满足才执行）", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("无", newCond == "") { newCond = "" }
                        TriggerChip("充电中", newCond == "charging") { newCond = "charging" }
                        TriggerChip("未充电", newCond == "!charging") { newCond = "!charging" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("亮屏", newCond == "screenOn") { newCond = "screenOn" }
                        TriggerChip("灭屏", newCond == "!screenOn") { newCond = "!screenOn" }
                    }
                    OutlinedTextField(value = newCond, onValueChange = { newCond = it; testMsg = "" },
                        label = { Text("条件表达式（可空；支持 && || !）", fontSize = 11.sp) },
                        placeholder = { Text("如 charging && screenOn / mobileData / headset / screenLocked", fontSize = 11.sp) },
                        singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("移动数据", newCond == "mobileData") { newCond = "mobileData"; testMsg = "" }
                        TriggerChip("耳机", newCond == "headset") { newCond = "headset"; testMsg = "" }
                        TriggerChip("锁屏", newCond == "screenLocked") { newCond = "screenLocked"; testMsg = "" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("飞行", newCond == "airplane") { newCond = "airplane"; testMsg = "" }
                        TriggerChip("WiFi", newCond == "wifi") { newCond = "wifi"; testMsg = "" }
                        TriggerChip("省电", newCond == "powerSave") { newCond = "powerSave"; testMsg = "" }
                        TriggerChip("旋转", newCond == "autoRotate") { newCond = "autoRotate"; testMsg = "" }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        TextButton(onClick = { testMsg = if (SceneFacts.eval(ctx, newCond)) "✅ 当前满足" else "❌ 当前不满足" }) { Text("测试当前条件", fontSize = 13.sp) }
                        if (testMsg.isNotBlank()) Text(testMsg, fontSize = 12.sp, color = OxColors.primary, modifier = Modifier.padding(start = 8.dp))
                    }
                    Spacer(Modifier.size(8.dp))
                    Text("目标应用集（可空：仅清理后台）", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                    val sets = remember(showAdd) { AppSets.load() }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("无", newSet == "") { newSet = "" }
                        sets.take(3).forEach { s -> TriggerChip(s.name, newSet == s.name) { newSet = s.name } }
                    }
                    OutlinedTextField(value = newPkgs, onValueChange = { newPkgs = it },
                        label = { Text("或输入目标包名（逗号分隔，优先于应用集）", fontSize = 11.sp) },
                        placeholder = { Text("如 com.tencent.mm,com.tencent.mobileqq", fontSize = 11.sp) },
                        singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("动作（可多选）", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("清理后台", "cleanall" in selActs) { selActs = if ("cleanall" in selActs) selActs - "cleanall" else selActs + "cleanall" }
                        TriggerChip("允许后台", "allow_bg" in selActs) { selActs = if ("allow_bg" in selActs) selActs - "allow_bg" else selActs + "allow_bg" }
                        TriggerChip("任务清理", "task_clean" in selActs) { selActs = if ("task_clean" in selActs) selActs - "task_clean" else selActs + "task_clean" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("冻结", "freeze" in selActs) { selActs = if ("freeze" in selActs) selActs - "freeze" else selActs + "freeze" }
                        TriggerChip("隐藏", "hide" in selActs) { selActs = if ("hide" in selActs) selActs - "hide" else selActs + "hide" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("后台限制", "bg_restrict" in selActs) { selActs = if ("bg_restrict" in selActs) selActs - "bg_restrict" else selActs + "bg_restrict" }
                        TriggerChip("禁止自启", "autostart" in selActs) { selActs = if ("autostart" in selActs) selActs - "autostart" else selActs + "autostart" }
                        TriggerChip("应用锁", "applock" in selActs) { selActs = if ("applock" in selActs) selActs - "applock" else selActs + "applock" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("唤醒锁拦截", "wakelock" in selActs) { selActs = if ("wakelock" in selActs) selActs - "wakelock" else selActs + "wakelock" }
                        TriggerChip("权限提醒", "perm_notify" in selActs) { selActs = if ("perm_notify" in selActs) selActs - "perm_notify" else selActs + "perm_notify" }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("通知亮屏", "notif_wake" in selActs) { selActs = if ("notif_wake" in selActs) selActs - "notif_wake" else selActs + "notif_wake" }
                        TriggerChip("后台保护", "protect" in selActs) { selActs = if ("protect" in selActs) selActs - "protect" else selActs + "protect" }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newName.trim().ifBlank { "场景" }
                    val manual = newPkgs.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    val pkgs = if (manual.isNotEmpty()) manual
                        else if (newSet.isBlank()) emptyList()
                        else (AppSets.load().firstOrNull { it.name == newSet }?.pkgs?.toList() ?: emptyList())
                    val acts = selActs.toList().ifEmpty { listOf("cleanall") }
                    Profiles.add(Profile(
                        id = "scene_" + System.currentTimeMillis(),
                        name = name, trigger = newTrigger, foregroundPkg = if (newTrigger == "foreground") newFg.trim() else "",
                        action = acts.first(), pkgs = pkgs, actions = acts, condition = newCond, enabled = true
                    ))
                    Stats.log("情景模式 新建 $name ($newTrigger) 动作=$acts 目标=${pkgs.size}")
                    showAdd = false; reload()
                }) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun TriggerChip(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (active) OxColors.primary else OxColors.surfaceContainer)
            .clickable { onClick() }.padding(horizontal = 16.dp, vertical = 8.dp)
    ) { Text(text, fontSize = 14.sp, color = if (active) Color.White else OxColors.onSurface) }
}
