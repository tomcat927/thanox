package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Freeze
import com.tomcat927.thanox.pro.core.LaunchRules
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.PrivacyRecords
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.Shell
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CFaded = Color(0xFFB6BCCB)

@Composable
fun AppConfigScreen(pkg: String, label: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var bg by remember { mutableStateOf(false) }
    var any by remember { mutableStateOf(false) }
    var wake by remember { mutableStateOf(false) }
    var standby by remember { mutableStateOf(false) }
    var suspended by remember { mutableStateOf(false) }
    var disabled by remember { mutableStateOf(false) }
    var inAllow by remember { mutableStateOf(false) }
    var inTaskClean by remember { mutableStateOf(false) }
    var inBootAllow by remember { mutableStateOf(false) }
    var inWatch by remember { mutableStateOf(false) }
    var inHide by remember { mutableStateOf(false) }
    var inNotifWake by remember { mutableStateOf(false) }
    var inFreeze by remember { mutableStateOf(false) }
    var openAppSetting by remember { mutableStateOf(LaunchRules.SETTING_ALLOW) }
    var allowListCount by remember { mutableStateOf(0) }
    var showAllowList by remember { mutableStateOf(false) }
    var showOpenAppDialog by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var confirmDisable by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showStartRecords by remember { mutableStateOf(false) }
    var showCheatRecords by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var mgmt by remember { mutableStateOf<String?>(null) }
    var clipBlock by remember { mutableStateOf(false) }
    var camBlock by remember { mutableStateOf(false) }
    var micBlock by remember { mutableStateOf(false) }
    var locBlock by remember { mutableStateOf(false) }
    var contactsBlock by remember { mutableStateOf(false) }
    var smsBlock by remember { mutableStateOf(false) }
    var callLogBlock by remember { mutableStateOf(false) }
    var callPhoneBlock by remember { mutableStateOf(false) }
    var pkgQueryBlock by remember { mutableStateOf(false) }
    var jobBlock by remember { mutableStateOf(false) }
    var deviceSpoof by remember { mutableStateOf(false) }
    var androidIdSpoof by remember { mutableStateOf(false) }
    var serialSpoof by remember { mutableStateOf(false) }
    var sensorBlock by remember { mutableStateOf(false) }

    val versionStr = remember(pkg) {
        try {
            val pi = ctx.packageManager.getPackageInfo(pkg, 0)
            val vc = if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
            "版本 ${pi.versionName ?: "-"} ($vc)"
        } catch (e: Throwable) { "" }
    }

    val infoLines = remember(pkg) {
        try {
            val pm = ctx.packageManager
            val pi = pm.getPackageInfo(pkg, 0)
            val ai = pi.applicationInfo
            val df = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
            val inst = try {
                if (android.os.Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName else pm.getInstallerPackageName(pkg)
            } catch (e: Throwable) { null }
            listOf(
                "包名：$pkg",
                "UID：${ai?.uid ?: "-"}",
                "目标 SDK：${ai?.targetSdkVersion ?: "-"}",
                "安装来源：${inst ?: "未知"}",
                "安装时间：${df.format(java.util.Date(pi.firstInstallTime))}",
                "更新时间：${df.format(java.util.Date(pi.lastUpdateTime))}"
            )
        } catch (e: Throwable) { emptyList<String>() }
    }

    suspend fun refresh() {
        withContext(Dispatchers.IO) {
            LaunchRules.migrateLegacy()
            bg = AppOps.readOp(pkg, "RUN_IN_BACKGROUND").contains("ignore")
            any = AppOps.readOp(pkg, "RUN_ANY_IN_BACKGROUND").contains("ignore")
            wake = AppOps.readOp(pkg, "WAKE_LOCK").contains("ignore")
            val b = AppOps.readBucket(pkg)
            standby = b.contains("restricted") || b.trim().contains("45")
            suspended = AppOps.isSuspended(pkg)
            disabled = AppOps.isDisabled(pkg)
            inAllow = Prefs.allow().contains(pkg)
            inTaskClean = Prefs.taskClean().contains(pkg)
            inBootAllow = !Rules.bootBlocked().contains(pkg)
            inFreeze = Prefs.freeze().contains(pkg)
            openAppSetting = LaunchRules.settingOf(pkg)
            allowListCount = LaunchRules.allowListOf(pkg).size
            inWatch = try { Shell.exec("grep -qxF '$pkg' /data/system/thanox/watch_apps 2>/dev/null && echo 1 || echo 0").contains("1") } catch (_: Throwable) { false }
            inHide = try { Shell.exec("grep -qxF '$pkg' /data/system/thanox/hide_apps 2>/dev/null && echo 1 || echo 0").contains("1") } catch (_: Throwable) { false }
            inNotifWake = try { Shell.exec("grep -qxF '$pkg' /data/system/thanox/notif_wake_apps 2>/dev/null && echo 1 || echo 0").contains("1") } catch (_: Throwable) { false }
            clipBlock = AppOps.readOp(pkg, "READ_CLIPBOARD").contains("ignore")
            camBlock = AppOps.readOp(pkg, "CAMERA").contains("ignore")
            micBlock = AppOps.readOp(pkg, "RECORD_AUDIO").contains("ignore")
            locBlock = AppOps.readOp(pkg, "COARSE_LOCATION").contains("ignore")
            contactsBlock = AppOps.readOp(pkg, "READ_CONTACTS").contains("ignore")
            smsBlock = AppOps.readOp(pkg, "READ_SMS").contains("ignore")
            callLogBlock = AppOps.readOp(pkg, "READ_CALL_LOG").contains("ignore")
            callPhoneBlock = AppOps.readOp(pkg, "CALL_PHONE").contains("ignore")
            pkgQueryBlock = try { Shell.exec("grep -qxF '$pkg' /data/system/thanox/pkg_query_block 2>/dev/null && echo 1 || echo 0").contains("1") } catch (_: Throwable) { false }
            jobBlock = try { Shell.exec("grep -qxF '$pkg' /data/system/thanox/job_block 2>/dev/null && echo 1 || echo 0").contains("1") } catch (_: Throwable) { false }
            deviceSpoof = try { val c = Shell.exec("settings get global thanox_device_spoof").trim(); c != "null" && c.split(',').map { it.trim() }.contains(pkg) } catch (_: Throwable) { false }
            sensorBlock = try { val c = Shell.exec("settings get global thanox_sensor_block").trim(); c != "null" && c.split(',').map { it.trim() }.contains(pkg) } catch (_: Throwable) { false }
            androidIdSpoof = try {
                val c = Shell.exec("getprop thanox.androidid_spoof").trim()
                c.isNotBlank() && c.split(',').map { it.trim() }.contains(pkg)
            } catch (_: Throwable) { false }
            serialSpoof = try {
                val c = Shell.exec("getprop thanox.serial_spoof").trim()
                c.isNotBlank() && c.split(',').map { it.trim() }.contains(pkg)
            } catch (_: Throwable) { false }
        }
    }
    LaunchedEffect(pkg) { refresh() }

    if (mgmt != null) {
        ComponentManagerScreen(pkg, label, mgmt!!, onBack = { mgmt = null })
        return
    }

    if (showStartRecords) {
        StartRecordsScreen(onBack = { showStartRecords = false }, targetPkg = pkg, targetLabel = label)
        return
    }

    if (showCheatRecords) {
        CheatRecordsScreen(onBack = { showCheatRecords = false })
        return
    }

    if (showAllowList) {
        LaunchAllowListScreen(pkg, label, onBack = { showAllowList = false; scope.launch { refresh() } })
        return
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface) }
            Text(label, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 2.dp))
            Box {
                TextButton(onClick = { showMenu = true }) { Text("⋮", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface) }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text("应用详细信息") }, onClick = {
                        showMenu = false; showInfo = true
                    })
                    DropdownMenuItem(text = { Text("复制包名") }, onClick = {
                        copyToClipboard(ctx, pkg); status = "已复制包名"; showMenu = false
                    })
                    DropdownMenuItem(text = { Text("打开应用") }, onClick = {
                        status = if (AppOps.launch(ctx, pkg)) "已请求打开" else "打开失败"; showMenu = false
                    })
                    DropdownMenuItem(text = { Text("强制停止") }, onClick = {
                        showMenu = false
                        scope.launch {
                            withContext(Dispatchers.IO) { AppOps.forceStop(listOf(pkg)) }
                            Stats.log("详情强停 $pkg"); status = "已强停"; refresh()
                        }
                    })
                    DropdownMenuItem(text = { Text("系统应用信息") }, onClick = {
                        showMenu = false
                        try {
                            ctx.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.parse("package:$pkg")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Throwable) {}
                    })
                    DropdownMenuItem(text = { Text("卸载应用") }, onClick = {
                        showMenu = false
                        try {
                            ctx.startActivity(
                                android.content.Intent(android.content.Intent.ACTION_DELETE,
                                    android.net.Uri.parse("package:$pkg")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Throwable) { status = "无法发起卸载" }
                    })
                }
            }
        }

        Section("应用信息")
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFEDEFF6)), contentAlignment = Alignment.Center) {
                val ic = remember(pkg) { loadAppIcon(ctx, pkg) }
                if (ic != null) Image(bitmap = ic, contentDescription = label, modifier = Modifier.size(48.dp))
                else Text(label.take(1), fontSize = 22.sp)
            }
            Spacer(Modifier.width(16.dp))
            Text(label, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }

        // Thanox 顺序：后台启动 → 后台运行 → 任务清理 → 隐匿 → 受监视的应用 → 通知亮屏
        Section("配置项")
        NavRow(
            "自启详细记录",
            "查看该应用被允许/阻止的后台启动记录（方法、来源、时间）"
        ) { showStartRecords = true }
        Item("后台启动", "关闭后禁止该应用后台自启（广播/服务/Provider，需 Xposed 模块生效）；默认允许", inBootAllow) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    val b = Rules.bootBlocked()
                    if (v) b.remove(pkg) else b.add(pkg)
                    Rules.setBootBlocked(b)
                }
                inBootAllow = v
                Stats.log("详情 后台启动 ${pkg} -> ${if (v) "允许" else "禁止"}")
                status = "后台启动 -> ${if (v) "允许" else "禁止"}"
            }
        }
        Item("后台运行", "「后台运行」开关打开后，屏幕熄灭后会进行一次进程清理；勾选的应用锁屏后可以继续运行，也就是说锁屏清理时不清理这些应用，另外在执行一键加速（清理下面没勾选的应用的后台）时也保留这些应用", inAllow) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    val s = Prefs.allow(); if (v) s.add(pkg) else s.remove(pkg); Prefs.setAllow(s)
                    if (v) {
                        AppOps.setOp(pkg, "RUN_IN_BACKGROUND", "allow")
                        AppOps.setOp(pkg, "RUN_ANY_IN_BACKGROUND", "allow")
                        AppOps.setOp(pkg, "WAKE_LOCK", "allow")
                        AppOps.setStandby(pkg, "active")
                    } else {
                        AppOps.setOp(pkg, "RUN_IN_BACKGROUND", "default")
                        AppOps.setOp(pkg, "RUN_ANY_IN_BACKGROUND", "default")
                    }
                }
                status = "后台运行 -> ${if (v) "允许(白名单)" else "不保护"}"; refresh()
            }
        }
        Item("任务清理", "对选中的应用生效，清除最近任务后同时清理应用后台", inTaskClean) { v ->
            val t = Prefs.taskClean()
            if (v) t.add(pkg) else t.remove(pkg)
            Prefs.setTaskClean(t)
            inTaskClean = t.contains(pkg)
            Stats.log("详情 任务清理 ${pkg} -> $v"); status = "任务清理 -> $v"
        }
        Item("隐匿", if (inHide) "已隐藏（对其他应用不可见；Xposed）" else "默认", inHide) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    if (v) Shell.exec("mkdir -p /data/system/thanox; touch /data/system/thanox/hide_apps; grep -qxF '$pkg' /data/system/thanox/hide_apps || echo $pkg >> /data/system/thanox/hide_apps; chmod 644 /data/system/thanox/hide_apps")
                    else Shell.exec("touch /data/system/thanox/hide_apps; grep -vxF '$pkg' /data/system/thanox/hide_apps > /data/system/thanox/hide_apps.tmp 2>/dev/null; mv /data/system/thanox/hide_apps.tmp /data/system/thanox/hide_apps; chmod 644 /data/system/thanox/hide_apps")
                }
                inHide = v; Stats.log("详情 隐匿 ${pkg} -> $v"); status = "隐匿 -> $v"
            }
        }
        Item("受监视的应用", "应用使用某些权限(相机/定位/通讯录等)时发出提醒（Xposed）", inWatch) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    if (v) Shell.exec("mkdir -p /data/system/thanox; touch /data/system/thanox/watch_apps; grep -qxF '$pkg' /data/system/thanox/watch_apps || echo $pkg >> /data/system/thanox/watch_apps; chmod 644 /data/system/thanox/watch_apps")
                    else Shell.exec("touch /data/system/thanox/watch_apps; grep -vxF '$pkg' /data/system/thanox/watch_apps > /data/system/thanox/watch_apps.tmp 2>/dev/null; mv /data/system/thanox/watch_apps.tmp /data/system/thanox/watch_apps; chmod 644 /data/system/thanox/watch_apps")
                }
                inWatch = v
                Stats.log("详情 受监视 ${pkg} -> $v"); status = "受监视 -> $v"
            }
        }
        Item("通知亮屏", "", inNotifWake) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    if (v) Shell.exec("mkdir -p /data/system/thanox; touch /data/system/thanox/notif_wake_apps; grep -qxF '$pkg' /data/system/thanox/notif_wake_apps || echo $pkg >> /data/system/thanox/notif_wake_apps; chmod 644 /data/system/thanox/notif_wake_apps")
                    else Shell.exec("touch /data/system/thanox/notif_wake_apps; grep -vxF '$pkg' /data/system/thanox/notif_wake_apps > /data/system/thanox/notif_wake_apps.tmp 2>/dev/null; mv /data/system/thanox/notif_wake_apps.tmp /data/system/thanox/notif_wake_apps; chmod 644 /data/system/thanox/notif_wake_apps")
                }
                inNotifWake = v; Stats.log("详情 通知亮屏 ${pkg} -> $v"); status = "通知亮屏 -> $v"
            }
        }

        DisabledInfo("卡片模糊", "给最近任务卡片加上模糊效果（需 Xposed/Recents hook，本版不支持）")
        DisabledInfo("乖巧模式", "应用回到后台自动停止所有服务或使其处于待机（需 Xposed，本版不支持）")

        Section("冻结")
        Item("智能冻结", "把不常用的应用冻结起来（加入智能冻结列表）", inFreeze) { v ->
            val f = Prefs.freeze(); if (v) f.add(pkg) else f.remove(pkg); Prefs.setFreeze(f)
            inFreeze = v; Stats.log("详情 智能冻结 ${pkg} -> $v"); status = "智能冻结 -> $v"
        }
        DisabledInfo("活检解冻（DOL）", "检测到应用启动请求后自动解冻该应用（需 Xposed，本版不支持）")

        NavRow(
            "打开其他应用",
            buildString {
                append(LaunchRules.settingLabel(openAppSetting))
                when (openAppSetting) {
                    LaunchRules.SETTING_ALLOW_LISTED -> append("（$allowListCount 个允许目标）")
                    LaunchRules.SETTING_ASK, LaunchRules.SETTING_IGNORE ->
                        append("（本版无悬浮询问窗，按阻止并记录；需 Xposed）")
                }
            }
        ) { showOpenAppDialog = true }
        if (openAppSetting == LaunchRules.SETTING_ALLOW_LISTED) {
            NavRow(
                "允许列表（$allowListCount 个目标）",
                "只允许该应用启动白名单内的目标应用（对齐官方 AllowList）"
            ) { showAllowList = true }
        }

        Section("隐私")
        Item("禁止读取剪贴板", "系统级拦截该应用读取剪贴板（READ_CLIPBOARD=ignore，无需Xposed）", clipBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "READ_CLIPBOARD", if (v) "ignore" else "allow") }
                clipBlock = v; Stats.log("详情 剪贴板拦截 $pkg -> $v"); status = "剪贴板拦截 -> $v"
            }
        }
        Item("禁止使用相机", "系统级拦截相机权限（CAMERA=ignore，无需Xposed）", camBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "CAMERA", if (v) "ignore" else "allow") }
                camBlock = v; Stats.log("详情 相机拦截 $pkg -> $v"); status = "相机拦截 -> $v"
            }
        }
        Item("禁止录音", "系统级拦截麦克风（RECORD_AUDIO=ignore，无需Xposed）", micBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "RECORD_AUDIO", if (v) "ignore" else "allow") }
                micBlock = v; Stats.log("详情 录音拦截 $pkg -> $v"); status = "录音拦截 -> $v"
            }
        }
        Item("禁止定位", "系统级拦截定位（COARSE/FINE_LOCATION=ignore，无需Xposed）", locBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    AppOps.setOp(pkg, "COARSE_LOCATION", if (v) "ignore" else "allow")
                    AppOps.setOp(pkg, "FINE_LOCATION", if (v) "ignore" else "allow")
                }
                locBlock = v; Stats.log("详情 定位拦截 $pkg -> $v"); status = "定位拦截 -> $v"
            }
        }
        Item("禁止读取联系人", "系统级拦截通讯录读取（READ_CONTACTS=ignore，无需Xposed）", contactsBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "READ_CONTACTS", if (v) "ignore" else "allow") }
                contactsBlock = v; Stats.log("详情 联系人拦截 $pkg -> $v"); status = "联系人拦截 -> $v"
            }
        }
        Item("禁止读取短信", "系统级拦截短信读取（READ_SMS=ignore，无需Xposed）", smsBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "READ_SMS", if (v) "ignore" else "allow") }
                smsBlock = v; Stats.log("详情 短信拦截 $pkg -> $v"); status = "短信拦截 -> $v"
            }
        }
        Item("禁止读取通话记录", "系统级拦截通话记录读取（READ_CALL_LOG=ignore，无需Xposed）", callLogBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "READ_CALL_LOG", if (v) "ignore" else "allow") }
                callLogBlock = v; Stats.log("详情 通话记录拦截 $pkg -> $v"); status = "通话记录拦截 -> $v"
            }
        }
        Item("禁止拨打电话", "系统级拦截拨打电话（CALL_PHONE=ignore，无需Xposed）", callPhoneBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "CALL_PHONE", if (v) "ignore" else "allow") }
                callPhoneBlock = v; Stats.log("详情 拨打电话拦截 $pkg -> $v"); status = "拨打电话拦截 -> $v"
            }
        }
        Item("禁止包查询（隐藏已装应用）", "对本应用隐藏系统已装应用列表（system_server hook，需 Xposed 生效）", pkgQueryBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    if (v) {
                        Shell.exec("mkdir -p /data/system/thanox; touch /data/system/thanox/pkg_query_block; grep -qxF '$pkg' /data/system/thanox/pkg_query_block || echo $pkg >> /data/system/thanox/pkg_query_block; chmod 644 /data/system/thanox/pkg_query_block")
                    } else {
                        Shell.exec("touch /data/system/thanox/pkg_query_block; grep -vxF '$pkg' /data/system/thanox/pkg_query_block > /data/system/thanox/pkg_query_block.tmp 2>/dev/null; mv /data/system/thanox/pkg_query_block.tmp /data/system/thanox/pkg_query_block; chmod 644 /data/system/thanox/pkg_query_block")
                    }
                }
                pkgQueryBlock = v; Stats.log("详情 包查询拦截 $pkg -> $v"); status = "包查询拦截 -> $v"
            }
        }
        Item("伪装设备标识（IMEI/IMSI）", "对该应用伪造 IMEI/IMSI（hook com.android.phone；需 Xposed 且模块作用域含 com.android.phone）", deviceSpoof) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    PrivacyRecords.ensure()
                    val cur = Shell.exec("settings get global thanox_device_spoof").trim()
                    val s = if (cur == "null" || cur.isBlank()) linkedSetOf()
                        else cur.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toCollection(linkedSetOf())
                    if (v) s.add(pkg) else s.remove(pkg)
                    val nv = s.joinToString(",")
                    if (nv.isBlank()) Shell.exec("settings delete global thanox_device_spoof")
                    else Shell.exec("settings put global thanox_device_spoof $nv")
                }
                deviceSpoof = v; Stats.log("详情 设备伪装 $pkg -> $v"); status = "设备伪装 -> $v"
            }
        }
        Item("伪装 Android ID", "对该应用伪造 ANDROID_ID（hook SettingsProvider；需 Xposed 且作用域含 com.android.providers.settings）", androidIdSpoof) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    PrivacyRecords.ensure()
                    val cur = Shell.exec("getprop thanox.androidid_spoof").trim()
                    val s = cur.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toCollection(linkedSetOf())
                    if (v) s.add(pkg) else s.remove(pkg)
                    val nv = s.joinToString(",")
                    if (nv.isBlank()) Shell.exec("setprop thanox.androidid_spoof ''") else Shell.exec("setprop thanox.androidid_spoof $nv")
                }
                androidIdSpoof = v; Stats.log("详情 Android ID 伪装 $pkg -> $v"); status = "Android ID 伪装 -> $v"
            }
        }
        Item("伪装设备序列号", "对该应用伪造 getSerial 序列号（hook DeviceIdentifiersPolicyService；需 Xposed 且作用域含 android）", serialSpoof) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    PrivacyRecords.ensure()
                    val cur = Shell.exec("getprop thanox.serial_spoof").trim()
                    val s = cur.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toCollection(linkedSetOf())
                    if (v) s.add(pkg) else s.remove(pkg)
                    val nv = s.joinToString(",")
                    if (nv.isBlank()) Shell.exec("setprop thanox.serial_spoof ''") else Shell.exec("setprop thanox.serial_spoof $nv")
                }
                serialSpoof = v; Stats.log("详情 序列号伪装 $pkg -> $v"); status = "序列号伪装 -> $v"
            }
        }
        NavRow("隐私记录", "查看伪装字段被读取的记录（Android ID / IMEI / 序列号）") { showCheatRecords = true }
        DisabledInfo("权限管理", "记录/查看该应用的权限使用（见 设置·隐私→权限管理）")
        DisabledInfo("最近任务", "最近任务卡片管理（需 Xposed/Recents）")
        Item("关闭传感器", "阻止该应用注册/查询传感器（需 Xposed，且模块作用域含该应用）", sensorBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    val cur = Shell.exec("settings get global thanox_sensor_block").trim()
                    val s = if (cur == "null" || cur.isBlank()) linkedSetOf()
                        else cur.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toCollection(linkedSetOf())
                    if (v) s.add(pkg) else s.remove(pkg)
                    val nv = s.joinToString(",")
                    if (nv.isBlank()) Shell.exec("settings delete global thanox_sensor_block")
                    else Shell.exec("settings put global thanox_sensor_block $nv")
                }
                sensorBlock = v; Stats.log("详情 关闭传感器 $pkg -> $v"); status = "关闭传感器 -> $v"
            }
        }

        Section("管理")
        NavRow("活动管理", "组件级 Activity 禁用（系统 IFW，root 生效，无需 Xposed）") { mgmt = "activity" }
        NavRow("服务管理", "组件级 Service 禁用（系统 IFW，root 生效，无需 Xposed）") { mgmt = "service" }
        NavRow("广播接收器管理", "组件级 BroadcastReceiver 禁用（系统 IFW，root 生效，无需 Xposed）") { mgmt = "receiver" }
        NavRow("内容提供者管理", "组件级 ContentProvider 禁用（系统 IFW，root 生效，无需 Xposed）") { mgmt = "provider" }

        Section("保护")
        DisabledInfo("阻止卸载", "阻止该应用被卸载（需 Xposed/设备管理，本版不支持）")
        DisabledInfo("阻止清除数据", "阻止清除该应用数据（需 Xposed/设备管理，本版不支持）")

        Section("通知中心")
        DisabledInfo("通知编辑", "编辑该应用通知（需 Xposed/未接入）")

        Section("高级 AppOps")
        Item("禁止系统 Job 调度", "阻止系统调度该应用的 JobScheduler 任务（system_server hook，需 Xposed 生效）", jobBlock) { v ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    if (v) {
                        Shell.exec("mkdir -p /data/system/thanox; touch /data/system/thanox/job_block; grep -qxF '$pkg' /data/system/thanox/job_block || echo $pkg >> /data/system/thanox/job_block; chmod 644 /data/system/thanox/job_block")
                    } else {
                        Shell.exec("touch /data/system/thanox/job_block; grep -vxF '$pkg' /data/system/thanox/job_block > /data/system/thanox/job_block.tmp 2>/dev/null; mv /data/system/thanox/job_block.tmp /data/system/thanox/job_block; chmod 644 /data/system/thanox/job_block")
                    }
                }
                jobBlock = v; Stats.log("详情 Job拦截 $pkg -> $v"); status = "Job拦截 -> $v"
            }
        }
        Item("后台任意", "常驻后台 / 关联启动（RUN_ANY_IN_BACKGROUND）", any) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "RUN_ANY_IN_BACKGROUND", if (v) "ignore" else "default") }
                status = "后台任意 -> ${if (v) "忽略" else "默认"}"; refresh()
            }
        }
        Item("唤醒锁", "允许持有唤醒锁（关闭=忽略）", wake) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "WAKE_LOCK", if (v) "ignore" else "allow") }
                status = "唤醒锁 -> ${if (v) "忽略" else "允许"}"; refresh()
            }
        }
        Item("待机桶受限", "把应用限制到受限待机桶", standby) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setStandby(pkg, if (v) "restricted" else "active") }
                status = "待机桶 -> ${if (v) "restricted" else "active"}"; refresh()
            }
        }
        Item("冻结", if (suspended) "已冻结（pm suspend）" else "应用已启用", suspended) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { if (v) Freeze.freeze(pkg) else Freeze.unfreeze(pkg) }
                Stats.log("详情 冻结 ${pkg} -> $v"); status = "冻结 -> $v"; refresh()
            }
        }
        Item("停用应用", "pm disable-user（可在此启用）", disabled) { v ->
            if (v) confirmDisable = true else scope.launch {
                withContext(Dispatchers.IO) { AppOps.enableApp(pkg) }
                Stats.log("详情 启用 ${pkg}"); status = "已启用"; refresh()
            }
        }

        Section("操作")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch { withContext(Dispatchers.IO) { AppOps.forceStop(listOf(pkg)) }; Stats.log("详情强停 $pkg"); status = "已强停"; refresh() }
            }) { Text("强停") }
            Button(onClick = { status = if (AppOps.launch(ctx, pkg)) "已请求打开" else "打开失败" }) { Text("打开") }
            Button(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        val s = Prefs.allow(); s.add(pkg); Prefs.setAllow(s)
                        AppOps.setOp(pkg, "RUN_IN_BACKGROUND", "allow")
                        AppOps.setOp(pkg, "RUN_ANY_IN_BACKGROUND", "allow")
                        AppOps.setOp(pkg, "WAKE_LOCK", "allow")
                        AppOps.setStandby(pkg, "active")
                    }
                    Stats.log("详情 允许后台 $pkg"); status = "已允许后台（加入白名单）"; refresh()
                }
            }) { Text("允许后台") }
            Button(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        val s = Prefs.allow(); s.remove(pkg); Prefs.setAllow(s)
                        AppOps.setOp(pkg, "RUN_IN_BACKGROUND", "default")
                        AppOps.setOp(pkg, "RUN_ANY_IN_BACKGROUND", "default")
                    }
                    Stats.log("详情 取消允许 $pkg"); status = "已取消允许（移出白名单）"; refresh()
                }
            }) { Text("取消允许") }
        }
        if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = Color(0xFF6B5B95),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
        Spacer(Modifier.size(8.dp))
    }

    if (confirmDisable) {
        AlertDialog(
            onDismissRequest = { confirmDisable = false },
            title = { Text("停用应用？") },
            text = { Text("将执行 pm disable-user 停用 $pkg，可在此启用；系统关键应用已受保护。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisable = false
                    scope.launch {
                        withContext(Dispatchers.IO) { AppOps.disableApp(pkg) }
                        Stats.log("详情 停用 $pkg"); status = "已请求停用"; refresh()
                    }
                }) { Text("停用") }
            },
            dismissButton = { TextButton(onClick = { confirmDisable = false }) { Text("取消") } }
        )
    }

    if (showOpenAppDialog) {
        val options = listOf(
            LaunchRules.SETTING_ALLOW to "允许（默认，不限制）",
            LaunchRules.SETTING_ASK to "询问（本版无浮窗 → 阻止并记录，需 Xposed）",
            LaunchRules.SETTING_ALLOW_LISTED to "允许列表（只放行白名单目标，其余按询问处理）",
            LaunchRules.SETTING_IGNORE to "忽略（阻止该应用启动任何其他应用）"
        )
        AlertDialog(
            onDismissRequest = { showOpenAppDialog = false },
            title = { Text("打开其他应用") },
            text = {
                Column {
                    options.forEach { option ->
                        val value: Int = option.first
                        val title: String = option.second
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                showOpenAppDialog = false
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        LaunchRules.setSetting(pkg, value)
                                        LaunchRules.syncAskFile()
                                    }
                                    refresh()
                                    Stats.log("详情 打开其他应用 $pkg -> ${LaunchRules.settingLabel(value)}")
                                    status = "打开其他应用 -> ${LaunchRules.settingLabel(value)}"
                                    if (value == LaunchRules.SETTING_ALLOW_LISTED) showAllowList = true
                                }
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = openAppSetting == value, onClick = null)
                            Spacer(Modifier.size(8.dp))
                            Text(title, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOpenAppDialog = false }) { Text("取消") } }
        )
    }

    if (showInfo) {
        val detail = buildString {
            append("名称：").append(label).append("\n")
            append("包名：").append(pkg).append("\n")
            if (versionStr.isNotBlank()) append(versionStr).append("\n")
            infoLines.filterNot { it.startsWith("包名") }.forEach { append(it).append("\n") }
        }.trimEnd()
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text("应用详细信息") },
            text = { Text(detail, fontSize = 12.sp) },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("关闭") } }
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontSize = 13.sp, color = Color(0xFF9AA0B4),
        modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp))
}

@Composable
private fun Item(title: String, summary: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 16.sp, color = if (enabled) Color.Unspecified else CFaded)
            if (summary.isNotBlank()) Text(summary, fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF3D5AFE),
                uncheckedThumbColor = Color(0xFF8A90A0),
                uncheckedTrackColor = Color(0xFFDDE1EA),
                uncheckedBorderColor = Color(0xFFDDE1EA)
            ))
    }
}

/** 无开关的说明行（本版不支持项），右侧灰字标注「需Xposed」。 */
@Composable
private fun DisabledInfo(title: String, summary: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 16.sp, color = CFaded)
            Text(summary, fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
        Text("需Xposed", fontSize = 11.sp, color = CFaded)
    }
}

/** 可点击进入子页的行（右侧 ›）。 */
@Composable
private fun NavRow(title: String, summary: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 16.sp)
            if (summary.isNotBlank()) Text(summary, fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
        Text("›", fontSize = 18.sp, color = CFaded)
    }
}
