package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.LaunchRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 单应用「部分允许」的允许列表（对齐官方 AllowListActivity / AllowListedVM）：
 *  - 顶栏：32dp 应用图标 + 应用名 + 右上「＋」选目标应用
 *  - 列表：行高 min 68dp、42dp 图标 + 应用名，整行点击即移除（官方 clickableWithRipple → removeApp），无多余说明文案
 *  - 语义：该应用（caller）设为「部分允许」模式后，只能启动列表内的目标；
 *    其他目标按询问处理（本版无浮窗 → 阻止并记录）。
 *  - 落盘 `/data/system/thanox_x/openapp_allowlist`（每行 `caller|target`，644，hook 可读）。
 */
@Composable
fun LaunchAllowListScreen(callerPkg: String, callerLabel: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var targets by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showPicker by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var sysSet by remember { mutableStateOf<Set<String>>(emptySet()) }
    val labels = remember { HashMap<String, String>() }

    fun labelOf(pkg: String): String {
        labels[pkg]?.let { return it }
        val l = try {
            val pm = ctx.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (_: Throwable) { pkg }
        labels[pkg] = l
        return l
    }

    suspend fun reload() {
        targets = withContext(Dispatchers.IO) { LaunchRules.allowListOf(callerPkg) }
    }

    LaunchedEffect(callerPkg) { reload() }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp, end = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable { onBack() },
                contentAlignment = Alignment.Center
            ) { Text("←", fontSize = 24.sp, color = OxColors.onSurface) }
            val icon = remember(callerPkg) { loadAppIcon(ctx, callerPkg) }
            if (icon != null) Image(bitmap = icon, contentDescription = callerLabel,
                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(8.dp))
            Text(callerLabel, fontSize = 21.sp, color = OxColors.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(22.dp)).clickable {
                    query = ""
                    scope.launch {
                        apps = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
                        sysSet = withContext(Dispatchers.IO) { AppOps.systemProtected(ctx) }
                        showPicker = true
                    }
                },
                contentAlignment = Alignment.Center
            ) { Text("＋", fontSize = 24.sp, color = OxColors.onSurfaceVariant) }
        }

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(targets.toList()) { t ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 68.dp)
                        .clickable {
                            scope.launch {
                                withContext(Dispatchers.IO) { LaunchRules.allowListRemove(callerPkg, t) }
                                reload()
                            }
                        }.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val icon = remember(t) { loadAppIcon(ctx, t) }
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = labelOf(t), modifier = Modifier.size(38.dp))
                    } else {
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(OxColors.surfaceContainer),
                            contentAlignment = Alignment.Center
                        ) { Text(labelOf(t).take(1), fontSize = 16.sp, color = OxColors.onSurface) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(labelOf(t), fontSize = 16.sp, color = OxColors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }

    if (showPicker) {
        val shown = remember(apps, query, sysSet) {
            apps.filter { a ->
                a.pkg != callerPkg && !a.system && !sysSet.contains(a.pkg) &&
                    (query.isBlank() || a.label.contains(query, true) || a.pkg.contains(query, true))
            }
        }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text("选择可启动的目标应用") },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        placeholder = { Text("搜索应用") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.width(8.dp))
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp).padding(top = 8.dp)) {
                        items(shown, key = { it.pkg }) { a ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            LaunchRules.allowListAdd(callerPkg, a.pkg)
                                        }
                                        showPicker = false
                                        reload()
                                    }
                                }.padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val icon = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
                                if (icon != null) Image(bitmap = icon, contentDescription = a.label,
                                    modifier = Modifier.size(30.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(a.label, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(a.pkg, fontSize = 11.sp, color = OxColors.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (targets.contains(a.pkg)) {
                                    Text("已添加", fontSize = 11.sp, color = OxColors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPicker = false }) { Text("关闭") } }
        )
    }
}
