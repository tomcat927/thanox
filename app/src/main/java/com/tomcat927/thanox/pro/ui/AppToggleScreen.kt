package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Thanox 式「开关列表」页：标题 + 总开关卡 + 筛选 chip + 应用行(图标/名/开关)。
 * mode = "run"(后台运行) 或 "freeze"(智能冻结)。
 */
@Composable
fun AppToggleScreen(title: String, mode: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var states by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var master by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val list = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
        apps = list
        states = withContext(Dispatchers.IO) {
            list.associate { a ->
                a.pkg to if (mode == "run")
                    AppOps.readOp(a.pkg, "RUN_IN_BACKGROUND").contains("ignore")
                else AppOps.isSuspended(a.pkg)
            }
        }
    }

    val shown = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter {
            it.label.contains(query, true) || it.pkg.contains(query, true)
        }
    }

    Column(Modifier.fillMaxSize()) {
        // 顶栏
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Spacer(Modifier.weight(1f))
            Text("⚙", fontSize = 20.sp, modifier = Modifier.padding(12.dp))
            Text("🔍", fontSize = 18.sp, modifier = Modifier.padding(12.dp))
        }
        Text(title, fontSize = 30.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

        // 总开关卡
        Card(Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE8EAF3))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("使用“$title”", fontSize = 16.sp, modifier = Modifier.weight(1f), color = Color(0xFF3A3F66))
                Text("ⓘ", fontSize = 16.sp, color = Color(0xFF9AA0B4))
                Spacer(Modifier.width(12.dp))
                Switch(checked = master, onCheckedChange = { master = it })
            }
        }

        // 筛选 chips（样式复刻）
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Chip("▽ 三方")
            Chip("≡ 默认")
        }

        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("搜索") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
        )

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.pkg }) { a ->
                val on = states[a.pkg] == true
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEDEFF6)), contentAlignment = Alignment.Center) {
                        val icon = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
                        if (icon != null) Image(bitmap = icon, contentDescription = a.label, modifier = Modifier.size(34.dp))
                        else Text(a.label.take(1), fontSize = 16.sp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.label, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(a.pkg, fontSize = 11.sp, color = Color(0xFF9AA0B4), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Switch(checked = on, enabled = master, onCheckedChange = { v ->
                        states = states + (a.pkg to v)
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                if (mode == "run") {
                                    AppOps.setOp(a.pkg, "RUN_IN_BACKGROUND", if (v) "ignore" else "default")
                                    AppOps.setOp(a.pkg, "RUN_ANY_IN_BACKGROUND", if (v) "ignore" else "default")
                                } else {
                                    if (v) AppOps.suspendApp(a.pkg) else AppOps.unsuspendApp(a.pkg)
                                }
                            }
                            Stats.log("$title ${a.pkg} -> ${if (v) "开" else "关"}")
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFE3E6F2))
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) { Text(text, fontSize = 14.sp, color = Color(0xFF3A3F66)) }
}