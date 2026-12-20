package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Recovery
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 设置 · 恢复工具（子页）：复刻官方 RecoveryUtils。 */
@Composable
fun RecoveryScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var showConfirm by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "恢复工具", onBack = onBack, actions = {})
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp)) {
                OxCard(tonal = true) {
                    Row(
                        Modifier.fillMaxWidth().clickable { showConfirm = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("恢复应用组件设置", fontSize = 16.sp, color = OxColors.onSurface)
                            Text("恢复所有通过本应用设置的应用的组件设置（活动、服务、广播、内容提供者），并解除冻结、还原后台 AppOps、清空拦截名单",
                                fontSize = 12.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text("›", fontSize = 18.sp, color = OxColors.onSurfaceVariant)
                    }
                }
            }

            Text(
                "如果你的设备因为修改了系统组件，导致无法正常启动，你可以尝试通过 recovery 或者电脑 adb 工具，" +
                        "手动在 /data/system/thanox_x 目录下创建一个空文件，命名为：RestoreAllAppComponentSettings。\n" +
                        "本应用在系统启动阶段会尝试恢复所有应用的所有组件设置。",
                fontSize = 12.sp, color = OxColors.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 12.dp)
            )

            if (result.isNotBlank()) {
                Text(result, fontSize = 12.sp, color = OxColors.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 8.dp))
            }
        }
    }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("恢复应用组件设置") },
            text = { Text("将解除本应用设置过的冻结/后台限制并清空拦截名单，你确定吗？") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    scope.launch {
                        val n = withContext(Dispatchers.IO) { Recovery.restoreAll() }
                        Stats.log("恢复工具 恢复应用组件设置 还原 $n 项")
                        result = "已恢复 $n 项"
                    }
                }) { Text("恢复") }
            },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text("取消") } }
        )
    }
}
