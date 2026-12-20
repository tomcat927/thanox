package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.layout.Box
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ThanoxApp() {
    var tab by remember { mutableStateOf(0) }
    BackHandler(enabled = tab != 0) { tab = 0 }
    Surface(modifier = Modifier.fillMaxSize(), color = OxColors.background) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                when (tab) {
                    0 -> HomeScreen(onTab = { tab = it })
                    1 -> AppsScreen(onBack = { tab = 0 })
                    2 -> AutomationScreen(onBack = { tab = 0 })
                    3 -> LogsScreen(onBack = { tab = 0 })
                    4 -> SettingsScreen(onNavigate = { tab = it })
                    5 -> AppToggleScreen("后台运行限制", "bgrestrict", onBack = { tab = 0 })
                    6 -> AppLockHistoryScreen(onBack = { tab = 0 })
                    7 -> AppToggleScreen("通知亮屏(按应用)", "notifwake", onBack = { tab = 0 })
                    else -> SettingsScreen(onNavigate = { tab = it })
                }
            }
        }
    }
}