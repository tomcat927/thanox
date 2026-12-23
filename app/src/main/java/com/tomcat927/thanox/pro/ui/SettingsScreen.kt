package com.tomcat927.thanox.pro.ui
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.XposedFiles

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Backup
import com.tomcat927.thanox.pro.core.OfficialImport
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.PrivacyRecords
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.Shell
import com.tomcat927.thanox.pro.core.ShizukuManager
import com.tomcat927.thanox.pro.core.StartRecords
import com.tomcat927.thanox.pro.core.Stats
import com.tomcat927.thanox.pro.core.UpdateManager
import com.tomcat927.thanox.pro.core.Xposed
import com.tomcat927.thanox.pro.core.UpdateDownloadManager
import android.app.DownloadManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun backendLabelText(ctx: Context? = null): String {
    if (ctx != null) {
        try { if (Xposed.request(ctx, "ping") == "ok") return "Xposed hook" } catch (_: Throwable) { }
    }
    return when {
        ShizukuManager.canExec() -> "Shizuku"
        else -> "No backend"
    }
}

private const val DEFAULT_MANIFEST = "https://github.com/tomcat927/thanox/releases/latest/download/latest.json"

private fun currentVersionCode(ctx: Context): Int = try {
    val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
    if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else pi.versionCode
} catch (_: Throwable) {
    0
}

/** 当前已安装版本的可读版本（yyyy.MM.dd HH:mm），供更新提示展示，精确到分钟、同日多版可区分，避免裸露 versionCode 数字。 */
private fun currentVersionName(ctx: Context): String = try {
    val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
    UpdateManager.prettyVersion(pi.versionName, currentVersionCode(ctx))
} catch (_: Throwable) {
    UpdateManager.dateFromVersionCode(currentVersionCode(ctx))
}

/** 从已安装包读取真实版本标签（vName (code)），避免 UI 写死旧版本号。 */
private fun appVersionLabel(ctx: Context): String = try {
    val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
    val code = if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
    "v${UpdateManager.prettyVersion(pi.versionName, currentVersionCode(ctx))} ($code)"
} catch (_: Throwable) { "v?" }

internal fun copyToClipboard(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("thanox", text))
}

private val Faded: Color get() = OxColors.onSurfaceVariant
private val IconTint: Color get() = OxColors.primary

@Composable
private fun IconBadge(icon: ImageVector) {
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = IconTint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 16.sp, color = if (enabled) OxColors.onSurface else Faded,
            modifier = Modifier.weight(1f))
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}

/** 带图标 + 说明的开关行（Thanox 设置页样式）。 */
@Composable
private fun SettingSwitch(icon: ImageVector, title: String, summary: String, checked: Boolean,
                          enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 16.sp, color = if (enabled) OxColors.onSurface else Faded)
            Text(summary, fontSize = 12.sp, color = Faded)
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}

/** 带图标 + 说明的纯说明行（禁用，带 ›），用于本版不支持的入口。 */
@Composable
private fun DisabledRow(icon: ImageVector, title: String, summary: String = "") {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 16.sp, color = Faded)
            if (summary.isNotBlank()) Text(summary, fontSize = 12.sp, color = Faded)
        }
        Text("›", fontSize = 18.sp, color = Faded)
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OxColors.primary,
        modifier = Modifier.padding(start = 2.dp, top = 16.dp, bottom = 8.dp))
}

@Composable
private fun NavItem(icon: ImageVector, title: String, summary: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 16.sp, color = OxColors.onSurface)
            Text(summary, fontSize = 12.sp, color = OxColors.onSurfaceVariant)
        }
        Text("›", fontSize = 18.sp, color = OxColors.onSurfaceVariant)
    }
}

