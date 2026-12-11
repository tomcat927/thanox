package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 诚实的“不支持”说明页：用于 Thanox 需专有/Xposed 实现、本版无法等价提供的入口。 */
@Composable
fun FeatureUnsupportedScreen(title: String, desc: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
        }
        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF3ECEC))) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("$title（本版不支持）", fontSize = 15.sp, color = Color(0xFF8A4B4B))
                Text(desc, fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(vertical = 6.dp))
                Text("该能力在官方 Thanox 中依赖 Xposed/专有系统接口实现，本 App 仅用 Shizuku/root 命令，无法等价提供；此处如实说明，不做假开关。",
                    fontSize = 11.sp, color = Color(0xFFB08A8A))
            }
        }
    }
}