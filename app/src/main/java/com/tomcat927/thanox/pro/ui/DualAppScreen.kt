package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 经典双开（可行子集）：同时运行同一应用两个实例依赖系统“应用双开/工作资料”能力，本 App 不自建克隆。
 * 本页说明并尽力跳转系统「应用双开」设置（失败回退到系统设置）。
 */
@Composable
fun DualAppScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("经典双开", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
        }
        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("经典双开（降级）", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "同时运行同一应用的两个实例，依赖系统「应用双开 / 工作资料」能力（MIUI/HyperOS 的“应用双开”、或工作资料/多用户）。\n本版不自建应用克隆（需系统签名与应用安装隔离），这里仅提供跳转到系统双开设置的入口。",
                    fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(vertical = 6.dp)
                )
                Button(onClick = {
                    val ok = tryOpenDualAppSettings(ctx)
                    Toast.makeText(ctx, if (ok) "已跳转系统应用双开/设置" else "未能打开系统双开设置", Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.fillMaxWidth()) { Text("打开系统应用双开设置") }
            }
        }
        Text(
            "该功能为实验性功能，尚不稳定，建议你开启该功能之前，做好数据备份，防止出现意外缺陷而导致数据损失。\n" +
                    "分身开启后如果无法输入文字，可尝试自行安装输入法到分身系统中。\n" +
                    "部分设备开启分身后可能需要重启设备才能正常使用。",
            fontSize = 12.sp, color = Color(0xFFB26A00), modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
        )
        Text("提示：若无“应用双开”，可改用 设置 → 用户与账户 → 工作资料/多用户 实现隔离双开。",
            fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 18.dp))
    }
}

private fun tryOpenDualAppSettings(ctx: android.content.Context): Boolean {
    val comps = listOf(
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.install.DualAppActivity"),
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.dualapp.DualAppActivity"),
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.install.DualAppManagerActivity")
    )
    for (c in comps) {
        try {
            val i = Intent().setComponent(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(i)
            return true
        } catch (_: Throwable) { }
    }
    // 回退：系统设置 / 应用设置
    return try {
        ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Throwable) { false }
}