@Composable
fun SettingsScreen(onNavigate: (Int) -> Unit = {}) {
    val ctx = LocalContext.current
    var backend by remember { mutableStateOf("检测中…") }
    var ioText by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val updateScope = rememberCoroutineScope()
    var manifest by remember { mutableStateOf(Prefs.getStr(Prefs.KEY_UPDATE_MANIFEST, DEFAULT_MANIFEST)) }
    var upInfo by remember { mutableStateOf<UpdateManager.Info?>(null) }
    var upStatus by remember { mutableStateOf("") }
    var upErr by remember { mutableStateOf(false) }
    var upProgress by remember { mutableStateOf(0) }
    var autoChk by remember { mutableStateOf(UpdateManager.isAuto(ctx)) }
    var directUp by remember { mutableStateOf(UpdateManager.isDirect(ctx)) }
    var notifUp by remember { mutableStateOf(UpdateManager.isNotif(ctx)) }
    var eco by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_ECO_SAVER, false)) }
    var gw by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_GLOBAL_WHITELIST, true)) }
    var showVer by remember { mutableStateOf(Prefs.getBool("app_list_show_version", false)) }
    var showPkg by remember { mutableStateOf(Prefs.getBool("app_list_show_pkg", false)) }
    var darkOpen by remember { mutableStateOf(false) }
    var showCurAct by remember { mutableStateOf(Prefs.getBool("show_current_activity", false)) }
    var showNetStats by remember { mutableStateOf(false) }
    var showFeedback by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showGuide by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf("") }
    var importMsg by remember { mutableStateOf("") }
    var hookCounts by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var settingsSub by remember { mutableStateOf<String?>(null) }
    var showLicenses by remember { mutableStateOf(false) }
    var devShowActivity by remember { mutableStateOf(false) }
    var devActivity by remember { mutableStateOf("") }
    var autoConfig by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_AUTO_CONFIG, false)) }
    var tplNotify by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_TEMPLATE_NOTIFY, true)) }
    var tplFlags by remember { mutableStateOf(Prefs.templateFlags()) }
    var showTpl by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            try {
                val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
                val text = Stats.recent().joinToString("\n") { fmt.format(Date(it.first)) + "  " + it.second }
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            } catch (_: Throwable) {}
        }
    }

    val officialImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            updateScope.launch {
                importMsg = withContext(Dispatchers.IO) { OfficialImport.import(ctx, uri) }
            }
        }
    }
    val exportOfficialLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            updateScope.launch {
                val bytes = withContext(Dispatchers.IO) { Backup.exportOfficialZip() }
                try {
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    importMsg = "已导出官方格式备份：${bytes.size} 字节"
                } catch (_: Throwable) { importMsg = "导出失败" }
            }
        }
    }

    LaunchedEffect(Unit) {
        backend = withContext(Dispatchers.IO) { backendLabelText(ctx) }
        if (UpdateManager.isAuto(ctx)) {
            val vc = currentVersionCode(ctx)
            when (val r = withContext(Dispatchers.IO) { UpdateManager.checkForUpdate(ctx, vc) }) {
                is UpdateManager.CheckResult.Found -> { upInfo = r.info; upStatus = "发现新版本 ${r.info.display()}（当前 ${currentVersionName(ctx)}）"; upErr = false }
                UpdateManager.CheckResult.UpToDate -> { upInfo = null; upStatus = "已是最新（当前 ${currentVersionName(ctx)}）"; upErr = false }
                is UpdateManager.CheckResult.Error -> { upInfo = null; upStatus = "检查失败：${r.reason}（请检查网络/代理/DNS）"; upErr = true }
            }
        }
        hookCounts = withContext(Dispatchers.IO) {
            fun c(p: String) = XposedFiles.lines(p.removePrefix("/data/system/thanox_x/")).size
            listOf(
                "应用锁" to "${Prefs.applockLocal().size}",
                "白名单(免清理)" to "${Prefs.allow().size}",
                "任务清理" to "${Prefs.taskClean().size}",
                "自启拦截" to "${c("/data/system/thanox_x/autostart_block")}",
                "唤醒锁拦截" to "${c("/data/system/thanox_x/wakelock_block")}",
                "后台运行限制" to "${c("/data/system/thanox_x/bg_restrict")}",
                "隐匿" to "${c("/data/system/thanox_x/hide_apps")}",
                "权限记录" to (if (XposedFiles.read("perm_notify").contains("*")) "开" else "关")
            )
        }
    }

    if (settingsSub == "switches") {
        FeatureSwitchesScreen(onBack = { settingsSub = null })
        return
    }
    if (settingsSub == "recovery") {
        RecoveryScreen(onBack = { settingsSub = null })
        return
    }
    if (settingsSub == "freeze") {
        FreezeSettingsScreen(onBack = { settingsSub = null })
        return
    }
    if (settingsSub == "boost") {
        OneKeyBoostSettingsScreen(onBack = { settingsSub = null })
        return
    }
    if (settingsSub == "startrecords") {
        StartRecordsScreen(onBack = { settingsSub = null })
        return
    }
    if (settingsSub == "taskclean") {
        TaskCleanSettingsScreen(onBack = { settingsSub = null })
        return
    }
    if (settingsSub == "cheatrecords") {
        CheatRecordsScreen(onBack = { settingsSub = null })
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 15.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 1.dp, end = 0.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("设置", fontSize = 22.sp, color = OxColors.onSurface, modifier = Modifier.weight(1f))
            TextButton(onClick = { showGuide = true }) { Text("使用指导", fontSize = 14.sp, color = OxColors.primary) }
        }

        // ===== 通用 =====
        SectionHeader("通用")
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                NavItem(Icons.Filled.Tune, "功能开关", "集中管理各项功能开关") { settingsSub = "switches" }
                SettingSwitch(Icons.Filled.BatteryChargingFull, "尽力省电", "暂停后台启动记录、权限访问记录、隐匿记录，以尽可能节省系统资源和电量", eco) { v ->
                    eco = v; Prefs.putBool(Prefs.KEY_ECO_SAVER, v)
                    Thread {
                        StartRecords.setRecording(!v)
                        PrivacyRecords.setRecording(!v)
                    }.start()
                    if (!v) Stats.log("尽力省电已关闭")
                }
                SettingSwitch(Icons.Filled.Shield, "应用稳定性维护", "启动稳定性维护功能，可在一定程度上防止由于禁用/干扰应用的某些组件、行为导致的应用或系统崩溃（需 Xposed，本版不支持）", false, enabled = false) {}
                SettingSwitch(Icons.Filled.FormatListBulleted, "全局白名单", "危险设置项：内置系统/电话/媒体等核心应用默认受保护；关闭后允许对这些核心应用执行停用/冻结，可能导致系统异常，请谨慎。", gw) { v ->
                    gw = v; Prefs.putBool(Prefs.KEY_GLOBAL_WHITELIST, v); Stats.log("全局白名单 -> $v")
                }
                NavItem(Icons.Filled.SettingsBackupRestore, "恢复工具", "恢复应用组件/后台规则设置") { settingsSub = "recovery" }
                NavItem(Icons.Filled.AcUnit, "智能冻结设置", "冻结方式 / 锁屏后整理 / 划卡冻结 / 显示提示") { settingsSub = "freeze" }
                NavItem(Icons.Filled.Android, "一键加速设置", "清理时是否同时执行智能冻结") { settingsSub = "boost" }
                Row(
                    Modifier.fillMaxWidth().clickable {
                        showFeedback = true
                    }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconBadge(Icons.Filled.Flag)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("反馈", fontSize = 16.sp)
                        Text("复制 GitHub Issues 地址", fontSize = 11.sp, color = OxColors.onSurfaceVariant)
                    }
                    Text("›", fontSize = 18.sp, color = OxColors.onSurfaceVariant)
                }
                if (toast.isNotBlank()) Text(toast, fontSize = 12.sp, color = OxColors.primary, modifier = Modifier.padding(bottom = 6.dp))
            }
        }

        // ===== 界面 =====
        SectionHeader("界面")
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                SwitchRow("应用列表显示版本", showVer) { v ->
                    showVer = v; Prefs.putBool("app_list_show_version", v); Stats.log("界面 显示版本 -> $v")
                }
                SwitchRow("应用列表显示包名", showPkg) { v ->
                    showPkg = v; Prefs.putBool("app_list_show_pkg", v); Stats.log("界面 显示包名 -> $v")
                }
                Box {
                    Row(
                        Modifier.fillMaxWidth().clickable { darkOpen = true }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(Icons.Filled.Tune)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("深色模式", fontSize = 16.sp)
                            Text(ThemeMode.label(), fontSize = 11.sp, color = OxColors.onSurfaceVariant)
                        }
                        Text("›", fontSize = 18.sp, color = OxColors.onSurfaceVariant)
                    }
                    DropdownMenu(expanded = darkOpen, onDismissRequest = { darkOpen = false }) {
                        listOf("system", "light", "dark").forEach { m ->
                            DropdownMenuItem(text = { Text(ThemeMode.label(m)) }, onClick = {
                                ThemeMode.set(m); darkOpen = false; Stats.log("界面 深色模式 -> $m")
                            })
                        }
                    }
                }
                val dynSupported = android.os.Build.VERSION.SDK_INT >= 31
                SwitchRow("动态取色 (Material You)", ThemeMode.dynamicColor, enabled = dynSupported) { v ->
                    ThemeMode.setDynamic(v); Stats.log("界面 动态取色 -> $v")
                }
            }
        }

        // ===== 开发者工具 =====
        SectionHeader("开发者工具")
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                SwitchRow("显示当前活动", showCurAct) { v ->
                    showCurAct = v
                    Prefs.putBool("show_current_activity", v)
                    if (v) {
                        if (!android.provider.Settings.canDrawOverlays(ctx)) {
                            try {
                                AppOps.setOp(ctx.packageName, "SYSTEM_ALERT_WINDOW", "allow")
                            } catch (_: Throwable) {}
                        }
                        com.tomcat927.thanox.pro.core.CurrentActivityOverlayService.start(ctx)
                    } else {
                        com.tomcat927.thanox.pro.core.CurrentActivityOverlayService.stop(ctx)
                    }
                    Stats.log("开发者工具 显示当前活动 -> $v")
                }
                Text("在屏幕顶部悬浮显示系统当前顶层 Activity（pkg/activity）。需悬浮窗权限，读取依赖 Xposed 模块（Xposed.dumpsys）。官方为 system_server 级悬浮，本版为应用悬浮窗降级。",
                    fontSize = 11.sp, color = OxColors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp))
                Row(
                    Modifier.fillMaxWidth().clickable { showNetStats = true }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("网络统计", fontSize = 15.sp, color = OxColors.onSurface, modifier = Modifier.weight(1f))
                    Text("›", fontSize = 18.sp, color = OxColors.onSurfaceVariant)
                }
            }
        }

        // ===== 策略 =====
        SectionHeader("策略")
        val tplName = when {
            tplFlags.isEmpty() -> "无限制"
            tplFlags == setOf("allow_bg") -> "后台白名单"
            tplFlags == setOf("bgrestrict") -> "后台限制"
            tplFlags == setOf("task_clean", "bgrestrict") -> "强力限制"
            tplFlags == setOf("freeze") -> "冻结"
            else -> tplFlags.joinToString("+")
        }
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                SettingSwitch(Icons.Filled.Handyman, "启用自动配置", "为新安装的 App 自动套用所选模板配置", autoConfig) { v ->
                    autoConfig = v; Prefs.putBool(Prefs.KEY_AUTO_CONFIG, v); Stats.log("启用自动配置 -> $v")
                }
                SettingSwitch(Icons.Filled.Notifications, "显示通知", "自动套用模板后显示一条通知", tplNotify) { v ->
                    tplNotify = v; Prefs.putBool(Prefs.KEY_TEMPLATE_NOTIFY, v)
                }
                Row(Modifier.fillMaxWidth().clickable { showTpl = true }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Filled.Tune)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("模板设置", fontSize = 16.sp)
                        Text("当前模板：$tplName", fontSize = 11.sp, color = OxColors.onSurfaceVariant)
                    }
                    Text("›", fontSize = 18.sp, color = OxColors.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth().clickable { showTpl = true }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Filled.FormatListBulleted)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("配置模板", fontSize = 16.sp)
                        Text("查看/切换模板（$tplName）", fontSize = 11.sp, color = OxColors.onSurfaceVariant)
                    }
                    Text("›", fontSize = 18.sp, color = OxColors.onSurfaceVariant)
                }
            }
        }
        if (showTpl) {
            val presets = listOf(
                "无限制" to emptySet<String>(),
                "后台白名单" to setOf("allow_bg"),
                "后台限制" to setOf("bgrestrict"),
                "强力限制" to setOf("task_clean", "bgrestrict"),
                "冻结" to setOf("freeze")
            )
            AlertDialog(
                onDismissRequest = { showTpl = false },
                title = { Text("模板设置") },
                text = {
                    Column {
                        Text("选择新装 App 自动套用的模板：", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                        presets.forEach { (nm, fl) ->
                            Row(Modifier.fillMaxWidth().clickable {
                                tplFlags = fl; Prefs.setTemplateFlags(fl); Stats.log("模板设置 -> $nm"); showTpl = false
                            }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(nm, fontSize = 15.sp, modifier = Modifier.weight(1f))
                                Text(if (tplFlags == fl) "✓" else "", fontSize = 16.sp, color = OxColors.primary)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showTpl = false }) { Text("关闭") } }
            )
        }

        // ===== 本版扩展（非 Thanox 原版）=====
        SectionHeader("本版扩展（非 Thanox 原版）")
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Text("执行后端：$backend", fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = {
                    if (!ShizukuManager.hasPermission()) {
                        ShizukuManager.requestPermission { backend = backendLabelText(ctx) }
                    }
                    backend = backendLabelText(ctx)
                }) { Text("请求 Shizuku 授权 / 刷新", fontSize = 14.sp, color = OxColors.primary) }
            }
        }
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp)) {
                NavItem(Icons.Filled.Apps, "全部应用", "浏览 / 三方·系统筛选 / 应用集") { onNavigate(1) }
                NavItem(Icons.Filled.Bolt, "自动化", "锁屏清理 · 划卡即停 · 场景") { onNavigate(2) }
                NavItem(Icons.Filled.History, "运行记录", "事件日志") { onNavigate(3) }
                NavItem(Icons.Filled.Block, "后台运行限制", "禁止名单应用后台运行（Xposed）") { onNavigate(5) }
                NavItem(Icons.Filled.History, "自启详细记录", "允许/阻止的后台启动记录") { settingsSub = "startrecords" }
                NavItem(Icons.Filled.Delete, "任务清理设置", "跳过有通知/在播放音频/VPN 的应用") { settingsSub = "taskclean" }
                NavItem(Icons.Filled.History, "隐私记录", "伪装字段被读取的记录") { settingsSub = "cheatrecords" }
                NavItem(Icons.Filled.Lock, "应用锁解锁历史", "解锁/失败/拦截记录") { onNavigate(6) }
                NavItem(Icons.Filled.Notifications, "通知亮屏(按应用)", "仅名单应用通知点亮屏幕") { onNavigate(7) }
            }
        }
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                if (hookCounts.isEmpty()) {
                    Text("读取中…", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                } else {
                    hookCounts.forEach { (name, value) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text(value, fontSize = 14.sp, color = OxColors.primary)
                        }
                    }
                }
            }
        }

        // ===== 更新 =====
        SectionHeader("更新")
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("应用更新", fontSize = 15.sp)
                SwitchRow("自动检查更新", autoChk) { v -> autoChk = v; UpdateManager.setBool(ctx, UpdateManager.KEY_AUTO, v) }
                SwitchRow("更新直连（绕过系统代理）", directUp) { v -> directUp = v; UpdateManager.setBool(ctx, UpdateManager.KEY_DIRECT, v) }
                SwitchRow("下载完成通知", notifUp) { v -> notifUp = v; UpdateManager.setBool(ctx, UpdateManager.KEY_NOTIF, v) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        updateScope.launch {
                            upStatus = "检查中…"; upErr = false
                            val vc = currentVersionCode(ctx)
                            when (val r = withContext(Dispatchers.IO) { UpdateManager.checkForUpdate(ctx, vc) }) {
                                is UpdateManager.CheckResult.Found -> { upInfo = r.info; upStatus = "发现新版本 ${r.info.display()}（当前 ${currentVersionName(ctx)}）"; upErr = false }
                                UpdateManager.CheckResult.UpToDate -> { upInfo = null; upStatus = "已是最新（当前 ${currentVersionName(ctx)}）"; upErr = false }
                                is UpdateManager.CheckResult.Error -> { upInfo = null; upStatus = "检查失败：${r.reason}（请检查网络/代理/DNS）"; upErr = true }
                            }
                        }
                    }) { Text("检查更新", fontSize = 14.sp, color = OxColors.primary) }
                    if (upInfo != null) {
                        TextButton(onClick = {
                            updateScope.launch {
                                val info = upInfo ?: return@launch
                                upStatus = "下载中…"; upProgress = 0
                                suspend fun attempt(url: String, sha: String): Long? {
                                    if (url.isBlank()) return null
                                    val id = withContext(Dispatchers.IO) {
                                        UpdateDownloadManager.enqueue(ctx, url, sha, "Thanox ${info.display()}")
                                    }
                                    if (id <= 0) return null
                                    while (true) {
                                        val q = withContext(Dispatchers.IO) { UpdateDownloadManager.query(ctx, id) }
                                        val total = q["total"] as Long
                                        val bytes = q["bytes"] as Long
                                        if (total > 0) upProgress = ((bytes * 100) / total).toInt().coerceIn(0, 100)
                                        if (q["ready"] as Boolean) return id
                                        if ((q["status"] as Int) == DownloadManager.STATUS_FAILED) return null
                                        delay(700)
                                    }
                                }
                                var id = attempt(info.downloadUrl, info.sha256)
                                if (id == null && info.fallbackDownloadUrl.isNotBlank()) {
                                    upStatus = "主通道失败，试备用直连…"
                                    id = attempt(info.fallbackDownloadUrl, info.fallbackSha256)
                                }
                                if (id == null) { upStatus = "下载失败（主/备通道均不可用）"; return@launch }
                                withContext(Dispatchers.IO) { UpdateDownloadManager.processCompleted(ctx, id!!) }
                                upStatus = "下载完成·SHA 校验通过，准备安装"
                                upStatus = UpdateManager.installUpdate(ctx, UpdateDownloadManager.canonicalApk(ctx))
                            }
                        }) { Text("下载并安装", fontSize = 14.sp, color = OxColors.primary) }
                    }
                }
                if (upProgress in 1..99) Text("下载进度：$upProgress%", fontSize = 12.sp)
                if (upStatus.isNotBlank()) Text(upStatus, fontSize = 12.sp, color = if (upErr) OxColors.error else OxColors.primary)
                if (upInfo?.notes?.isNotBlank() == true) Text(upInfo!!.notes, fontSize = 12.sp, color = OxColors.onSurfaceVariant)
            }
        }

        // ===== 数据 / 迁移 =====
        SectionHeader("数据 / 迁移")
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("导入 / 导出", fontSize = 15.sp)
                Text(
                    "导出当前白名单/任务清理/后台启动名单 + 设置 + 场景为 JSON；或粘贴 JSON 后导入。",
                    fontSize = 12.sp, color = OxColors.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val backupFile = File(ctx.filesDir, "thanox_backup.json")
                    TextButton(onClick = {
                        val j = Backup.export()
                        ioText = j
                        msg = try {
                            backupFile.writeText(j)
                            "已导出到 files/thanox_backup.json"
                        } catch (e: Throwable) {
                            "写文件失败：${e.message}"
                        }
                    }) { Text("导出", fontSize = 14.sp, color = OxColors.primary) }
                    TextButton(onClick = {
                        val j = if (ioText.isNotBlank()) ioText
                        else if (backupFile.exists()) backupFile.readText() else ""
                        val ok = Backup.import(j)
                        if (ok) {
                            msg = "导入成功，正在重放规则…"
                            Thread {
                                val n = Rules.reapplyAll()
                                Stats.log("导入后重放 $n 个")
                            }.start()
                        } else {
                            msg = "导入失败：无可用 JSON"
                        }
                    }) { Text("导入", fontSize = 14.sp, color = OxColors.primary) }
                    TextButton(onClick = { copyToClipboard(ctx, ioText); msg = "已复制到剪贴板" }) { Text("复制", fontSize = 14.sp, color = OxColors.primary) }
                }
                OutlinedTextField(
                    value = ioText, onValueChange = { ioText = it },
                    label = { Text("JSON") }, minLines = 4, modifier = Modifier.fillMaxWidth()
                )
                if (msg.isNotBlank()) Text(msg, fontSize = 12.sp, color = OxColors.primary)
            }
        }

        // ===== 关于 =====
        SectionHeader("关于")
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("应用信息", fontSize = 16.sp)
                    Text("Thanox Pro ${appVersionLabel(ctx)} · com.tomcat927.thanox.pro", fontSize = 11.sp,
                        color = OxColors.onSurfaceVariant)
                    Text("纯 GitHub Actions 构建 · 无本地 Android 环境", fontSize = 11.sp,
                        color = OxColors.onSurfaceVariant)
                }
                NavItem(Icons.Filled.Flag, "群组", "加入交流群（GitHub Discussions）") {
                    try {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/tomcat927/thanox/discussions"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Throwable) {
                        copyToClipboard(ctx, "https://github.com/tomcat927/thanox/discussions"); toast = "已复制群组地址"
                    }
                }
                NavItem(Icons.Filled.Flag, "反馈建议", "打开 GitHub Issues 提交问题 / 建议") {
                    try {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/tomcat927/thanox/issues"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Throwable) {
                        copyToClipboard(ctx, "https://github.com/tomcat927/thanox/issues"); toast = "已复制 Issues 地址"
                    }
                }
                NavItem(Icons.Filled.Info, "复制诊断信息", "版本 / 包名 / 机型 / Android 版本（反馈时附上）") {
                    val diag = "Thanox Pro ${appVersionLabel(ctx)} · com.tomcat927.thanox.pro\n" +
                        "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})"
                    copyToClipboard(ctx, diag); toast = "已复制诊断信息"
                }
                NavItem(Icons.Filled.Info, "开放源代码许可", "第三方开源组件许可（Apache-2.0 等）") { showLicenses = true }
                NavItem(Icons.Filled.Flag, "GitHub 仓库", "github.com/tomcat927/thanox") {
                    copyToClipboard(ctx, "https://github.com/tomcat927/thanox"); toast = "已复制仓库地址"
                }
                NavItem(Icons.Filled.History, "历史版本", "查看当前版本信息与 GitHub Releases") { showHistory = true }
                NavItem(Icons.Filled.SettingsBackupRestore, "从官方备份导入(ZIP)", "选择官方 Thanox 备份包，解析并导入各功能名单") {
                    officialImportLauncher.launch(arrayOf("*/*"))
                }
                NavItem(Icons.Filled.SettingsBackupRestore, "导出官方格式备份(ZIP)", "导出各功能名单为官方 Thanox 备份格式(ZIP)，可再导入/恢复") {
                    val ts = SimpleDateFormat("yyyyMMddHHmmss", Locale.getDefault()).format(Date())
                    exportOfficialLauncher.launch("Thanox-Backup-$ts.zip")
                }
                if (importMsg.isNotBlank()) Text("导入结果：$importMsg", fontSize = 12.sp,
                    color = OxColors.primary, modifier = Modifier.padding(vertical = 6.dp))
                if (toast.isNotBlank()) Text(toast, fontSize = 12.sp, color = OxColors.primary,
                    modifier = Modifier.padding(bottom = 6.dp))
            }
        }

        // ===== 开发者 =====
        SectionHeader("开发者")
        OxCard(tonal = true) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp)) {
                NavItem(Icons.Filled.History, "导出日志", "导出运行日志到文件（SAF）") { exportLauncher.launch("thanox-log.txt") }
                NavItem(Icons.Filled.Info, "显示当前活动", "读取当前前台 Activity（dumpsys）") {
                    updateScope.launch {
                        devActivity = withContext(Dispatchers.IO) {
                            val o = Xposed.dumpsys("activity", "activities") ?: ""
                            Regex("topResumedActivity[^\\n]*").find(o)?.value ?: "未取到"
                        }
                        devShowActivity = true
                    }
                }
                NavItem(Icons.Filled.Bolt, "流量详情", "打开系统数据使用详情") {
                    try { ctx.startActivity(Intent("android.settings.DATA_USAGE_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
                }
                DisabledRow(Icons.Filled.Tune, "新版权限管理", "本版不提供（官方开发者项）")
                DisabledRow(Icons.Filled.FormatListBulleted, "Test New home screen", "本版不提供（官方开发者项）")
            }
        }
    }

    if (showGuide) {
        AlertDialog(
            onDismissRequest = { showGuide = false },
            title = { Text("使用指导") },
            text = {
                Text(
                    "1. 安装 Xposed 框架（LSPosed/Vector）并启用本模块、作用域勾选「系统框架」；设置页后端状态应显示「Xposed hook」。\n" +
                        "2. 首页「一键加速」清理后台第三方进程。\n" +
                        "3. 「后台运行」开关=加入白名单（允许后台/免清理）；「任务清理」=划卡后清其后台。\n" +
                        "4. 应用详情可对单个应用设后台/冻结/停用。\n" +
                        "5. 深度专有能力（移花接木、乖巧模式等）本版不做（UI 标注「不支持」）；策略模板（启用自动配置）已支持最小可用。"
                )
            },
            confirmButton = { TextButton(onClick = { showGuide = false }) { Text("知道了") } }
        )
    }

    if (devShowActivity) {
        AlertDialog(
            onDismissRequest = { devShowActivity = false },
            title = { Text("当前活动") },
            text = { Text(devActivity) },
            confirmButton = { TextButton(onClick = { devShowActivity = false }) { Text("知道了") } }
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            title = { Text("开放源代码许可") },
            text = {
                Text(
                    "• AndroidX / Jetpack Compose — Apache-2.0\n" +
                        "• Kotlin / kotlinx.coroutines — Apache-2.0\n" +
                        "• Material Components — Apache-2.0\n" +
                        "• Xposed API 82 — Apache-2.0\n" +
                        "• org.json — Android 平台内置"
                )
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text("知道了") } }
        )
    }

    if (showNetStats) {
        NetStatsDialog(onClose = { showNetStats = false })
    }

    if (showFeedback) {
        AlertDialog(
            onDismissRequest = { showFeedback = false },
            title = { Text("反馈") },
            text = {
                Column {
                    Text("反馈建议请附运行日志/诊断信息以便定位问题。",
                        fontSize = 12.sp, color = OxColors.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp))
                    TextButton(onClick = {
                        copyToClipboard(ctx, "https://github.com/tomcat927/thanox/issues")
                        toast = "已复制 Issues 地址"; showFeedback = false
                    }) { Text("复制 GitHub Issues 地址") }
                    TextButton(onClick = {
                        val fmt = java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.getDefault())
                        val t = com.tomcat927.thanox.pro.core.Stats.recent()
                            .joinToString("\n") { fmt.format(java.util.Date(it.first)) + "  " + it.second }
                            .ifBlank { "(无运行记录)" }
                        copyToClipboard(ctx, t); toast = "已复制运行日志"; showFeedback = false
                    }) { Text("复制运行日志") }
                    TextButton(onClick = {
                        val diag = "Thanox Pro ${appVersionLabel(ctx)} · com.tomcat927.thanox.pro\n" +
                            "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})"
                        copyToClipboard(ctx, diag); toast = "已复制诊断信息"; showFeedback = false
                    }) { Text("复制诊断信息") }
                }
            },
            confirmButton = { TextButton(onClick = { showFeedback = false }) { Text("关闭") } }
        )
    }

    if (showHistory) {
        AlertDialog(
            onDismissRequest = { showHistory = false },
            title = { Text("历史版本") },
            text = { Text("当前版本：${appVersionLabel(ctx)}\ncom.tomcat927.thanox.pro\n\n更多版本请见 GitHub Releases。") },
            confirmButton = {
                TextButton(onClick = {
                    showHistory = false
                    try {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/tomcat927/thanox/releases"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Throwable) { copyToClipboard(ctx, "https://github.com/tomcat927/thanox/releases"); toast = "已复制 Releases 地址" }
                }) { Text("打开 Releases") }
            },
            dismissButton = { TextButton(onClick = { showHistory = false }) { Text("关闭") } }
        )
    }
}

