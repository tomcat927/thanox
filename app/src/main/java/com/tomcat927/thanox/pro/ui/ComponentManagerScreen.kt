package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.tomcat927.thanox.pro.core.Ifw
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 组件级禁用页（活动/服务/广播/Provider），基于系统 IFW，真实拦截（root，无需 Xposed）。
 * 交互对齐官方组件管理器：搜索、过滤(全部/已拦截/正常)、批量拦截/恢复、多选批量、单项开关、主题化。
 */
@Composable
fun ComponentManagerScreen(pkg: String, label: String, type: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var comps by remember { mutableStateOf<List<String>>(emptyList()) }
    var blocked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("全部") }
    var confirmBulk by remember { mutableStateOf<String?>(null) }
    var selectMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(pkg, type) {
        val c = withContext(Dispatchers.IO) { Ifw.componentNames(ctx, pkg, type) }
        comps = c
        blocked = Ifw.blocked(pkg, type)
        loading = false
    }

    val title = when (type) {
        "activity" -> "活动管理"
        "service" -> "服务管理"
        "receiver" -> "广播接收器管理"
        "provider" -> "内容提供者管理"
        else -> "组件管理"
    }

    fun applyBlocked(nb: Set<String>, msg: String) {
        scope.launch {
            blocked = nb
            withContext(Dispatchers.IO) { Ifw.setBlocked(pkg, type, nb) }
            Stats.log("组件 $pkg $type: $msg -> 拦截 ${nb.size} 项")
        }
    }

    fun toggle(comp: String, enable: Boolean) {
        val nb = blocked.toMutableSet().apply { if (enable) add(comp) else remove(comp) }
        applyBlocked(nb, "切换 $comp")
    }

    val blockedCount = comps.count { blocked.contains(it) }
    val shown = remember(comps, query, filter, blocked) {
        comps.filter { c ->
            (query.isBlank() || c.contains(query, true)) &&
                when (filter) {
                    "已拦截" -> blocked.contains(c)
                    "正常" -> !blocked.contains(c)
                    else -> true
                }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurface) }
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = {
                selectMode = !selectMode
                selected = emptySet()
            }) {
                Text(if (selectMode) "完成" else "多选", fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 18.dp))
        Text("开启=拦截该组件（系统 IFW，需 root，无需 Xposed）；拦截后该组件不可被启动。",
            fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))

        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("搜索组件名 / 全类名") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
        )

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MgrChip("全部 ${comps.size}", filter == "全部") { filter = "全部" }
            MgrChip("已拦截 $blockedCount", filter == "已拦截") { filter = "已拦截" }
            MgrChip("正常 ${comps.size - blockedCount}", filter == "正常") { filter = "正常" }
        }

        if (!selectMode) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { confirmBulk = "全部拦截" }, enabled = !loading && comps.isNotEmpty()) {
                    Text("全部拦截", fontSize = 13.sp, color = Color(0xFFE5484D))
                }
                TextButton(onClick = { confirmBulk = "全部恢复" }, enabled = !loading && blockedCount > 0) {
                    Text("全部恢复", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.weight(1f))
                Text("${shown.size} 项", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (loading) {
            Text("读取中…", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(18.dp))
        } else if (shown.isEmpty()) {
            Text(if (comps.isEmpty()) "无组件" else "无匹配组件", fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(18.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(shown) { c ->
                    val on = blocked.contains(c)
                    val picked = selected.contains(c)
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            if (selectMode) {
                                selected = if (picked) selected - c else selected + c
                            } else {
                                toggle(c, !on)
                            }
                        }.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                c.substringAfterLast('.'),
                                fontSize = 15.sp,
                                color = when {
                                    selectMode && picked -> MaterialTheme.colorScheme.primary
                                    on -> Color(0xFFE5484D)
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(c, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (selectMode) {
                            Checkbox(checked = picked, onCheckedChange = {
                                selected = if (picked) selected - c else selected + c
                            }, colors = CheckboxDefaults.colors(checkedColor = Color(0xFF6B5B95)))
                        } else {
                            Switch(
                                checked = on, onCheckedChange = { v -> toggle(c, v) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFFE5484D),
                                    uncheckedThumbColor = Color(0xFF8A90A0),
                                    uncheckedTrackColor = Color(0xFFDDE1EA),
                                    uncheckedBorderColor = Color(0xFFDDE1EA)
                                )
                            )
                        }
                    }
                }
                item { Spacer(Modifier.padding(90.dp)) }
            }
        }

        // 多选底部操作栏
        if (selectMode) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("已选 ${selected.size}", fontSize = 14.sp, fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface)
                TextButton(onClick = {
                    // 全选当前可见
                    selected = shown.toSet()
                }) { Text("全选", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    if (selected.isNotEmpty()) {
                        applyBlocked(blocked + selected, "多选拦截 ${selected.size} 项")
                        selected = emptySet()
                    }
                }, enabled = selected.isNotEmpty()) {
                    Text("拦截", fontSize = 14.sp, color = Color(0xFFE5484D))
                }
                TextButton(onClick = {
                    if (selected.isNotEmpty()) {
                        applyBlocked(blocked - selected, "多选恢复 ${selected.size} 项")
                        selected = emptySet()
                    }
                }, enabled = selected.isNotEmpty()) {
                    Text("恢复", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }

    val cb = confirmBulk
    if (cb != null) {
        AlertDialog(
            onDismissRequest = { confirmBulk = null },
            title = { Text(cb) },
            text = {
                Text(
                    if (cb == "全部拦截")
                        "将拦截该类型下全部 ${comps.size} 个组件。全部拦截可能导致应用或系统功能异常，请谨慎操作。"
                    else
                        "将恢复该类型下全部已拦截的 $blockedCount 个组件。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (cb == "全部拦截") applyBlocked(comps.toSet(), "全部拦截")
                    else applyBlocked(emptySet(), "全部恢复")
                    confirmBulk = null
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { confirmBulk = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun MgrChip(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (active) Color(0xFF6B5B95) else Color(0xFFE3E6F2))
            .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(text, fontSize = 13.sp, color = if (active) Color.White else Color(0xFF3A3F66)) }
}
