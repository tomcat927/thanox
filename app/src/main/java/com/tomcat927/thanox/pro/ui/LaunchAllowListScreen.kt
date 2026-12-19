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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
 * 单应用「允许列表」（对齐官方 AllowListActivity / AllowListedVM）：
 *  - 顶栏：应用图标 + 应用名 + 右上「＋」选目标应用
 *  - 列表：已允许该应用启动的目标应用（点一行=移除，同官方 clickableWithRipple → removeApp）
 *  - 语义：该应用（caller）设为「允许列表」模式后，只能启动列表内的目标；
 *    其他目标按询问处理（本版无浮窗 → 阻止并记录）。
 *  - 落盘 `/data/system/thanox/openapp_allowlist`（每行 `caller|target`，644，hook 可读）。
 */
@Composable
fun LaunchAllowListScreen(callerPkg: String, callerLabel: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var targets by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showPicker by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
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

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            val icon = remember(callerPkg) { loadAppIcon(ctx, callerPkg) }
            if (icon != null) Image(bitmap = icon, contentDescription = callerLabel,
                modifier = Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)))
            Spacer(Modifier.width(6.dp))
            Text(callerLabel, fontSize = 19.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                query = ""
                scope.launch {
                    apps = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
                    showPicker = true
                }
            }) { Text("＋", fontSize = 20.sp) }
        }
        Text("允许列表：只允许该应用启动下列目标；其他目标按「询问」处理（本版无浮窗 → 阻止并记录）",
            fontSize = 12.sp, color = Color(0xFF9AA0B4),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        if (status.isNotBlank()) {
            Text(status, fontSize = 12.sp, color = Color(0xFF6B5B95),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }
        Text("${targets.size} 个允许目标", fontSize = 12.sp, color = Color(0xFF9AA0B4),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))

        if (targets.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("未配置允许列表。点右上「＋」添加该应用可以启动的目标应用；\n在应用详情的「打开其他应用」里设为「允许列表」后生效。",
                    fontSize = 13.sp, color = Color(0xFF9AA0B4))
            }
            return@Column
        }

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(targets.toList()) { t ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)
                        .clickable {
                            scope.launch {
                                withContext(Dispatchers.IO) { LaunchRules.allowListRemove(callerPkg, t) }
                                reload()
                                status = "已移除：${labelOf(t)}"
                            }
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)).background(Color(0xFFEDEFF6)),
                            contentAlignment = Alignment.Center
                        ) {
                            val icon = remember(t) { loadAppIcon(ctx, t) }
                            if (icon != null) Image(bitmap = icon, contentDescription = labelOf(t),
                                modifier = Modifier.size(30.dp))
                            else Text(labelOf(t).take(1), fontSize = 14.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(labelOf(t), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t, fontSize = 11.sp, color = Color(0xFF9AA0B4),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("移除", fontSize = 12.sp, color = Color(0xFFC62828),
                            modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }

    if (showPicker) {
        val shown = remember(apps, query) {
            apps.filter { a ->
                a.pkg != callerPkg &&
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
                                        status = "已添加：${a.label}"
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
                                    Text(a.pkg, fontSize = 11.sp, color = Color(0xFF9AA0B4),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (targets.contains(a.pkg)) {
                                    Text("已添加", fontSize = 11.sp, color = Color(0xFF7B7F92))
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
