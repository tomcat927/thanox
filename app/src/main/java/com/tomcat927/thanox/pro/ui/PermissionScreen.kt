package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import com.tomcat927.thanox.pro.core.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 权限管理（功能版）：通过 Xposed PermNotifyHook 记录的敏感权限使用日志（/data/system/thanox_x/perm_log）展示，
 * 并提供“记录开关”（写 perm_notify="*" 开启记录）。
 * 支持 时间线 / 按应用统计 视图切换、按应用筛选、清空。
 */
@Composable
fun PermissionScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var recording by remember { mutableStateOf(false) }
    var rows by remember { mutableStateOf<List<String>>(emptyList()) }
    var msg by remember { mutableStateOf("") }
    var detailPkg by remember { mutableStateOf<String?>(null) }
    var detailLabel by remember { mutableStateOf("") }
    var byApp by remember { mutableStateOf(false) }
    var filterPkg by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current

    suspend fun loadRecords() {
        rows = withContext(Dispatchers.IO) {
            Shell.runSu("tail -n 200 /data/system/thanox_x/perm_log 2>/dev/null")
                .lineSequence().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("(") }.toList().asReversed()
        }
    }
    suspend fun loadState() {
        val v = withContext(Dispatchers.IO) { Shell.runSu("cat /data/system/thanox_x/perm_notify 2>/dev/null") }
        recording = v.contains("*")
    }
    LaunchedEffect(Unit) { loadState(); loadRecords() }

    if (detailPkg != null) {
        AppConfigScreen(detailPkg!!, detailLabel, onBack = { detailPkg = null })
        return
    }

    fun pkgOf(line: String): String =
        line.split(Regex("\\s+")).filter { it.isNotBlank() }.getOrNull(2) ?: ""

    val shown = if (filterPkg == null) rows else rows.filter { pkgOf(it) == filterPkg }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "权限管理", onBack = onBack, actions = {
            TextButton(onClick = { scope.launch { loadRecords(); msg = "已刷新" } }) { Text("刷新", fontSize = 14.sp, color = OxColors.primary) }
            TextButton(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { Shell.runSu(": > /data/system/thanox_x/perm_log; chmod 666 /data/system/thanox_x/perm_log") }
                    msg = "已清空记录"
                    filterPkg = null
                    loadRecords()
                }
            }) { Text("清空", fontSize = 14.sp, color = OxColors.primary) }
        })

        Column(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 8.dp)) {
            OxCard(tonal = true) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("记录权限使用", fontSize = 16.sp, color = OxColors.onSurface)
                        Text("开启后记录应用使用相机/录音/定位/通讯录等敏感权限", fontSize = 12.sp, color = OxColors.onSurfaceVariant)
                    }
                    Switch(checked = recording, onCheckedChange = { v ->
                        recording = v
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                if (v) {
                                    Shell.runSu("mkdir -p /data/system/thanox_x; touch /data/system/thanox_x/perm_log; chmod 666 /data/system/thanox_x/perm_log; printf '*' > /data/system/thanox_x/perm_notify; chmod 644 /data/system/thanox_x/perm_notify")
                                } else {
                                    Shell.runSu(": > /data/system/thanox_x/perm_notify; chmod 644 /data/system/thanox_x/perm_notify")
                                }
                            }
                            msg = if (v) "已开启记录" else "已关闭记录"
                            loadRecords()
                        }
                    })
                }
            }
        }
        if (msg.isNotBlank()) Text(msg, fontSize = 12.sp, color = OxColors.primary, modifier = Modifier.padding(horizontal = 18.dp))

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PermChip("时间线", !byApp) { byApp = false }
            PermChip("按应用", byApp) { byApp = true }
        }
        if (filterPkg != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("筛选：${appLabelOf(ctx, filterPkg!!)}", fontSize = 12.sp, color = OxColors.primary, modifier = Modifier.weight(1f))
                TextButton(onClick = { filterPkg = null }) { Text("清除筛选", fontSize = 12.sp) }
            }
        }

        if (byApp) {
            val stat = rows.map { pkgOf(it) }.filter { it.isNotBlank() }
                .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
            val maxCount = (stat.firstOrNull()?.value ?: 1).coerceAtLeast(1)
            if (stat.isEmpty()) {
                Text("暂无记录。开启上方「记录权限使用」后，应用使用敏感权限会出现在这里。", fontSize = 12.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 18.dp))
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp)) {
                    items(stat) { s ->
                        val p = s.key
                        val c = s.value
                        Column(Modifier.fillMaxWidth().clickable { filterPkg = p; byApp = false }.padding(horizontal = 18.dp, vertical = 8.dp)) {
                            Text("${appLabelOf(ctx, p)}    $c", fontSize = 14.sp, color = OxColors.onSurface)
                            Text(p, fontSize = 10.sp, color = OxColors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(OxColors.surfaceContainer)) {
                                Box(Modifier.fillMaxWidth(c / maxCount.toFloat()).height(6.dp).background(OxColors.primary))
                            }
                        }
                    }
                }
            }
        } else {
            Text("近期敏感权限使用记录（最新在上，共 ${shown.size} 条）", fontSize = 12.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
            if (shown.isEmpty()) {
                Text("暂无记录。开启上方「记录权限使用」后，应用使用敏感权限会出现在这里。", fontSize = 12.sp, color = OxColors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 18.dp))
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    items(shown) { line ->
                        val pkg = remember(line) { pkgOf(line) }
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    if (pkg.contains(".")) { detailLabel = appLabelOf(ctx, pkg); detailPkg = pkg }
                                }
                                .padding(horizontal = 18.dp, vertical = 6.dp)
                        ) {
                            Text(line, fontSize = 13.sp, color = OxColors.onSurface,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text("›", fontSize = 16.sp, color = OxColors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermChip(text: String, active: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp))
            .background(if (active) OxColors.primary else OxColors.surfaceContainer)
            .clickable { onClick() }.padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(text, fontSize = 13.sp, color = if (active) Color.White else OxColors.onSurface) }
}

private fun appLabelOf(ctx: android.content.Context, pkg: String): String = try {
    val pm = ctx.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
} catch (_: Throwable) { pkg }
