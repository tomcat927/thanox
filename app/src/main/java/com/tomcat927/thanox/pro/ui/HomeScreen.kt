package com.tomcat927.thanox.pro.ui
import com.tomcat927.thanox.pro.core.XposedFiles
import com.tomcat927.thanox.pro.core.Xposed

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
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SensorsOff
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
            "wakelock" -> WakeLockScreen(onBack = { sub = null })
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
        modifier = Modifier.fillMaxSize().background(OxColors.background).verticalScroll(rememberScrollState())
    ) {
        OxLargeTopBar(
            title = "Thanox Pro",
            onNav = { onTab(4) },
            onAction = { showReboot = true },
            actionIcon = Icons.Filled.Refresh
        )
        Spacer(Modifier.height(22.dp))

        // 状态卡：CPU 环 + Mem/Swap 双环 + 图例（对齐官方 NavCpuMemCard 截图）
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp)) {
            OxCard(onClick = { sub = "running" }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Ring(stats.cpu / 100f, stats.cpu)
                    Spacer(Modifier.weight(1f))
                    DoubleRing(stats.memPct / 100f, stats.swapPct / 100f)
                    Spacer(Modifier.weight(1f))
                    Column {
                        Legend(OxColors.primary, "Mem ${stats.memPct}%")
                        Text("(可用 ${stats.availGb})", fontSize = 11.sp, color = OxColors.onSurfaceVariant,
                            maxLines = 1, modifier = Modifier.padding(start = 15.dp))
                        Spacer(Modifier.height(2.dp))
                        Legend(OxColors.tertiary, "Swap ${stats.swapPct}%")
                        Text("(可用 ${stats.swapAvailGb})", fontSize = 11.sp, color = OxColors.onSurfaceVariant,
                            maxLines = 1, modifier = Modifier.padding(start = 15.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // 正在运行：胶囊 + 数字徽标 + 右侧运行应用图标
        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp)) {
            OxCard(onClick = { sub = "running" }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        Modifier.clip(RoundedCornerShape(18.dp)).background(OxColors.primaryContainer)
                            .padding(start = 12.dp, top = 10.dp, end = 8.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("正在运行", fontSize = 17.sp, color = OxColors.onSurface)
                        Spacer(Modifier.width(7.dp))
                        Box(
                            Modifier.size(24.dp).clip(CircleShape).background(OxColors.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${stats.running}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OxColors.onPrimary)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row {
                        runIcons.forEach { ic ->
                            Image(bitmap = ic, contentDescription = null,
                                modifier = Modifier.padding(start = 2.dp).size(16.dp))
                        }
                    }
                }
            }
        }

        // 加速
        Spacer(Modifier.height(22.dp))
        FeatureSectionCard {
            // 长按磁贴弹菜单（官方：菜单 + 创快捷方式；此处保留「设置/立即清理后台」）
            Text("加速", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = OxColors.sectionTitle)
            Spacer(Modifier.height(14.dp))
            val items = listOf(
                Tile("一键加速", Icons.Filled.Android, Color(0xFFEDF6EE), Color(0xFF4CAF50), Color(0xFF152F16)),
                Tile("后台启动", Icons.Filled.Block, Color(0xFFFEEFF0), Color(0xFFE57373), Color(0xFF3E1F1F)),
                Tile("后台运行", Icons.Filled.Autorenew, Color(0xFFE7F4F3), Color(0xFF4DB6AC), Color(0xFF0C2D2D)),
                Tile("任务清理", Icons.Filled.FormatListBulleted, Color(0xFFF5EAF7), Color(0xFFC37CCF), Color(0xFF2D1935)),
                Tile("智能冻结", Icons.Filled.AcUnit, Color(0xFFE9F4FD), Color(0xFF64B5F6), Color(0xFF1B3142)),
                Tile("最近打开的应用", Icons.Filled.History, Color(0xFFFEF4F6), Color(0xFFFFB74D), Color(0xFF453319)),
                Tile("查看全部应用", Icons.Filled.Apps, Color(0xFFFDF1DA), Color(0xFFF5B23B), Color(0xFF413111))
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
                    "最近打开的应用" -> sub = "recent"
                    else -> onTab(1)
                }
            }
        }

        // 隐私
        Spacer(Modifier.height(22.dp))
        FeatureSectionCard {
            Text("隐私", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = OxColors.sectionTitle)
            Spacer(Modifier.height(14.dp))
            val items = listOf(
                Tile("隐匿", Icons.Filled.VisibilityOff, Color(0xFFF5EAF7), Color(0xFFC37CCF), Color(0xFF2D1935)),
                Tile("权限管理", Icons.Filled.Security, Color(0xFFEDF0F2), Color(0xFF7C93A0), Color(0xFF263036)),
                Tile("应用锁", Icons.Filled.Lock, Color(0xFFEDF6EE), Color(0xFF4CAF50), Color(0xFF152F16)),
                Tile("卡片模糊", Icons.Filled.BlurOn, Color(0xFFFEEFF0), Color(0xFFE57373), Color(0xFF3E1F1F)),
                Tile("隐私提醒", Icons.Filled.NotificationsActive, Color(0xFFFDF1DA), Color(0xFFF5B23B), Color(0xFF413111)),
                Tile("关闭传感器", Icons.Filled.SensorsOff, Color(0xFFF5EAF7), Color(0xFFC37CCF), Color(0xFF2D1935))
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
        Spacer(Modifier.height(22.dp))
        FeatureSectionCard {
            Text("拓展", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = OxColors.sectionTitle)
            Spacer(Modifier.height(14.dp))
            val items = listOf(
                Tile("移花接木", Icons.Filled.SwapHoriz, Color(0xFFFDF1DA), Color(0xFFF5B23B), Color(0xFF413111)),
                Tile("情景模式", Icons.Filled.Bolt, Color(0xFFE9F4FD), Color(0xFF64B5F6), Color(0xFF1B3142)),
                Tile("乖巧模式", Icons.Filled.Pets, Color(0xFFEDF0F2), Color(0xFF7C93A0), Color(0xFF263036)),
                Tile("唤醒锁拦截", Icons.Filled.ContentCut, Color(0xFFFEEFF0), Color(0xFFE57373), Color(0xFF3E1F1F)),
                Tile("经典双开", Icons.Filled.ContentCopy, Color(0xFFEDF6EE), Color(0xFF4CAF50), Color(0xFF152F16)),
                Tile("克隆双开", Icons.Filled.ContentCopy, Color(0xFFEDF6EE), Color(0xFF4CAF50), Color(0xFF152F16)),
                Tile("打开其他应用", Icons.Filled.OpenInNew, Color(0xFFFDF1DA), Color(0xFFF5B23B), Color(0xFF413111)),
                Tile("后台保护", Icons.Filled.VerifiedUser, Color(0xFFEDF6EE), Color(0xFF4CAF50), Color(0xFF152F16))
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
        Spacer(Modifier.height(22.dp))
        FeatureSectionCard {
            Text("通知中心", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = OxColors.sectionTitle)
            Spacer(Modifier.height(14.dp))
            val items = listOf(
                Tile("通知亮屏", Icons.Filled.Notifications, Color(0xFFE9F4FD), Color(0xFF64B5F6), Color(0xFF1B3142)),
                Tile("记录器", Icons.Filled.PlayCircleFilled, Color(0xFFF5EAF7), Color(0xFFC37CCF), Color(0xFF2D1935)),
                Tile("微信代收", Icons.Filled.Chat, Color(0xFFEDF6EE), Color(0xFF4CAF50), Color(0xFF152F16))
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

        if (status.isNotBlank()) {
            Text(status, fontSize = 12.sp, color = OxColors.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        Spacer(Modifier.height(24.dp))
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
                    scope.launch { withContext(Dispatchers.IO) { Xposed.reboot() } }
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
                            XposedFiles.writeLines("notif_wake", listOf(if (on) "1" else "0"))
                        }
                        status = "通知亮屏 -> ${if (on) "开" else "关"}"
                    }
                }) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showNotifW = false }) { Text("取消") } }
        )
    }
}

/** 官方 FeatureGroup 卡片：横向 margin 15dp、FeatureGrid 内边距 8dp。 */
@Composable
private fun FeatureSectionCard(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp)) {
        OxCard {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
                content()
            }
        }
    }
}

