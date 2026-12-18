package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

/** 组件级禁用页（活动/服务/广播/Provider），基于系统 IFW，真实拦截（root，无需 Xposed）。 */
@Composable
fun ComponentManagerScreen(pkg: String, label: String, type: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var comps by remember { mutableStateOf<List<String>>(emptyList()) }
    var blocked by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }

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

    fun toggle(comp: String, enable: Boolean) {
        scope.launch {
            val nb = blocked.toMutableSet().apply { if (enable) add(comp) else remove(comp) }
            withContext(Dispatchers.IO) { Ifw.setBlocked(pkg, type, nb) }
            blocked = nb
            Stats.log("组件禁用 $pkg $type $comp -> $enable")
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp, color = Color(0xFF222222)) }
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Color(0xFF222222))
        }
        Text(label, fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 18.dp))
        Text("开启=拦截该组件（系统 IFW，需 root，无需 Xposed）", fontSize = 11.sp, color = Color(0xFF9AA0B4),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
        if (loading) {
            Text("读取中…", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(18.dp))
        } else if (comps.isEmpty()) {
            Text("无组件", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(18.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(comps) { c ->
                    val on = blocked.contains(c)
                    Row(
                        Modifier.fillMaxWidth().clickable { toggle(c, !on) }.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(c.substringAfterLast('.'), fontSize = 15.sp, color = if (on) Color(0xFFB23A2E) else Color.Unspecified,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(c, fontSize = 10.sp, color = Color(0xFFB0B4C0), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Switch(checked = on, onCheckedChange = { v -> toggle(c, v) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFFE5484D),
                                uncheckedThumbColor = Color(0xFF8A90A0),
                                uncheckedTrackColor = Color(0xFFDDE1EA),
                                uncheckedBorderColor = Color(0xFFDDE1EA)
                            ))
                    }
                }
                item { Spacer(Modifier.padding(20.dp)) }
            }
        }
    }
}
