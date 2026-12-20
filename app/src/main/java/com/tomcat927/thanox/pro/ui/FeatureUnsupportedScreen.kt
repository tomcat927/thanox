package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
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
    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = title, onBack = onBack, actions = {})
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp)) {
            OxCard(tonal = true) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("$title（本版不支持）", fontSize = 16.sp, color = OxColors.onSurface)
                    Text(desc, fontSize = 12.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
                    Text("该能力在官方 Thanox 中依赖 Xposed/专有系统接口实现，本 App 仅用 Shizuku/root 命令，无法等价提供；此处如实说明，不做假开关。",
                        fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                }
            }
        }
    }
}