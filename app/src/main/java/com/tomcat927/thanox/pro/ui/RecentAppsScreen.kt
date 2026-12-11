package com.tomcat927.thanox.pro.ui

import android.content.pm.ApplicationInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.tomcat927.thanox.pro.core.Recents
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RecentAppsScreen(onBack: () -> Unit, onViewAll: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var typeFilter by remember { mutableStateOf("三方") }
    var sortBy by remember { mutableStateOf("默认") }

    suspend fun refresh() {
        val list = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            Recents.orderedPackages().mapNotNull { p ->
                val ai: ApplicationInfo? = try { pm.getApplicationInfo(p, 0) } catch (e: Exception) { null }
                if (ai == null) {
                    return@mapNotNull null
                }
                val label = try { pm.getApplicationLabel(ai).toString() } catch (e: Exception) { p }
                AppEntry(p, label.ifBlank { p }, (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
            }
        }
        rows = list
        loading = false
    }
    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { scope.launch { loading = true; refresh() } }) { Text("刷新") }
        }
        Text("最近打开的应用", fontSize = 30.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

        val shown = remember(rows, typeFilter, sortBy) {
            val f = rows.filter { a -> when (typeFilter) { "系统" -> a.system; "全部" -> true; else -> !a.system } }
            when (sortBy) {
                "名称" -> f.sortedBy { it.label.lowercase() }
                "包名" -> f.sortedBy { it.pkg }
                else -> f
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DropChip("▽", typeFilter, listOf("三方", "系统", "全部")) { typeFilter = it }
            DropChip("≡", sortBy, listOf("默认", "名称", "包名")) { sortBy = it }
            Spacer(Modifier.weight(1f))
            Text("共 ${shown.size} 个", fontSize = 12.sp, color = Color(0xFF9AA0B4))
        }

        if (loading) {
            Text("读取中…", fontSize = 13.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(16.dp))
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                items(shown, key = { it.pkg }) { a ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEDEFF6)),
                            contentAlignment = Alignment.Center
                        ) {
                            val icon = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
                            if (icon != null) Image(bitmap = icon, contentDescription = a.label, modifier = Modifier.size(34.dp))
                            else Text(a.label.take(1), fontSize = 16.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.label, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(a.pkg, fontSize = 11.sp, color = Color(0xFF9AA0B4), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { AppOps.forceStop(listOf(a.pkg)) }
                                Stats.log("最近打开 强停 ${a.pkg}")
                                refresh()
                            }
                        }) { Text("强停") }
                    }
                }
            }
        }
        Button(onClick = onViewAll, modifier = Modifier.fillMaxWidth().padding(16.dp)) { Text("查看全部应用") }
    }
}

@Composable
private fun DropChip(prefix: String, current: String, options: List<String>, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box {
        androidx.compose.foundation.layout.Box(
            Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFFE3E6F2))
                .clickable { open = true }.padding(horizontal = 16.dp, vertical = 9.dp)
        ) { Text("$prefix $current", fontSize = 14.sp, color = Color(0xFF3A3F66)) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { o ->
                DropdownMenuItem(text = { Text(o) }, onClick = { onPick(o); open = false })
            }
        }
    }
}