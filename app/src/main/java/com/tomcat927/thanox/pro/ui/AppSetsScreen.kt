package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 「应用集」页（只读空状态）。
 * Thanox 的应用集=把多个 App 分组统一套用规则；本版本尚未实现分组引擎，
 * 因此这里如实展示空状态，避免做成点了没反应的假入口。
 */
@Composable
fun AppSetsScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
        }
        Text("应用集", fontSize = 30.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        Text("把多个 App 分成一组，对整组统一套用白名单 / 清理 / 冻结规则",
            fontSize = 12.sp, color = Color(0xFF9AA0B4),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))

        Card(
            Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFFEDEFF6)),
                    contentAlignment = Alignment.Center
                ) { Text("🗂", fontSize = 24.sp) }
                Text("暂无应用集", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    "本版本尚未实现「应用集」分组引擎，因此这里为空。\n当前可在「后台运行 / 任务清理 / 后台启动」页对单个应用逐个设置。",
                    fontSize = 12.sp, color = Color(0xFF9AA0B4), textAlign = TextAlign.Center
                )
            }
        }
    }
}
