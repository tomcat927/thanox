package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PermissionScreen(onBack: () -> Unit) {
    val items = remember {
        listOf(
            "查询其他应用信息" to "通过包名查询其他已安装应用的信息，请谨慎设定，禁用该权限可能导致该应用无法与其他应用交互",
            "屏幕亮度" to "调节屏幕亮度",
            "获取已安装应用列表" to "获取已安装应用",
            "查询意图活动" to "Query intent(LAUNCHER, 经常用于查询应用列表) activities",
            "接收传感器数据" to "接收传感器数据，禁止后应用的摇一摇等依赖传感器的功能将会失效",
            "接收短信/彩信" to "接收短信与彩信",
            "修改系统设置" to "修改系统设置项",
            "读取剪贴板" to "读取剪贴板内容"
        )
    }
    var master by remember { mutableStateOf(true) }
    var enabled by remember { mutableStateOf<Set<String>>(items.map { it.first }.toSet()) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Spacer(Modifier.weight(1f))
            Text("⚙", fontSize = 20.sp, modifier = Modifier.padding(12.dp))
            Text("🔍", fontSize = 18.sp, modifier = Modifier.padding(12.dp))
        }
        Text("权限管理", fontSize = 30.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE8EAF3))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("使用“权限管理”", fontSize = 16.sp, modifier = Modifier.weight(1f), color = Color(0xFF3A3F66))
                Switch(checked = master, onCheckedChange = { master = it })
            }
        }
        Text(
            "Thanox 权限管理独立于系统自带的权限控制，因此只要任意一处拒绝，则为拒绝。（本 App 无 hook 层，此处为界面复刻，开关暂仅记录）",
            fontSize = 12.sp, color = Color(0xFF9AA0B4),
            modifier = Modifier.padding(horizontal = 18.dp)
        )

        LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp)) {
            items(items, key = { it.first }) { (title, summary) ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(summary, fontSize = 11.sp, color = Color(0xFF9AA0B4), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(
                        checked = enabled.contains(title), enabled = master,
                        onCheckedChange = { v -> enabled = if (v) enabled + title else enabled - title }
                    )
                }
            }
        }
    }
}