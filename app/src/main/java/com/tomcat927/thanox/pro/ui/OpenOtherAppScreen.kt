package com.tomcat927.thanox.pro.ui

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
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
import com.tomcat927.thanox.pro.core.LaunchRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 拓展「打开其他应用」：应用选择器，点选即拉起该应用。 */
@Composable
fun OpenOtherAppScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var typeFilter by remember { mutableStateOf("三方") }
    var modes by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var enabled by remember { mutableStateOf(false) }
    var dialogPkg by remember { mutableStateOf<String?>(null) }
    var allowCaller by remember { mutableStateOf<String?>(null) }
    var allowLabel by remember { mutableStateOf("") }
    var showRules by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(showSearch) {
        if (showSearch) { focusRequester.requestFocus(); keyboard?.show() }
    }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
        modes = withContext(Dispatchers.IO) { LaunchRules.migrateLegacy(); LaunchRules.modes() }
        enabled = withContext(Dispatchers.IO) { LaunchRules.enabled() }
    }
    val shown = remember(apps, query, typeFilter) {
        apps.filter { a ->
            (query.isBlank() || a.label.contains(query, true) || a.pkg.contains(query, true)) &&
                (typeFilter == "所有" || !a.system)
        }
    }

    if (showRules) {
        LaunchRulesScreen(onBack = { showRules = false })
        return
    }
    val ac = allowCaller
    if (ac != null) {
        LaunchAllowListScreen(ac, allowLabel, onBack = { allowCaller = null })
        return
    }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        if (showSearch) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, end = 4.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OxTopIconButton(Icons.Filled.Search, "搜索") {}
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("搜索应用") },
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp).focusRequester(focusRequester)
                )
                TextButton(onClick = { query = "" }) { Text("✕", fontSize = 18.sp, color = OxColors.onSurfaceVariant) }
                TextButton(onClick = { showSearch = false; query = "" }) {
                    Text("取消", fontSize = 14.sp, color = OxColors.primary)
                }
            }
        } else {
            OxMediumTopBar(title = "打开其他应用", onBack = onBack, actions = {
                OxTopIconButton(Icons.Filled.Search, "搜索") { showSearch = true }
                OxTopIconButton(Icons.Filled.Tune, "规则") { showRules = true }
            })
        }
        if (!showSearch) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp)) {
                // 总开关（对齐官方 SwitchBar：launch_other_app + isLaunchOtherAppBlockerEnabled）
                OxSwitchBar(title = "打开其他应用", isChecked = enabled, onCheckChange = { v ->
                    enabled = v
                    scope.launch {
                        withContext(Dispatchers.IO) { LaunchRules.setEnabled(v) }
                    }
                })
                Text(if (enabled) "已启用：按下方每应用设置拦截跨应用启动" else "未启用：不拦截任何跨应用启动",
                    fontSize = 12.sp, color = OxColors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, top = 8.dp))
                Spacer(Modifier.height(4.dp))
            }
        }
        if (!showSearch) {
            // 批量操作（对齐官方 module_ops_mode_allow_all / ask_all / ignore_all）
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { LaunchRules.setSettingBatch(shown.map { it.pkg }, LaunchRules.SETTING_ALLOW) }
                        modes = withContext(Dispatchers.IO) { LaunchRules.modes() }
                    }
                }) { Text("全部允许", fontSize = 13.sp, color = OxColors.primary) }
                TextButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { LaunchRules.setSettingBatch(shown.map { it.pkg }, LaunchRules.SETTING_ASK); LaunchRules.syncAskFile() }
                        modes = withContext(Dispatchers.IO) { LaunchRules.modes() }
                    }
                }) { Text("全部询问", fontSize = 13.sp, color = OxColors.primary) }
                TextButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { LaunchRules.setSettingBatch(shown.map { it.pkg }, LaunchRules.SETTING_IGNORE); LaunchRules.syncAskFile() }
                        modes = withContext(Dispatchers.IO) { LaunchRules.modes() }
                    }
                }) { Text("全部拒绝", fontSize = 13.sp, color = OxColors.primary) }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip("三方", typeFilter == "三方") { typeFilter = "三方" }
            FilterChip("所有", typeFilter == "所有") { typeFilter = "所有" }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.pkg }) { a ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        val ok = AppOps.launch(ctx, a.pkg)
                        Toast.makeText(ctx, if (ok) "已打开 ${a.label}" else "打开失败", Toast.LENGTH_SHORT).show()
                    }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = a.label, modifier = Modifier.size(40.dp))
                    } else {
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(OxColors.surfaceContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(a.label.take(1), fontSize = 17.sp, color = OxColors.onSurface)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(a.label, fontSize = 16.sp, color = OxColors.onSurface, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    val setting = modes[a.pkg] ?: LaunchRules.SETTING_ALLOW
                    Text(
                        LaunchRules.shortLabel(setting),
                        fontSize = 13.sp,
                        color = when (setting) {
                            LaunchRules.SETTING_IGNORE -> OxColors.error
                            LaunchRules.SETTING_ASK -> Color(0xFFB26A00)
                            LaunchRules.SETTING_ALLOW_LISTED -> OxColors.primary
                            else -> Color(0xFF2E7D32)
                        },
                        modifier = Modifier.clickable { dialogPkg = a.pkg }.padding(8.dp)
                    )
                }
            }
        }
    }

    val dp = dialogPkg
    if (dp != null) {
        val cur = modes[dp] ?: LaunchRules.SETTING_ALLOW
        val options = listOf(
            LaunchRules.SETTING_ALLOW to "允许",
            LaunchRules.SETTING_ASK to "询问",
            LaunchRules.SETTING_IGNORE to "拒绝",
            LaunchRules.SETTING_ALLOW_LISTED to "部分允许"
        )
        AlertDialog(
            onDismissRequest = { dialogPkg = null },
            title = { Text(apps.firstOrNull { it.pkg == dp }?.label ?: dp) },
            text = {
                Column {
                    options.forEach { option ->
                        val v: Int = option.first
                        val title: String = option.second
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                dialogPkg = null
                                if (v == LaunchRules.SETTING_ALLOW_LISTED) {
                                    allowLabel = apps.firstOrNull { it.pkg == dp }?.label ?: dp
                                }
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        LaunchRules.setSetting(dp, v)
                                        LaunchRules.syncAskFile()
                                    }
                                    modes = withContext(Dispatchers.IO) { LaunchRules.modes() }
                                    if (v == LaunchRules.SETTING_ALLOW_LISTED) allowCaller = dp
                                }
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = cur == v, onClick = null)
                            Spacer(Modifier.size(8.dp))
                            Text(
                                when (v) {
                                    LaunchRules.SETTING_ALLOW -> "✓"
                                    LaunchRules.SETTING_ASK -> "?"
                                    LaunchRules.SETTING_IGNORE -> "⊘"
                                    else -> "✓"
                                },
                                fontSize = 14.sp,
                                color = when (v) {
                                    LaunchRules.SETTING_ALLOW -> Color(0xFF2E7D32)
                                    LaunchRules.SETTING_ASK -> Color(0xFFB26A00)
                                    LaunchRules.SETTING_IGNORE -> Color(0xFFC62828)
                                    else -> Color(0xFF7CC47F)
                                }
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(title, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialogPkg = null }) { Text("取消") } }
        )
    }
}
