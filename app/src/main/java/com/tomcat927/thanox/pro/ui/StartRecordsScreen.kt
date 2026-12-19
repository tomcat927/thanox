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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import com.tomcat927.thanox.pro.core.StartRecords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 自启详细记录（对齐官方 DetailedStartRecordsActivity）：
 *  - 顶栏 ← / 标题 / 搜索 / 刷新 / 「清空」菜单
 *  - 两个 chip「允许」「阻止」多选筛选（对齐官方 showAllowed / showBlocked）
 *  - 每条记录：应用图标 + 应用名 + 允许(绿)/阻止(红) 徽标 + 时间 + 「方法：服务/广播/Provider/Activity」+「由 X 发起」
 *  - 点条目 → 弹窗显示完整字段（对齐官方 fullDesc：Method/Reason/Checker/Request）
 *  - 支持只当前应用（targetPkg），以及在列表上显示该应用被拦次数
 */
@Composable
fun StartRecordsScreen(
    onBack: () -> Unit,
    targetPkg: String? = null,
    targetLabel: String = "",
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var recs by remember { mutableStateOf<List<StartRecords.Rec>>(emptyList()) }
    var showAllowed by remember { mutableStateOf(true) }
    var showBlocked by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf<StartRecords.Rec?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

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
        loading = true
        recs = withContext(Dispatchers.IO) { StartRecords.all(targetPkg, limit = 800) }
        loading = false
    }

    LaunchedEffect(targetPkg) {
        reload()
    }

    val shown = remember(recs, showAllowed, showBlocked) {
        recs.filter { if (it.allowed) showAllowed else showBlocked }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { scope.launch { reload(); status = "已刷新" } }) { Text("刷新", fontSize = 14.sp) }
            TextButton(onClick = { confirmClear = true }) { Text("清空", fontSize = 14.sp) }
        }
        Text(
            if (targetPkg == null) "查看详细记录" else "详细记录：${targetLabel.ifBlank { targetPkg }}",
            fontSize = 26.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        // 允许 / 阻止 筛选（官方两个独立 chip，可同时勾选）
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip("允许", showAllowed, Color(0xFF2E7D32)) { showAllowed = !showAllowed }
            Spacer(Modifier.width(8.dp))
            FilterChip("阻止", showBlocked, Color(0xFFC0392B)) { showBlocked = !showBlocked }
            Spacer(Modifier.weight(1f))
            Text("${shown.size} 条", fontSize = 12.sp, color = Color(0xFF9AA0B4))
        }

        if (status.isNotBlank()) {
            Text(status, fontSize = 12.sp, color = Color(0xFF6B5B95),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        if (!showAllowed && !showBlocked) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("请至少勾选「允许」或「阻止」", fontSize = 13.sp, color = Color(0xFF9AA0B4))
            }
            return@Column
        }

        if (shown.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (loading) "读取中…" else
                        "暂无记录：需 Xposed 模块生效后才会记录后台启动；\n" +
                            "若已开启「尽力省电」会暂停记录。",
                    fontSize = 13.sp, color = Color(0xFF9AA0B4)
                )
            }
            return@Column
        }

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            itemsIndexed(shown) { idx, r ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp)
                        .clickable { detail = r },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFEDEFF6)),
                            contentAlignment = Alignment.Center
                        ) {
                            val icon = remember(r.pkg) { loadAppIcon(ctx, r.pkg) }
                            if (icon != null) androidx.compose.foundation.Image(
                                bitmap = icon, contentDescription = labelOf(r.pkg),
                                modifier = Modifier.size(30.dp)
                            ) else Text(labelOf(r.pkg).take(1), fontSize = 14.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    labelOf(r.pkg), fontSize = 14.sp, fontWeight = FontWeight.Medium,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (r.allowed) "允许" else "阻止",
                                    fontSize = 10.sp,
                                    color = if (r.allowed) Color(0xFF2E7D32) else Color(0xFFC0392B),
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .background(if (r.allowed) Color(0xFFE1F2E3) else Color(0xFFFBE3E3))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                "方法：${methodLabel(r.method)}" +
                                    (if (r.starter.isBlank()) "" else "  ·  由 ${r.starter} 发起"),
                                fontSize = 12.sp, color = Color(0xFF7B7F92),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(r.time, fontSize = 11.sp, color = Color(0xFF9AA0B4))
                    }
                }
            }
        }
    }

    detail?.let { r ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(labelOf(r.pkg), fontSize = 16.sp) },
            text = {
                Text(
                    buildString {
                        appendLine("结果：${if (r.allowed) "允许" else "阻止"}")
                        appendLine("时间：${r.time}")
                        appendLine("方法：${methodLabel(r.method)}")
                        appendLine("来源：${r.starter.ifBlank { "未知" }}")
                        appendLine("包名：${r.pkg}")
                        append("记录文件：/data/system/thanox/start_log")
                    },
                    fontSize = 13.sp
                )
            },
            confirmButton = { TextButton(onClick = { detail = null }) { Text("关闭") } }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空启动记录") },
            text = { Text("将删除全部「允许/阻止」启动记录（不影响拦截名单）。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch {
                        withContext(Dispatchers.IO) { StartRecords.clear() }
                        reload()
                        status = "已清空"
                    }
                }) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } }
        )
    }
}

/** 官方 getStartMethodDesc 的中文对应。 */
private fun methodLabel(method: String): String = when (method.lowercase()) {
    "activity" -> "Activity"
    "top activity" -> "栈顶 Activity"
    "pre activity" -> "前置 Activity"
    "pre top activity" -> "前置栈顶 Activity"
    "broadcast" -> "广播"
    "content provider", "contentprovider" -> "内容提供者"
    "service" -> "服务"
    "restart service" -> "服务重启"
    "?" -> "未知"
    else -> method
}

@Composable
private fun FilterChip(text: String, checked: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (checked) accent.copy(alpha = 0.14f) else Color(0xFFEDEFF6))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            (if (checked) "✓ " else "") + text,
            fontSize = 13.sp,
            color = if (checked) accent else Color(0xFF6B7080)
        )
    }
}
