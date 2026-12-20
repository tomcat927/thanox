package com.tomcat927.thanox.pro.ui

import androidx.compose.material3.MaterialTheme

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Features
import com.tomcat927.thanox.pro.core.Freeze
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.Shell
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Thanox 式「开关列表」页：标题 + 总开关卡 + 筛选 chip + 应用行(图标/名/开关)。
 * mode = "run"(后台运行) 或 "freeze"(智能冻结)。
 */
@Composable
fun AppToggleScreen(title: String, mode: String, onBack: () -> Unit, onOpenSettings: (() -> Unit)? = null) {    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var states by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    val featKey = when (mode) {
        "run" -> "后台运行"; "freeze" -> "智能冻结"; "clean" -> "任务清理"; "boot" -> "后台启动"
        "notifwake" -> "通知亮屏"; "hideapps" -> "隐匿"; "permnotify" -> "隐私提醒"
        "applock" -> "应用锁"; "wakelock" -> "唤醒锁拦截"; "bgrestrict" -> "后台运行限制"; "protect" -> "后台保护"; "logger" -> "记录器"
        else -> title
    }
    var master by remember { mutableStateOf(Features.isEnabled(featKey)) }
    var showInfo by remember { mutableStateOf(false) }
    var showPin by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var relockScreen by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_APPLOCK_RELOCK_SCREEN, true)) }
    var relockTask by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_APPLOCK_RELOCK_TASK, true)) }
    var relockSwitch by remember { mutableStateOf(Prefs.getBool(Prefs.KEY_APPLOCK_RELOCK_SWITCH, true)) }
    var verifyMode by remember { mutableStateOf(Prefs.getStr(Prefs.KEY_APPLOCK_VERIFY_MODE, "pin")) }
    var searchMode by remember { mutableStateOf(false) }
    var showRecords by remember { mutableStateOf(false) }
    var recordPkg by remember { mutableStateOf<String?>(null) }
    var showCleanSettings by remember { mutableStateOf(false) }
    var showChart by remember { mutableStateOf(false) }
    var typeFilter by remember { mutableStateOf(if (mode == "protect") "全部" else "三方") }
    var sortBy by remember { mutableStateOf("默认") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(searchMode) {
        // 进入搜索：搜索框在顶栏内，自动聚焦并弹出键盘
        if (searchMode) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    LaunchedEffect(Unit) {
        val list = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
        apps = list
        val set = withContext(Dispatchers.IO) {
            when (mode) {
                "run" -> Prefs.allow()
                "clean" -> Prefs.taskClean()
                "boot" -> Rules.bootBlocked()
                "freeze" -> Prefs.freeze()
                "protect" -> Prefs.protect()
                "logger" -> Prefs.logger()
                "applock" -> Prefs.applockLocal()
                "wakelock" -> Shell.exec("cat /data/system/thanox_x/wakelock_block 2>/dev/null")
                    .lineSequence().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("(") }.toHashSet()
                "permnotify" -> Shell.exec("cat /data/system/thanox_x/perm_notify 2>/dev/null")
                    .lineSequence().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("(") }.toHashSet()
                "bgrestrict" -> Shell.exec("cat /data/system/thanox_x/bg_restrict 2>/dev/null")
                    .lineSequence().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("(") }.toHashSet()
                "hideapps" -> Shell.exec("cat /data/system/thanox_x/hide_apps 2>/dev/null")
                    .lineSequence().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("(") }.toHashSet()
                "notifwake" -> Shell.exec("cat /data/system/thanox_x/notif_wake_apps 2>/dev/null")
                    .lineSequence().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("(") }.toHashSet()
                else -> mutableSetOf<String>()
            }
        }
        // boot：set=黑名单(禁止自启)→ false；其余模式：set=启用名单 → true
        states = if (mode == "boot") set.associateWith { false } else set.associateWith { true }
    }

    val shown = remember(apps, query, typeFilter, sortBy) {
        apps.filter { a ->
            (query.isBlank() || a.label.contains(query, true) || a.pkg.contains(query, true)) &&
                when (typeFilter) {
                    "三方" -> !a.system
                    "系统" -> a.system
                    else -> true
                }
        }.sortedBy { if (sortBy == "包名") it.pkg else it.label.lowercase() }
    }

    if (showRecords) {
        StartRecordsScreen(onBack = { showRecords = false; recordPkg = null },
            targetPkg = recordPkg, targetLabel = if (recordPkg != null) apps.firstOrNull { it.pkg == recordPkg }?.label ?: "" else "")
        return
    }

    if (showCleanSettings) {
        TaskCleanSettingsScreen(onBack = { showCleanSettings = false })
        return
    }

    // 图表：点扇区/图例→该应用详细记录；点中心→全部记录（对齐官方 ComposeStartChartActivity）
    if (showChart) {
        StartChartScreen(
            onBack = { showChart = false },
            onDetail = { pkg ->
                showChart = false
                recordPkg = pkg
                showRecords = true
            })
        return
    }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        // 顶栏（搜索态：搜索框直接在顶栏内，对齐官方 AioAppList）
        if (searchMode) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, end = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { searchMode = false; query = "" }) { Text("←", fontSize = 24.sp, color = OxColors.onSurface) }
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("搜索应用") }, singleLine = true,
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp).focusRequester(focusRequester)
                )
                TextButton(onClick = { query = "" }) { Text("✕", fontSize = 18.sp, color = OxColors.onSurfaceVariant) }
            }
        } else {
            OxMediumTopBar(title = title, onBack = onBack, actions = {
                if (mode == "run" && onOpenSettings != null) {
                    TextButton(onClick = { onOpenSettings() }) { Text("设置", fontSize = 14.sp, color = OxColors.primary) }
                }
                if (mode == "applock") {
                    TextButton(onClick = { pinInput = ""; showPin = true }) { Text("设置", fontSize = 14.sp, color = OxColors.primary) }
                }
                if (mode == "freeze" && onOpenSettings != null) {
                    TextButton(onClick = { onOpenSettings() }) { Text("设置", fontSize = 14.sp, color = OxColors.primary) }
                }
                if (mode == "boot") {
                    OxTopIconButton(Icons.Filled.History, "启动记录") { showChart = true }
                    TextButton(onClick = { showRecords = true }) { Text("详细记录", fontSize = 14.sp, color = OxColors.primary) }
                }
                if (mode == "clean") {
                    TextButton(onClick = { showCleanSettings = true }) { Text("设置", fontSize = 14.sp, color = OxColors.primary) }
                }
                OxTopIconButton(Icons.Filled.Search, "搜索") { searchMode = true }
            })
        }

        val hint = when (mode) {
            "run" -> "白名单：开启=允许该应用在后台运行并免清理（一键加速/锁屏清理时保留）"
            "clean" -> "任务清理名单：这些 App 从最近任务划掉后会被强停"
            "boot" -> "后台启动：关闭某应用 = 禁止其后台自启（广播/服务/Provider，需 Xposed 模块生效）；默认允许，可随时开启"
            "applock" -> "应用锁：名单内应用禁止打开（Xposed 冷启动拦截，需本模块生效）"
            "wakelock" -> "唤醒锁拦截：名单内应用申请 WakeLock 将被拦截（Xposed，需本模块生效）"
            "permnotify" -> "隐私提醒：名单内应用使用敏感权限(相机/录音/定位/通讯录等)时记录提醒（Xposed）"
            "bgrestrict" -> "后台运行限制：名单内应用禁止后台组件(服务/广播/Provider)启动，等效无法后台运行（Xposed）"
            "hideapps" -> "隐匿：名单内应用对其他应用隐藏（不出现在应用列表/查询中）（Xposed）"
            "notifwake" -> ""   // 官方「通知亮屏」页无 hint（仅使用卡+筛选+列表）
            "freeze" -> "冻结：开启=冻结该应用(pm suspend)，关闭=解冻；此状态随系统持久化，卸载 Thanox 仍保留"
            "protect" -> "后台保护：名单内应用在清理/锁屏时保留（不清理）"
            "logger" -> ""
            else -> ""
        }
        if (!searchMode && hint.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(hint, fontSize = 12.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = { showInfo = true }) { Text("ⓘ", fontSize = 14.sp, color = OxColors.primary) }
            }
        }

        // 总开关（官方 SwitchBar；「后台保护」页官方无此卡，隐藏）
        if (!searchMode && mode != "protect") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                OxSwitchBar(title = "使用“$title”", isChecked = master, onCheckChange = { v ->
                    master = v
                    Features.setEnabled(featKey, v)
                    // 通知亮屏：主开关需同时写全局 notif_wake(NotifWakeHook.enabled 读取)，否则总开关不生效
                    if (mode == "notifwake") {
                        Thread {
                            Shell.exec("mkdir -p /data/system/thanox_x; echo ${if (v) "1" else "0"} > /data/system/thanox_x/notif_wake; chmod 644 /data/system/thanox_x/notif_wake")
                        }.start()
                    }
                    Stats.log("$title 总开关 -> $v")
                })
            }
        }

        // 筛选 chips（样式复刻）
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DropChip("▽", typeFilter, listOf("三方", "系统", "全部")) { typeFilter = it }
            DropChip("≡", sortBy, listOf("默认", "名称", "包名")) { sortBy = it }
        }

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.pkg }) { a ->
                // boot 默认允许(未显式禁止即 true)；其余模式默认禁止(仅在启用名单即 true)
                val on = if (mode == "boot") (states[a.pkg] ?: true) else (states[a.pkg] == true)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = a.label, modifier = Modifier.size(38.dp))
                    } else {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(OxColors.surfaceContainer),
                            contentAlignment = Alignment.Center) {
                            Text(a.label.take(1), fontSize = 16.sp, color = OxColors.onSurface)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f).clickable(enabled = mode == "boot") {
                        recordPkg = a.pkg
                        showRecords = true
                    }) {
                        Text(a.label, fontSize = 16.sp, color = OxColors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (mode == "boot") Text("查看该应用启动记录", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                    }
                    Switch(checked = on, enabled = master, onCheckedChange = { v ->
                        states = states + (a.pkg to v)
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                if (mode == "run") {
                                    // 白名单：允许后台（加入/移出白名单 + 设允许后台 op）
                                    val s = Prefs.allow(); if (v) s.add(a.pkg) else s.remove(a.pkg); Prefs.setAllow(s)
                                    if (v) {
                                        AppOps.setOp(a.pkg, "RUN_IN_BACKGROUND", "allow")
                                        AppOps.setOp(a.pkg, "RUN_ANY_IN_BACKGROUND", "allow")
                                        AppOps.setOp(a.pkg, "WAKE_LOCK", "allow")
                                        AppOps.setStandby(a.pkg, "active")
                                    } else {
                                        AppOps.setOp(a.pkg, "RUN_IN_BACKGROUND", "default")
                                        AppOps.setOp(a.pkg, "RUN_ANY_IN_BACKGROUND", "default")
                                    }
                                } else if (mode == "freeze") {
                                    if (v) Freeze.freeze(a.pkg) else Freeze.unfreeze(a.pkg)
                                    val f = Prefs.freeze(); if (v) f.add(a.pkg) else f.remove(a.pkg); Prefs.setFreeze(f)
                                } else if (mode == "clean") {
                                    val t = Prefs.taskClean(); if (v) t.add(a.pkg) else t.remove(a.pkg); Prefs.setTaskClean(t)
                                } else if (mode == "boot") {
                                    // 黑名单模型：关闭(v=false)=禁止自启→加入 autostart_block；开启(v=true)=移除；默认允许
                                    val blocked = states.filter { !it.value }.keys
                                    Rules.setBootBlocked(blocked)
                                } else if (mode == "applock") {
                                    // 本地名单（供前台服务判断）+ /data/system 名单（供 Xposed 冷启动拦截）
                                    val local = Prefs.applockLocal(); if (v) local.add(a.pkg) else local.remove(a.pkg); Prefs.setApplockLocal(local)
                                    val finalOn = states.filter { it.value }.keys
                                    val cmd = buildString {
                                        append("mkdir -p /data/system/thanox_x; : > /data/system/thanox_x/applock_block; ")
                                        for (p in finalOn) append("echo ").append(p).append(" >> /data/system/thanox_x/applock_block; ")
                                        append("chmod 644 /data/system/thanox_x/applock_block")
                                    }
                                    Shell.exec(cmd)
                                } else if (mode == "wakelock") {
                                    val finalOn = states.filter { it.value }.keys
                                    val cmd = buildString {
                                        append("mkdir -p /data/system/thanox_x; : > /data/system/thanox_x/wakelock_block; ")
                                        for (p in finalOn) append("echo ").append(p).append(" >> /data/system/thanox_x/wakelock_block; ")
                                        append("chmod 644 /data/system/thanox_x/wakelock_block")
                                    }
                                    Shell.exec(cmd)
                                } else if (mode == "permnotify") {
                                    val finalOn = states.filter { it.value }.keys
                                    val cmd = buildString {
                                        append("mkdir -p /data/system/thanox_x; : > /data/system/thanox_x/perm_notify; ")
                                        for (p in finalOn) append("echo ").append(p).append(" >> /data/system/thanox_x/perm_notify; ")
                                        append("chmod 644 /data/system/thanox_x/perm_notify")
                                    }
                                    Shell.exec(cmd)
                                } else if (mode == "bgrestrict") {
                                    val finalOn = states.filter { it.value }.keys
                                    val cmd = buildString {
                                        append("mkdir -p /data/system/thanox_x; : > /data/system/thanox_x/bg_restrict; ")
                                        for (p in finalOn) append("echo ").append(p).append(" >> /data/system/thanox_x/bg_restrict; ")
                                        append("chmod 644 /data/system/thanox_x/bg_restrict")
                                    }
                                    Shell.exec(cmd)
                                } else if (mode == "hideapps") {
                                    val finalOn = states.filter { it.value }.keys
                                    val cmd = buildString {
                                        append("mkdir -p /data/system/thanox_x; : > /data/system/thanox_x/hide_apps; ")
                                        for (p in finalOn) append("echo ").append(p).append(" >> /data/system/thanox_x/hide_apps; ")
                                        append("chmod 644 /data/system/thanox_x/hide_apps")
                                    }
                                    Shell.exec(cmd)
                                } else if (mode == "protect") {
                                    val s = Prefs.protect(); if (v) s.add(a.pkg) else s.remove(a.pkg); Prefs.setProtect(s)
                                } else if (mode == "logger") {
                                    val l = Prefs.logger(); if (v) l.add(a.pkg) else l.remove(a.pkg); Prefs.setLogger(l)
                                } else if (mode == "notifwake") {
                                    val finalOn = states.filter { it.value }.keys
                                    val cmd = buildString {
                                        append("mkdir -p /data/system/thanox_x; : > /data/system/thanox_x/notif_wake_apps; ")
                                        for (p in finalOn) append("echo ").append(p).append(" >> /data/system/thanox_x/notif_wake_apps; ")
                                        append("chmod 644 /data/system/thanox_x/notif_wake_apps")
                                    }
                                    Shell.exec(cmd)
                                }
                            }
                            Stats.log("$title ${a.pkg} -> ${if (v) "开" else "关"}")
                        }
                    })
                }
            }
        }

        if (showInfo) {
            AlertDialog(
                onDismissRequest = { showInfo = false },
                title = { Text(title) },
                text = { Text(if (hint.isNotBlank()) hint else "本功能说明。") },
                confirmButton = { TextButton(onClick = { showInfo = false }) { Text("知道了") } }
            )
        }

        if (showPin) {
            AlertDialog(
                onDismissRequest = { showPin = false },
                title = { Text("应用锁设置") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("验证方式：", fontSize = 13.sp)
                            TextButton(onClick = { verifyMode = "pin"; Prefs.putStr(Prefs.KEY_APPLOCK_VERIFY_MODE, "pin") }) {
                                Text("图案(PIN)", fontSize = 13.sp, color = if (verifyMode == "pin") OxColors.primary else OxColors.onSurfaceVariant)
                            }
                            TextButton(onClick = { verifyMode = "system"; Prefs.putStr(Prefs.KEY_APPLOCK_VERIFY_MODE, "system") }) {
                                Text("跟随系统", fontSize = 13.sp, color = if (verifyMode == "system") OxColors.primary else OxColors.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.size(8.dp))
                        Text("设置图案（解锁密码，默认 1234）", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                        OutlinedTextField(
                            value = pinInput, onValueChange = { pinInput = it },
                            label = { Text("新密码") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                        Spacer(Modifier.size(12.dp))
                        SettingToggle("锁屏后重新验证", "屏幕锁定后，已解锁的应用将被重新加锁", relockScreen) {
                            relockScreen = it; Prefs.putBool(Prefs.KEY_APPLOCK_RELOCK_SCREEN, it)
                        }
                        SettingToggle("任务移除重新验证", "应用任务从最近任务被清理后重新加锁", relockTask) {
                            relockTask = it; Prefs.putBool(Prefs.KEY_APPLOCK_RELOCK_TASK, it)
                        }
                        SettingToggle("应用切换重新验证", "已解锁的应用回到后台后重新加锁", relockSwitch) {
                            relockSwitch = it; Prefs.putBool(Prefs.KEY_APPLOCK_RELOCK_SWITCH, it)
                        }
                        Text("隐藏图案轨迹：本版为 PIN，输入始终隐藏", fontSize = 11.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                        Text("组件白名单：组件级白名单本版暂不支持（禁用）", fontSize = 11.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val p = pinInput.trim()
                        if (p.isNotBlank()) {
                            Prefs.putStr(Prefs.KEY_APPLOCK_PIN, p)
                            Stats.log("应用锁 修改密码")
                        }
                        showPin = false
                    }) { Text("保存") }
                },
                dismissButton = { TextButton(onClick = { showPin = false }) { Text("取消") } }
            )
        }
    }
}

@Composable
private fun SettingToggle(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 14.sp)
            Text(desc, fontSize = 11.sp, color = OxColors.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Chip(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp)).background(OxColors.surfaceContainer)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) { Text(text, fontSize = 14.sp, color = OxColors.onSurface) }
}

@Composable
private fun DropChip(prefix: String, current: String, options: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.clip(RoundedCornerShape(14.dp)).background(OxColors.surfaceContainer)
                .clickable { open = true }.padding(horizontal = 16.dp, vertical = 9.dp)
        ) { Text("$prefix $current", fontSize = 14.sp, color = OxColors.onSurface) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { onPick(o); open = false })
            }
        }
    }
}