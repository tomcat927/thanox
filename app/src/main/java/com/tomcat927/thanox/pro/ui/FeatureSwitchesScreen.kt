package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Stats

/** 设置 · 功能开关（子页）：集中管理各项功能开关。可实现的用真开关，其余如实禁用+标注。 */
@Composable
fun FeatureSwitchesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var eco by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_ECO_SAVER, false)) }

    Column(Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("功能开关", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
        }
        Text("集中管理各项功能开关（可实现项为真开关；需 Xposed/模板的如实禁用）。",
            fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(vertical = 6.dp))

        FsSwitch("尽力省电", "暂停后台启动记录、权限访问记录、隐匿记录，以尽可能节省系统资源和电量", eco) { v ->
            eco = v; Prefs.putBool(Prefs.KEY_ECO_SAVER, v); if (!v) Stats.log("尽力省电已关闭")
        }
        FsSwitch("应用稳定性维护", "防止因禁用/干扰应用组件导致的应用或系统崩溃（需 Xposed，本版不支持）", false, enabled = false) {}
        FsSwitch("全局白名单", "内置：系统、电话、媒体等核心应用默认受保护（不可关闭）", true, enabled = false) {}
        FsSwitch("启用自动配置", "为新安装的 App 自动应用模板配置（需模板系统，本版不支持）", false, enabled = false) {}
        FsSwitch("显示通知", "当自动应用模板后显示通知（需模板系统，本版不支持）", false, enabled = false) {}
    }
}

@Composable
private fun FsSwitch(title: String, summary: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 16.sp, color = if (enabled) Color.Unspecified else Color(0xFFB6BCCB))
            Text(summary, fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}