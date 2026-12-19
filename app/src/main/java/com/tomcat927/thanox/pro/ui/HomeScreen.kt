package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SensorsOff
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Features
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.Shell
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.app.ActivityManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext

private data class HomeStats(
    val cpu: Int = 0,
    val memPct: Int = 0,
    val availGb: String = "-",
    val swapPct: Int = 0,
    val swapAvailGb: String = "-",
    val running: Int = 0,
    val restricted: Int = 0
)

@Composable
fun HomeScreen(onTab: (Int) -> Unit) {
    val ctx = LocalContext.current
    var sub by remember { mutableStateOf<String?>(null) }
    var showReboot by remember { mutableStateOf(false) }
    var runIcons by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var showFreeze by remember { mutableStateOf(false) }
    var showNotifW by remember { mutableStateOf(false) }
    var notifW by remember { mutableStateOf(true) }
    BackHandler(enabled = sub != null) { sub = null }
    if (sub != null) {
        when (sub) {
            "run" -> AppToggleScreen("后台运行", "run", onBack = { sub = null }, onOpenSettings = { sub = null; onTab(2) })
            "freeze" -> AppToggleScreen("智能冻结", "freeze", onBack = { sub = null }, onOpenSettings = { sub = "freezesettings" })
            "freezesettings" -> FreezeSettingsScreen(onBack = { sub = "freeze" })
            "boostsettings" -> OneKeyBoostSettingsScreen(onBack = { sub = null })
            "boot" -> AppToggleScreen("后台启动", "boot", onBack = { sub = null })
            "clean" -> AppToggleScreen("任务清理", "clean", onBack = { sub = null })
            "recent" -> RecentAppsScreen(onBack = { sub = null }, onViewAll = { sub = null; onTab(1) })
            "notifwake" -> AppToggleScreen("通知亮屏", "notifwake", onBack = { sub = null })
            "logger" -> NotifCenterScreen(onBack = { sub = null })
            "scenes" -> SceneScreen(onBack = { sub = null })
            "protect" -> AppToggleScreen("后台保护", "protect", onBack = { sub = null })
            "applock" -> AppToggleScreen("应用锁", "applock", onBack = { sub = null })
            "wakelock" -> AppToggleScreen("唤醒锁拦截", "wakelock", onBack = { sub = null })
            "permnotify" -> AppToggleScreen("隐私提醒", "permnotify", onBack = { sub = null })
            "hideapps" -> AppToggleScreen("隐匿", "hideapps", onBack = { sub = null })
            "wechat" -> WeChatCollectScreen(onBack = { sub = null })
            "openapp" -> OpenOtherAppScreen(onBack = { sub = null })
            "dualapp" -> DualAppScreen(onBack = { sub = null })
            "clonedual" -> FeatureUnsupportedScreen("克隆双开", "官方为应用克隆/分身（需专有系统分身服务）。本版不提供等价实现，不做假开关。", onBack = { sub = null })
            "yihua" -> FeatureUnsupportedScreen("移花接木", "官方用于拦截/替换应用行为或数据（需 Xposed hook），本版无法等价实现。", onBack = { sub = null })
            "guaiguai" -> FeatureUnsupportedScreen("乖巧模式", "官方用于对待应用行为进行约束/引导（需 Xposed hook），本版无法等价实现。", onBack = { sub = null })
            "blurcard" -> FeatureUnsupportedScreen("卡片模糊", "用户确认无需复刻（不在范围）。官方依赖系统最近任务(Recents) hook 对任务卡片施加模糊，本版不提供。", onBack = { sub = null })
            "perm" -> PermissionScreen(onBack = { sub = null })
            "running" -> RunningAppsScreen(onBack = { sub = null })
            "menu" -> MenuScreen(onSelect = { t -> sub = null; onTab(t) }, onBack = { sub = null })
            else -> sub = null
        }
        return
    }
    var stats by remember { mutableStateOf(HomeStats()) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun unsupported(label: String) {
        status = "$label：需 Xposed，本版不支持"
        android.widget.Toast.makeText(ctx, "「$label」需 Xposed，本版不支持", android.widget.Toast.LENGTH_SHORT).show()
    }

    LaunchedEffect(Unit) {
        while (true) {
            stats = withContext(Dispatchers.IO) { readStats(ctx) }
            runIcons = withContext(Dispatchers.IO) { topRunningIcons(ctx) }
            delay(3000)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onTab(4) }) { Text("☰", fontSize = 22.sp) }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(0xFFE3E6F2)).clickable { showReboot = true }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PowerSettingsNew, contentDescription = "立即重启", tint = Color(0xFF3A3F66), modifier = Modifier.size(20.dp))
            }
        }
        Text("Thanox Pro", fontSize = 30.sp, fontWeight = FontWeight.Bold)

        // 状态卡：CPU 环 + Mem/Swap 环
        Card(modifier = Modifier.fillMaxWidth().clickable { sub = "running" }, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Ring(stats.cpu / 100f, Color(0xFF3B3F8F), 104.dp, 9.dp, "${stats.cpu}%", "CPU")
                Spacer(Modifier.size(12.dp))
                DoubleRing(stats.memPct / 100f, stats.swapPct / 100f, 106.dp)
                Spacer(Modifier.size(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Legend(Color(0xFF7C5BFF), "Mem ${stats.memPct}%")
                    Text("(可用 ${stats.availGb})", fontSize = 10.sp, color = Color(0xFF9AA0B4), maxLines = 1)
                    Legend(Color(0xFF6B5B95), "Swap ${stats.swapPct}%")
                    Text("(可用 ${stats.swapAvailGb})", fontSize = 10.sp, color = Color(0xFF9AA0B4), maxLines = 1)
                }
            }
        }

        // 正在运行
        Card(modifier = Modifier.fillMaxWidth().clickable { sub = "running" }, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFD9DCF7)).padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("正在运行  ${stats.running}", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Color(0xFF3A3F66)) }
                Spacer(Modifier.weight(1f))
                Row {
                    runIcons.forEach { ic ->
                        Image(bitmap = ic, contentDescription = null,
                            modifier = Modifier.padding(start = 4.dp).size(26.dp))
                    }
                }
            }
        }

        // 加速
        SectionCard("加速") {
            var showBoostMenu by remember { mutableStateOf(false) }
            Box {
                // 官方：长按「一键加速」磁贴弹出菜单（含「设置」→ OneKeyBoostSettings）；此处用长按磁贴较难统一，先用标题行小菜单入口
                TextButton(onClick = { showBoostMenu = true }, modifier = Modifier.padding(0.dp)) { Text("一键加速 ⋮", fontSize = 12.sp, color = Color(0xFF9AA0B4)) }
                DropdownMenu(expanded = showBoostMenu, onDismissRequest = { showBoostMenu = false }) {
                    DropdownMenuItem(text = { Text("设置") }, onClick = { showBoostMenu = false; sub = "boostsettings" })
                    DropdownMenuItem(text = { Text("立即清理后台") }, onClick = {
                        showBoostMenu = false
                        scope.launch {
                            val n = withContext(Dispatchers.IO) { Rules.cleanBackground() }
                            Stats.log("首页 一键加速(菜单) 清理后台 $n 个")
                            stats = withContext(Dispatchers.IO) { readStats(ctx) }
                            status = "一键加速：清理后台 $n 个"
                        }
                    })
                }
            }
            val items = listOf(
                Tile("一键加速", Icons.Filled.Android, Color(0xFFCDEBD3), Color(0xFF2E7D32)),
                Tile("后台启动", Icons.Filled.Block, Color(0xFFF7D6D6), Color(0xFFC0392B)),
                Tile("后台运行", Icons.Filled.Autorenew, Color(0xFFCCE7E3), Color(0xFF00796B)),
                Tile("任务清理", Icons.Filled.FormatListBulleted, Color(0xFFE7D6F5), Color(0xFF7B1FA2)),
                Tile("智能冻结", Icons.Filled.AcUnit, Color(0xFFD6E5F7), Color(0xFF1565C0)),
                Tile("最近打开", Icons.Filled.History, Color(0xFFF7E6C8), Color(0xFFB26A00)),
                Tile("查看全部应用", Icons.Filled.Apps, Color(0xFFF5F0C8), Color(0xFF9E8A00))
            )
            TileGrid(items) { label ->
                if (!Features.isEnabled(label)) {
                    android.widget.Toast.makeText(ctx, "「$label」已在功能开关关闭", android.widget.Toast.LENGTH_SHORT).show()
                    return@TileGrid
                }
                when (label) {
                    "一键加速" -> {
                        scope.launch {
                            val n = withContext(Dispatchers.IO) { Rules.cleanBackground() }
                            android.widget.Toast.makeText(
                                ctx, "已经清理部分后台任务", android.widget.Toast.LENGTH_SHORT
                            ).show()
                            Stats.log("首页 $label 清理后台 $n 个")
                            stats = withContext(Dispatchers.IO) { readStats(ctx) }
                            status = "已$label：清理后台 $n 个"
                        }
                    }
                    "后台运行" -> sub = "run"
                    "智能冻结" -> if (Prefs.getBool(Prefs.KEY_FREEZE_WARN_ACK, false)) {
                        sub = "freeze"
                    } else {
                        showFreeze = true
                    }
                    "后台启动" -> sub = "boot"
                    "任务清理" -> sub = "clean"
                    "最近打开" -> sub = "recent"
                    else -> onTab(1)
                }
            }
        }

        // 隐私
        SectionCard("隐私") {
            val items = listOf(
                Tile("隐匿", Icons.Filled.VisibilityOff, Color(0xFFEDE3F7), Color(0xFF7A4FB0)),
                Tile("权限管理", Icons.Filled.Security, Color(0xFFE6ECEF), Color(0xFF5A6B72)),
                Tile("应用锁", Icons.Filled.Lock, Color(0xFFE1F2E3), Color(0xFF2E7D32)),
                Tile("卡片模糊", Icons.Filled.BlurOn, Color(0xFFFBE0EC), Color(0xFFC2185B)),
                Tile("隐私提醒", Icons.Filled.NotificationsActive, Color(0xFFF3ECDD), Color(0xFF9A7B3F)),
                Tile("关闭传感器", Icons.Filled.SensorsOff, Color(0xFFEDE3F7), Color(0xFF7A4FB0))
            )
            TileGrid(items) { label ->
                if (!Features.isEnabled(label)) {
                    android.widget.Toast.makeText(ctx, "「$label」已在功能开关关闭", android.widget.Toast.LENGTH_SHORT).show()
                    return@TileGrid
                }
                when (label) {
                    "隐匿" -> sub = "hideapps"
                    "权限管理" -> sub = "perm"
                    "应用锁" -> sub = "applock"
                    "隐私提醒" -> sub = "permnotify"
                    "卡片模糊" -> sub = "blurcard"
                    else -> unsupported(label)
                }
            }
        }

        // 拓展
        SectionCard("拓展") {
            val items = listOf(
                Tile("移花接木", Icons.Filled.SwapHoriz, Color(0xFFFBE6DA), Color(0xFFBF6A3A)),
                Tile("情景模式", Icons.Filled.Bolt, Color(0xFFE3ECFB), Color(0xFF3F6FB0)),
                Tile("乖巧模式", Icons.Filled.Pets, Color(0xFFE7EBEF), Color(0xFF5F6B75)),
                Tile("唤醒锁拦截", Icons.Filled.ContentCut, Color(0xFFFBE0EA), Color(0xFFC2185B)),
                Tile("经典双开", Icons.Filled.ContentCopy, Color(0xFFE1F2E3), Color(0xFF2E7D32)),
                Tile("克隆双开", Icons.Filled.ContentCopy, Color(0xFFE1F2E3), Color(0xFF2E7D32)),
                Tile("打开其他应用", Icons.Filled.OpenInNew, Color(0xFFF3ECDD), Color(0xFF9A7B3F)),
                Tile("后台保护", Icons.Filled.VerifiedUser, Color(0xFFE1F2E3), Color(0xFF2E7D32))
            )
            TileGrid(items) { label ->
                if (!Features.isEnabled(label)) {
                    android.widget.Toast.makeText(ctx, "「$label」已在功能开关关闭", android.widget.Toast.LENGTH_SHORT).show()
                    return@TileGrid
                }
                when (label) {
                    "情景模式" -> sub = "scenes"
                    "后台保护" -> sub = "protect"
                    "唤醒锁拦截" -> sub = "wakelock"
                    "打开其他应用" -> sub = "openapp"
                    "经典双开" -> sub = "dualapp"
                    "克隆双开" -> sub = "clonedual"
                    "移花接木" -> sub = "yihua"
                    "乖巧模式" -> sub = "guaiguai"
                    else -> unsupported(label)
                }
            }
        }

        // 通知中心
        SectionCard("通知中心") {
            val items = listOf(
                Tile("通知亮屏", Icons.Filled.Notifications, Color(0xFFE3ECFB), Color(0xFF3F6FB0)),
                Tile("记录器", Icons.Filled.PlayCircleFilled, Color(0xFFEDE3F7), Color(0xFF7A4FB0)),
                Tile("微信代收", Icons.Filled.Chat, Color(0xFFE1F2E3), Color(0xFF2E7D32))
            )
            TileGrid(items) { label ->
                if (!Features.isEnabled(label)) {
                    android.widget.Toast.makeText(ctx, "「$label」已在功能开关关闭", android.widget.Toast.LENGTH_SHORT).show()
                    return@TileGrid
                }
                when (label) {
                    "通知亮屏" -> sub = "notifwake"
                    "记录器" -> sub = "logger"
                    "微信代收" -> sub = "wechat"
                    else -> unsupported(label)
                }
            }
        }

        if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
    }

    if (showReboot) {
        AlertDialog(
            onDismissRequest = { showReboot = false },
            title = { Text("立即重启") },
            text = { Text("你确定吗？请谨慎操作！") },
            confirmButton = {
                TextButton(onClick = {
                    showReboot = false
                    Stats.log("立即重启")
                    scope.launch { withContext(Dispatchers.IO) { Shell.runSu("reboot") } }
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showReboot = false }) { Text("取消") } }
        )
    }

    if (showFreeze) {
        AlertDialog(
            onDismissRequest = { showFreeze = false },
            title = { Text("智能冻结") },
            text = { Text("注意，冻结应用使用了Android系统的能力，意味着这些状态会跟随系统持久化，即使你卸载了Thanox，这些状态将依然会保留。\n\n确认后进入「冻结应用」列表，按应用选择冻结（pm suspend）。\n\n（此提示仅首次显示。）") },
            confirmButton = {
                TextButton(onClick = {
                    Prefs.putBool(Prefs.KEY_FREEZE_WARN_ACK, true)
                    showFreeze = false
                    sub = "freeze"
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showFreeze = false }) { Text("取消") } }
        )
    }

    if (showNotifW) {
        AlertDialog(
            onDismissRequest = { showNotifW = false },
            title = { Text("通知亮屏（Xposed）") },
            text = {
                Column {
                    Text("屏幕熄灭时收到通知自动点亮屏幕。")
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("启用", modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(checked = notifW, onCheckedChange = { notifW = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val on = notifW
                    showNotifW = false
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            Shell.runSu("mkdir -p /data/system/thanox; echo ${if (on) "1" else "0"} > /data/system/thanox/notif_wake; chmod 644 /data/system/thanox/notif_wake")
                        }
                        status = "通知亮屏 -> ${if (on) "开" else "关"}"
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showNotifW = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            content()
        }
    }
}

@Composable
private fun TileGrid(items: List<Tile>, onClick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { tile ->
                    Column(
                        modifier = Modifier.weight(1f).clickable { onClick(tile.label) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(58.dp).clip(CircleShape)
                                .background(if (tile.enabled) tile.bg else Color(0xFFEDEFF6)),
                            contentAlignment = Alignment.Center
                        ) { Icon(tile.icon, contentDescription = tile.label,
                            tint = if (tile.enabled) tile.fg else Color(0xFFB6BCCB),
                            modifier = Modifier.size(30.dp)) }
                        Text(tile.label, fontSize = 12.sp, textAlign = TextAlign.Center,
                            color = if (tile.enabled) Color(0xFF222222) else Color(0xFFB6BCCB),
                            modifier = Modifier.padding(top = 8.dp), maxLines = 2)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
private data class Tile(val label: String, val icon: ImageVector, val bg: Color, val fg: Color, val enabled: Boolean = true)

// 修正 TileGrid 的类型：用 4 元组
@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.size(5.dp))
        Text(text, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun Ring(pct: Float, ringColor: Color, size: Dp, stroke: Dp, center: String, sub: String) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val inset = Offset(sw / 2, sw / 2)
            val sz = Size(this.size.width - sw, this.size.height - sw)
            drawArc(Color(0xFFE9ECF7), 0f, 360f, false, style = Stroke(sw, cap = StrokeCap.Round), topLeft = inset, size = sz)
            drawArc(ringColor, -90f, 360f * pct.coerceIn(0f, 1f), false,
                style = Stroke(sw, cap = StrokeCap.Round), topLeft = inset, size = sz)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(center, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A3F66))
            Text(sub, fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
    }
}

@Composable
private fun DoubleRing(mem: Float, swap: Float, box: Dp) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(box)) {
        Canvas(Modifier.size(box)) {
            val sw = 12.dp.toPx(); val sw2 = 8.dp.toPx()
            val inset = Offset(sw / 2, sw / 2)
            val size1 = Size(this.size.width - sw, this.size.height - sw)
            drawArc(Color(0xFFE9ECF7), 0f, 360f, false, style = Stroke(sw, cap = StrokeCap.Round), topLeft = inset, size = size1)
            drawArc(Color(0xFF6B5B95), -90f, 360f * mem.coerceIn(0f, 1f), false, style = Stroke(sw, cap = StrokeCap.Round), topLeft = inset, size = size1)
            val pad = sw + 6.dp.toPx() + sw2 / 2
            val inset2 = Offset(pad, pad)
            val size2 = Size(this.size.width - 2 * pad, this.size.height - 2 * pad)
            drawArc(Color(0xFFE9ECF7), 0f, 360f, false, style = Stroke(sw2, cap = StrokeCap.Round), topLeft = inset2, size = size2)
            drawArc(Color(0xFFB9C0DD), -90f, 360f * swap.coerceIn(0f, 1f), false, style = Stroke(sw2, cap = StrokeCap.Round), topLeft = inset2, size = size2)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Mem", fontSize = 11.sp, color = Color(0xFF9AA0B4))
            Text("${(mem * 100).toInt()}%", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3A3F66))
        }
    }
}

private fun readStats(context: Context): HomeStats {
    var memPct = 0; var availGb = "-"; var swapPct = 0; var swapAvailGb = "-"
    try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val m = ActivityManager.MemoryInfo()
        am.getMemoryInfo(m)
        if (m.totalMem > 0) memPct = ((m.totalMem - m.availMem) * 100 / m.totalMem).toInt()
        availGb = String.format("%.1f GB", m.availMem / 1024.0 / 1024.0 / 1024.0)
    } catch (_: Throwable) {}
    try {
        val mi = Shell.exec("cat /proc/meminfo")
        fun kb(key: String): Long = Regex("$key:\\s+(\\d+)").find(mi)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val st = kb("SwapTotal"); val sf = kb("SwapFree")
        if (st > 0) { swapPct = ((st - sf) * 100 / st).toInt(); swapAvailGb = String.format("%.1f GB", sf / 1024.0 / 1024.0) }
    } catch (_: Throwable) {}
    // CPU：两次采样 /proc/stat
    var cpu = 0
    try {
        fun sample(): Pair<Long, Long> {
            val l = try { Shell.exec("head -1 /proc/stat").trim() } catch (_: Throwable) { "" }
            val p = l.trim().split(Regex("\\s+"))
            var total = 0L; var idle = 0L
            for (i in 1 until p.size) {
                val v = p[i].toLongOrNull() ?: 0L
                total += v
                if (i == 4 || i == 5) idle += v // idle + iowait
            }
            return total to idle
        }
        val a = sample()
        Thread.sleep(300)
        val b = sample()
        val dt = b.first - a.first; val di = b.second - a.second
        if (dt > 0) cpu = ((dt - di) * 100 / dt).toInt().coerceIn(0, 100)
    } catch (_: Throwable) {}
    var running = 0
    try {
        val names = Shell.exec("ps -A -o NAME").lineSequence()
            .map { it.trim().substringBefore(":") }.filter { it.contains(".") }.toSet()
        val third = Shell.exec("pm list packages -3").lineSequence()
            .map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }.toSet()
        running = names.count { it in third }
    } catch (_: Throwable) {}
    var restricted = 0
    try { restricted = Prefs.allow().size } catch (_: Throwable) {}
    return HomeStats(cpu, memPct, availGb, swapPct, swapAvailGb, running, restricted)
}

private fun topRunningIcons(ctx: android.content.Context): List<ImageBitmap> {
    return try {
        val ps = Shell.exec("ps -A -o NAME").lineSequence()
            .map { it.trim().substringBefore(":") }.filter { it.contains(".") }.toSet()
        val third = Shell.exec("pm list packages -3").lineSequence()
            .map { it.removePrefix("package:").trim() }.toSet()
        ps.intersect(third).filter { it != ctx.packageName }.take(8)
            .mapNotNull { loadAppIcon(ctx, it) }
    } catch (_: Throwable) {
        emptyList()
    }
}