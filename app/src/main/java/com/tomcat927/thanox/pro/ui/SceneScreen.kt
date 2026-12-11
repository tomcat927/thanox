package com.tomcat927.thanox.pro.ui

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
import com.tomcat927.thanox.pro.core.Stats

private fun triggerLabel(t: String, fg: String): String = when (t) {
    "screen_off" -> "灭屏"
    "charging" -> "充电"
    "foreground" -> "前台${if (fg.isBlank()) "" else "：$fg"}"
    else -> t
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
    var scenes by remember { mutableStateOf<List<Profile>>(emptyList()) }
    var master by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_SCENES_MASTER, true)) }
    var showAdd by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newTrigger by remember { mutableStateOf("screen_off") }

    fun reload() { scenes = Profiles.load() }
    androidx.compose.runtime.LaunchedEffect(Unit) { reload() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("情景模式", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { newName = "场景${scenes.size + 1}"; newTrigger = "screen_off"; showAdd = true }) { Text("＋", fontSize = 22.sp) }
        }

        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFDDE3F7))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("使用“情景模式”", fontSize = 16.sp, modifier = Modifier.weight(1f), color = Color(0xFF3A3F66))
                Switch(checked = master, onCheckedChange = { master = it; Prefs.putBool(Prefs.KEY_SCENES_MASTER, it) })
            }
        }

        if (scenes.isEmpty()) {
            Text("暂无情景。点右上「＋」新建：灭屏/充电时自动清理后台（白名单保留）。",
                fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(scenes, key = { it.id.ifBlank { it.name + it.trigger } }) { p ->
                Card(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Switch(checked = p.enabled, onCheckedChange = { v -> Profiles.update(p.copy(enabled = v)); reload() })
                        }
                        Text("👤 Thanox", fontSize = 11.sp, color = Color(0xFF9AA0B4))
                        Text("#v1", fontSize = 11.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(top = 2.dp))
                        Text(triggerLabel(p.trigger, p.foregroundPkg) + " 时，" + actionLabel(p.action, p.pkgs.size),
                            fontSize = 13.sp, color = Color(0xFF444A66), modifier = Modifier.padding(top = 8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { Profiles.remove(p.id); reload() }) { Text("🗑 移除", fontSize = 13.sp) }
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
                Column {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.size(8.dp))
                    Text("触发条件", fontSize = 12.sp, color = Color(0xFF9AA0B4))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                        TriggerChip("灭屏", newTrigger == "screen_off") { newTrigger = "screen_off" }
                        TriggerChip("充电", newTrigger == "charging") { newTrigger = "charging" }
                    }
                    Text("动作：清理全部后台（白名单保留）", fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newName.trim().ifBlank { "场景" }
                    Profiles.add(Profile(
                        id = "scene_" + System.currentTimeMillis(),
                        name = name, trigger = newTrigger, foregroundPkg = "",
                        action = "cleanall", pkgs = emptyList(), enabled = true
                    ))
                    Stats.log("情景模式 新建 $name ($newTrigger)")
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
            .background(if (active) Color(0xFF6B5B95) else Color(0xFFE3E6F2))
            .clickable { onClick() }.padding(horizontal = 16.dp, vertical = 8.dp)
    ) { Text(text, fontSize = 14.sp, color = if (active) Color.White else Color(0xFF3A3F66)) }
}
