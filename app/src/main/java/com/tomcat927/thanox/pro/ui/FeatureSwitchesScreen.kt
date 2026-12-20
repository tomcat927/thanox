package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Features
import com.tomcat927.thanox.pro.core.Stats

/** 设置 · 功能开关（子页）：复刻官方，逐功能启用/禁用；首页入口按此真正闸停。 */
@Composable
fun FeatureSwitchesScreen(onBack: () -> Unit) {
    // 顺序对齐官方「功能开关」页：加速 → 隐私 → 拓展 → 通知中心
    val features = listOf(
        "一键加速", "后台启动", "后台运行", "任务清理", "智能冻结", "最近打开", "查看全部应用",
        "隐匿", "权限管理", "应用锁", "卡片模糊", "隐私提醒", "关闭传感器",
        "移花接木", "情景模式", "乖巧模式", "唤醒锁拦截", "经典双开", "克隆双开", "打开其他应用", "后台保护",
        "通知亮屏", "记录器", "微信代收"
    )
    var enabledMap by remember { mutableStateOf(features.associateWith { Features.isEnabled(it) }) }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "功能开关", onBack = onBack, actions = {})
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Text("关闭后，对应功能入口将被停用（点击提示已在功能开关中关闭）。",
                fontSize = 12.sp, color = OxColors.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 6.dp))

            Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 4.dp)) {
                OxCard(tonal = true) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        features.forEach { name ->
                            FsSwitch(name, enabledMap[name] == true) { v ->
                                enabledMap = enabledMap.toMutableMap().also { it[name] = v }
                                Features.setEnabled(name, v)
                                Stats.log("功能开关 $name -> $v")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FsSwitch(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 16.sp, color = OxColors.onSurface, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