private fun fmtBytes(b: Long): String {
    if (b < 0) return "不可用"
    val mb = b / 1024.0 / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1 -> String.format(java.util.Locale.US, "%.2f GB", gb)
        mb >= 1 -> String.format(java.util.Locale.US, "%.1f MB", mb)
        else -> String.format(java.util.Locale.US, "%.0f KB", b / 1024.0)
    }
}

/** 开发者工具「网络统计」(降级)：TrafficStats 设备级/移动网络累计收发；可刷新。官方为按应用实时跟踪。 */
@Composable
private fun NetStatsDialog(onClose: () -> Unit) {
    var tick by remember { mutableStateOf(0) }
    val rx = remember(tick) { android.net.TrafficStats.getTotalRxBytes() }
    val tx = remember(tick) { android.net.TrafficStats.getTotalTxBytes() }
    val mrx = remember(tick) { android.net.TrafficStats.getMobileRxBytes() }
    val mtx = remember(tick) { android.net.TrafficStats.getMobileTxBytes() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("网络统计") },
        text = {
            Column {
                Text("总接收：${fmtBytes(rx)}", fontSize = 14.sp)
                Text("总发送：${fmtBytes(tx)}", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                Text("移动接收：${fmtBytes(mrx)}", fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                Text("移动发送：${fmtBytes(mtx)}", fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                Text("（自开机累计，设备级；官方为按应用实时流量跟踪的降级实现）",
                    fontSize = 11.sp, color = OxColors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp))
            }
        },
        confirmButton = { TextButton(onClick = { tick++ }) { Text("刷新") } },
        dismissButton = { TextButton(onClick = onClose) { Text("关闭") } }
    )
}