/** 官方 4 列磁贴网格：每格 52dp 浅色圆 + 26dp 彩色图标 + 12sp 深色标签（最多 2 行）。 */
@Composable
private fun TileGrid(items: List<Tile>, onClick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                row.forEach { tile ->
                    Column(
                        modifier = Modifier.weight(1f).clickable { onClick(tile.label) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(52.dp).clip(CircleShape).background(tile.bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tile.icon, contentDescription = tile.label,
                                tint = tile.fg, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(tile.label, fontSize = 12.sp, textAlign = TextAlign.Center,
                            color = if (OxColors.isDark) OxColors.onSurface else tile.text, maxLines = 2)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
private data class Tile(val label: String, val icon: ImageVector, val bg: Color, val fg: Color, val text: Color)

@Composable
private fun Legend(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Spacer(Modifier.size(6.dp))
        Text(text, fontSize = 12.sp, color = OxColors.onSurface, maxLines = 1)
    }
}

/** CPU 单环：外径 82dp、线宽 14dp、轨道 primaryContainer、进度 primary（圆头，自顶顺时针）。 */
@Composable
private fun Ring(pct: Float, cpu: Int) {
    val size = 82.dp
    val stroke = 14.dp
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size)) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val inset = Offset(sw / 2, sw / 2)
            val sz = Size(this.size.width - sw, this.size.height - sw)
            drawArc(OxColors.tracking, 0f, 360f, false, style = Stroke(sw, cap = StrokeCap.Round), topLeft = inset, size = sz)
            drawArc(OxColors.primary, -90f, 360f * pct.coerceIn(0f, 1f), false,
                style = Stroke(sw, cap = StrokeCap.Round), topLeft = inset, size = sz)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("CPU", fontSize = 13.sp, color = OxColors.onSurface)
            Text("$cpu%", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OxColors.onSurface)
        }
    }
}

