package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import com.tomcat927.thanox.pro.core.TaskClean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 任务清理设置（对齐官方 CleanTaskRemovalSettingsActivity）：
 *  - 顶部说明：勾选的应用从最近任务划掉时会同时杀掉应用后台
 *  - 策略分组三项开关：跳过有通知的应用 / 跳过正在播放音频的应用 / 跳过提供 VPN 的应用
 *  - 打开时实时显示当前命中的应用数（便于理解策略是否生效）
 */
@Composable
fun TaskCleanSettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var skipNotif by remember { mutableStateOf(TaskClean.skipNotif()) }
    var skipAudio by remember { mutableStateOf(TaskClean.skipAudio()) }
    var skipVpn by remember { mutableStateOf(TaskClean.skipVpn()) }
    var notifCount by remember { mutableStateOf(0) }
    var audioCount by remember { mutableStateOf(0) }
    var vpnCount by remember { mutableStateOf(0) }
    var status by remember { mutableStateOf("") }

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            notifCount = TaskClean.notifApps().size
            audioCount = TaskClean.audioApps().size
            vpnCount = TaskClean.vpnApps().size
        }
    }

    fun refreshCounts() {
        scope.launch {
            withContext(Dispatchers.IO) {
                notifCount = TaskClean.notifApps().size
                audioCount = TaskClean.audioApps().size
                vpnCount = TaskClean.vpnApps().size
            }
        }
    }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "任务清理设置", onBack = onBack, actions = {
            TextButton(onClick = { refreshCounts(); status = "已刷新" }) { Text("刷新", fontSize = 14.sp, color = OxColors.primary) }
        })
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Text("勾选的应用从最近任务划掉时，会同时杀掉该应用后台。",
                fontSize = 12.sp, color = OxColors.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 2.dp))
            if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = OxColors.primary,
                modifier = Modifier.padding(horizontal = 16.dp))

            Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp)) {
                Text("策略", fontSize = 14.sp, color = OxColors.primary, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 1.dp, top = 14.dp, bottom = 8.dp))
                OxCard(tonal = true) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        SwitchRow3(
                            title = "跳过有通知的应用",
                            sub = if (notifCount > 0) "当前有 $notifCount 个应用在通知栏" else "",
                            checked = skipNotif
                        ) { v ->
                            skipNotif = v; Prefs.putBool(TaskClean.KEY_SKIP_NOTIF, v)
                            Stats.log("任务清理 跳过有通知应用 -> $v")
                        }
                        SwitchRow3(
                            title = "跳过正在播放音频的应用",
                            sub = if (audioCount > 0) "当前 $audioCount 个应用在播放" else "无应用在播放音频时此项不起作用",
                            checked = skipAudio
                        ) { v ->
                            skipAudio = v; Prefs.putBool(TaskClean.KEY_SKIP_AUDIO, v)
                            Stats.log("任务清理 跳过在播放音频应用 -> $v")
                        }
                        SwitchRow3(
                            title = "跳过 VPN 应用",
                            sub = if (vpnCount > 0) "当前 $vpnCount 个 VPN 应用（划掉会断网）" else "未检测到运行中的 VPN 应用",
                            checked = skipVpn
                        ) { v ->
                            skipVpn = v; Prefs.putBool(TaskClean.KEY_SKIP_VPN, v)
                            Stats.log("任务清理 跳过 VPN 应用 -> $v")
                            refreshCounts()
                        }
                        }
                    }
                }
            }

            Text("说明：策略只作用于「划卡即停」强停，不影响一键加速 / 锁屏清理（那两项由「后台运行策略」控制）。",
                fontSize = 12.sp, color = OxColors.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 24.dp))
        }
    }
}

@Composable
private fun SwitchRow3(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 16.sp, color = OxColors.onSurface)
            if (sub.isNotBlank()) Text(sub, fontSize = 12.sp, color = OxColors.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
