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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Freeze
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Stats

/** 对齐官方 SmartFreezeSettingsActivity：智能冻结设置页（策略/显示提示/一键冻结快捷方式）。 */
@Composable
fun FreezeSettingsScreen(onBack: () -> Unit) {
    var method by remember { mutableStateOf(Freeze.method()) }
    var tip by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_FREEZE_TIP, true)) }
    var screenOff by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_FREEZE_SCREEN_OFF, false)) }
    var taskRemoved by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_FREEZE_TASK_REMOVED, false)) }
    var delayMin by remember { mutableStateOf(Prefs.getInt(Prefs.KEY_FREEZE_SCREEN_OFF_DELAY, 3)) }
    var showDelay by remember { mutableStateOf(false) }
    var hidePkg by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("智能冻结", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "针对智能冻结app，Thanox会在其结束运行或者任务被移除时将其冻结。\n" +
                "每次设备重新启动或者执行一键清理时，Thanox会做一次整理，将应用全部冻结。\n" +
                "你也可以选择启用下面的附加策略，或者使用情景模式的 pkg API 来触发冻结操作！",
            fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        SettingsGroup("通用") {
            SettingsNavRow("冻结方式", "当前：${Freeze.methodLabel()}", method) {
                method = if (method == Freeze.METHOD_SUSPEND) Freeze.METHOD_DISABLE else Freeze.METHOD_SUSPEND
                Freeze.setMethod(method)
                hint = "冻结方式 -> ${Freeze.methodLabel()}"
            }
            Text("PM suspend = 使用 Android 系统提供的挂起功能（桌面保留灰色图标、无法直接打开）；PM disable = 禁用应用（桌面图标消失）。",
                fontSize = 11.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
            DividerLine()
            SettingsSwitchRow("锁屏后整理", "灭屏后冻结列表中的全部应用", screenOff) { v ->
                screenOff = v; Prefs.putBool(Prefs.KEY_FREEZE_SCREEN_OFF, v); Stats.log("智能冻结 锁屏后整理 -> $v")
            }
            SettingsNavRow("锁屏后整理延时", if (delayMin <= 0) "立即" else "$delayMin 分钟", "") { showDelay = true }
            DividerLine()
            SettingsSwitchRow("显示提示", "冻结或解冻应用时显示 Toast 提示", tip) { v ->
                tip = v; Prefs.putBool(Prefs.KEY_FREEZE_TIP, v); Stats.log("智能冻结 显示提示 -> $v")
            }
        }

        SettingsGroup("策略") {
            SettingsSwitchRow("划卡冻结", "当你从最近任务移除应用时冻结该应用", taskRemoved) { v ->
                taskRemoved = v; Prefs.putBool(Prefs.KEY_FREEZE_TASK_REMOVED, v); Stats.log("智能冻结 划卡冻结 -> $v")
            }
            DividerLine()
            SettingsSwitchRow("自动开启\"活检解冻\"", "当某应用被加入智能冻结列表时，自动为该应用开启\"活检解冻\"（需 Xposed，本版不支持）", false, enabled = false) { }
            SettingsSwitchRow("活检解冻(DOL)", "检测到应用启动请求时自动解冻（需 system_server hook，本版不支持）", false, enabled = false) { }
            Text("「活检解冻」官方在 system_server 拦截启动请求并同步解冻，需 hook 系统启动链路，本版不做假开关，合计禁用。",
                fontSize = 11.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
            DividerLine()
            SettingsSwitchRow("不在桌面显示", "拦截该应用的包启用事件达到隐藏效果（需 Xposed，本版不支持）", hidePkg, enabled = false) { }
            Text("本版「不在桌面显示」需 Hook 包管理事件，暂不支持；开关禁用。",
                fontSize = 11.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        SettingsGroup("一键加速") {
            SettingsSwitchRow("冻结应用（一键加速时）", "一键清理时同时执行智能冻结，冻结其列表里的应用",
                Prefs.getBool(Prefs.KEY_FREEZE_BOOST, false)) { v ->
                Prefs.putBool(Prefs.KEY_FREEZE_BOOST, v); Stats.log("智能冻结 一键加速冻结应用 -> $v")
                hint = "一键加速·冻结应用 -> $v"
            }
        }

        SettingsGroup("整理") {
            SettingsNavRow("创建一键冻结快捷方式", "在桌面创建快捷方式（本版：尝试请求系统快捷方式）", "") {
                hint = "快捷方式：本版请在桌面添加 Thanox 的「一键冻结」入口（部分桌面不支持）"
            }
            SettingsNavRow("全部解冻并移除列表中的应用", "将智能冻结的应用全部解冻，并从智能冻结列表中移除", "") {
                Freeze.unfreezeAll()
                hint = "已全部解冻并移除列表"
            }
            SettingsNavRow("全部临时解冻列表中的应用", "将智能冻结列表中的应用全部临时解冻", "") {
                for (p in Prefs.freeze()) {
                    com.tomcat927.thanox.pro.core.Shell.exec("pm unsuspend --user 0 $p")
                    com.tomcat927.thanox.pro.core.Shell.exec("pm enable $p")
                }
                Stats.log("智能冻结 临时解冻全部")
                hint = "已临时解冻全部应用"
            }
        }

        if (hint.isNotBlank()) {
            Text(hint, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        Spacer(Modifier.padding(bottom = 24.dp))
    }

    if (showDelay) {
        val opts = listOf(0, 1, 2, 3, 5, 8)
        AlertDialog(
            onDismissRequest = { showDelay = false },
            title = { Text("锁屏后整理延时") },
            text = {
                Column {
                    opts.forEach { m ->
                        Text(if (m == 0) "立即" else "$m 分钟", fontSize = 15.sp,
                            modifier = Modifier.fillMaxWidth().clickable {
                                delayMin = m; Prefs.putInt(Prefs.KEY_FREEZE_SCREEN_OFF_DELAY, m)
                                Stats.log("智能冻结 锁屏后整理延时 -> $m 分钟"); showDelay = false
                            }.padding(vertical = 8.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDelay = false }) { Text("取消") } }
        )
    }
}

/** 对齐官方 OneKeyBoostSettingsActivity：仅「冻结应用」一个开关（一键清理时同时智能冻结）。 */
@Composable
fun OneKeyBoostSettingsScreen(onBack: () -> Unit) {
    var freezeOnBoost by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_FREEZE_BOOST, false)) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("一键加速", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SettingsSwitchRow("冻结应用", "一键清理时同时执行智能冻结，冻结其列表里的应用", freezeOnBoost) { v ->
                    freezeOnBoost = v; Prefs.putBool(Prefs.KEY_FREEZE_BOOST, v)
                    Stats.log("一键加速设置 冻结应用 -> $v")
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Text(title, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) { content() }
    }
}

@Composable
private fun SettingsSwitchRow(title: String, desc: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 15.sp, color = if (enabled) MaterialTheme.colorScheme.onSurface else Color(0xFFB6BCCB))
            if (desc.isNotBlank()) Text(desc, fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingsNavRow(title: String, desc: String, badge: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
            if (desc.isNotBlank()) Text(desc, fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
        if (badge.isNotBlank()) Text(badge, fontSize = 11.sp, color = Color(0xFF6B5B95),
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFEDE9F7)).padding(horizontal = 6.dp, vertical = 2.dp))
        Spacer(Modifier.width(6.dp))
        Text("›", fontSize = 18.sp, color = Color(0xFF9AA0B4))
    }
}

@Composable
private fun DividerLine() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(Color(0xFFEDEFF6)))
}