/** Mem/Swap 双环：外环 82dp/线 14dp(primary)，内环 48dp/线 8dp(tertiary)，中心仅 "Mem"。 */
@Composable
private fun DoubleRing(mem: Float, swap: Float) {
    val box = 82.dp
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(box)) {
        Canvas(Modifier.size(box)) {
            val sw = 14.dp.toPx()
            val sw2 = 8.dp.toPx()
            val inset = Offset(sw / 2, sw / 2)
            val size1 = Size(this.size.width - sw, this.size.height - sw)
            drawArc(OxColors.tracking, 0f, 360f, false, style = Stroke(sw, cap = StrokeCap.Round), topLeft = inset, size = size1)
            drawArc(OxColors.primary, -90f, 360f * mem.coerceIn(0f, 1f), false, style = Stroke(sw, cap = StrokeCap.Round), topLeft = inset, size = size1)
            val pad = sw + 3.dp.toPx() + sw2 / 2
            val inset2 = Offset(pad, pad)
            val size2 = Size(this.size.width - 2 * pad, this.size.height - 2 * pad)
            drawArc(OxColors.tracking, 0f, 360f, false, style = Stroke(sw2, cap = StrokeCap.Round), topLeft = inset2, size = size2)
            drawArc(OxColors.tertiary, -90f, 360f * swap.coerceIn(0f, 1f), false, style = Stroke(sw2, cap = StrokeCap.Round), topLeft = inset2, size = size2)
        }
        Text("Mem", fontSize = 12.sp, color = OxColors.onSurface)
    }
}

private fun readStats(context: Context): HomeStats {
    var memPct = 0; var availGb = "-"; var swapPct = 0; var swapAvailGb = "-"
    try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val m = ActivityManager.MemoryInfo()
        am.getMemoryInfo(m)
        if (m.totalMem > 0) memPct = ((m.totalMem - m.availMem) * 100 / m.totalMem).toInt()
        availGb = String.format("%.2f GB", m.availMem / 1024.0 / 1024.0 / 1024.0)
    } catch (_: Throwable) {}
    try {
        val mi = Xposed.sysStat("meminfo") ?: ""
        fun kb(key: String): Long = Regex("$key:\\s+(\\d+)").find(mi)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val st = kb("SwapTotal"); val sf = kb("SwapFree")
        if (st > 0) { swapPct = ((st - sf) * 100 / st).toInt(); swapAvailGb = String.format("%.1f GB", sf / 1024.0 / 1024.0) }
    } catch (_: Throwable) {}
    // CPU：两次采样 /proc/stat
    var cpu = 0
    try {
        fun sample(): Pair<Long, Long> {
            val l = try { (Xposed.sysStat("stat") ?: "").lineSequence().firstOrNull()?.trim() ?: "" } catch (_: Throwable) { "" }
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
        val names = runningNames()
        val third = thirdPackages()
        running = names.count { it in third }
    } catch (_: Throwable) {}
    var restricted = 0
    try { restricted = Prefs.allow().size } catch (_: Throwable) {}
    return HomeStats(cpu, memPct, availGb, swapPct, swapAvailGb, running, restricted)
}

private fun topRunningIcons(ctx: android.content.Context): List<ImageBitmap> {
    return try {
        val ps = runningNames()
        val third = thirdPackages()
        ps.intersect(third).filter { it != ctx.packageName }.take(8)
            .mapNotNull { loadAppIcon(ctx, it) }
    } catch (_: Throwable) {
        emptyList()
    }
}


private fun runningNames(): Set<String> {
    val raw = try { Xposed.request(Prefs.appCtx, "proc") } catch (_: Throwable) { null } ?: return emptySet()
    return raw.lineSequence().filter { it.startsWith("P|") }
        .mapNotNull { it.split("|").getOrNull(8) }
        .map { it.trim().substringBefore(":") }.filter { it.contains(".") }.toSet()
}

private fun thirdPackages(): Set<String> =
    (try { Xposed.packages("third") } catch (_: Throwable) { null })?.lineSequence()
        ?.map { it.removePrefix("package:").trim() }?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
