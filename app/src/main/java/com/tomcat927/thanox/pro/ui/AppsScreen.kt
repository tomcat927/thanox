package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<String>>(Prefs.restricted()) }
    var query by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("准备就绪") }
    var restrictedCount by remember { mutableStateOf(Prefs.restricted().size) }

    LaunchedEffect(Unit) {
        val list = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
        apps = list
        status = "共 ${list.size} 个可启动应用"
    }

    val shown = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter {
            it.label.contains(query, true) || it.pkg.contains(query, true)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("应用管理", style = MaterialTheme.typography.titleMedium)
        Text("已选 ${selected.size} · 压名单 $restrictedCount · $status", fontSize = 13.sp)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { selected = shown.map { it.pkg }.toSet() }) { Text("全选") }
            Button(onClick = { selected = emptySet() }) { Text("清空") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val sel = selected.toList()
                scope.launch {
                    status = "压制 ${sel.size} 个…"
                    withContext(Dispatchers.IO) { AppOps.restrict(sel) }
                    val r = Prefs.restricted()
                    r.addAll(sel)
                    Prefs.setRestricted(r)
                    restrictedCount = r.size
                    Stats.log("压制 ${sel.size} 个并加入压名单")
                    status = "已压 ${sel.size} 个（加入压名单）"
                }
            }) { Text("压所选") }
            Button(onClick = {
                val sel = selected.toList()
                scope.launch {
                    status = "放行 ${sel.size} 个…"
                    withContext(Dispatchers.IO) { AppOps.allow(sel) }
                    val r = Prefs.restricted()
                    r.removeAll(sel.toSet())
                    Prefs.setRestricted(r)
                    restrictedCount = r.size
                    Stats.log("放行 ${sel.size} 个并移出压名单")
                    status = "已放行 ${sel.size} 个（移出压名单）"
                }
            }) { Text("放所选") }
            Button(onClick = {
                scope.launch {
                    val n = withContext(Dispatchers.IO) { Rules.killAll() }
                    Stats.log("手动清理 $n 个")
                    status = "已强停压名单 $n 个"
                }
            }) { Text("立即清理") }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("搜索应用名或包名") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.pkg }) { a ->
                val checked = selected.contains(a.pkg)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = { c ->
                        selected = if (c) selected + a.pkg else selected - a.pkg
                    })
                    Column(modifier = Modifier.weight(1f)) {
                        Text(a.label + if (a.system) "  [系统]" else "", fontSize = 15.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(a.pkg, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
