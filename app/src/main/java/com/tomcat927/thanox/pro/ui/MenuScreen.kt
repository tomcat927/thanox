package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MenuScreen(onSelect: (Int) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "菜单", onBack = onBack, actions = {})
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp)) {
            OxCard(tonal = true) {
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Item("应用", "全部应用 / 压 · 放") { onSelect(1) }
                    Item("自动化", "场景 / 锁屏清理 / 划卡") { onSelect(2) }
                    Item("运行记录", "事件日志") { onSelect(3) }
                    Item("设置", "通用 / 更新 / 导入导出") { onSelect(4) }
                }
            }
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun Item(title: String, sub: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, color = OxColors.onSurface)
                Text(sub, fontSize = 12.sp, color = OxColors.onSurfaceVariant)
            }
            Text("›", fontSize = 18.sp, color = OxColors.onSurfaceVariant)
        }
    }
}