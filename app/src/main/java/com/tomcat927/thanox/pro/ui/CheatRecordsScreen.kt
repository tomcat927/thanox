package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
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
import com.tomcat927.thanox.pro.core.PrivacyRecords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 隐私记录（对齐官方 CheatRecordViewerActivity）：
 *  - 顶栏 ← / 标题「隐私记录」 / 清空（对齐官方 menu action_reset：clearPrivacyCheatRecords）
 *  - 每条记录：应用图标 + 应用名 + 被伪装的字段(op) + 相对时间（对齐官方 FuzzyDateTimeFormatter.getTimeAgo）+ 伪值
 *  - 无主开关、无筛选（官方 onSetupSwitchBar / onSetupFilter 都隐藏）
 *  - 行不可点（官方 onCreateAppItemViewClickListener 为 Noop）
 *  - 空态说明：需先开对应「伪装」开关 + 打开记录文件（本页进入时自动 ensure 666）
 */
@Composable
fun CheatRecordsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var recs by remember { mutableStateOf<List<PrivacyRecords.Rec>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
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
        recs = withContext(Dispatchers.IO) {
            PrivacyRecords.ensure()
            PrivacyRecords.all()
        }
        loading = false
    }

    LaunchedEffect(Unit) {
        // 进页面先把记录文件建好并置 666（hook 进程是 system/phone），否则永远无记录
        withContext(Dispatchers.IO) { PrivacyRecords.ensure() }
        reload()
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
        Text("隐私记录", fontSize = 26.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        Text("记录每次伪装命中：哪个应用在何时读取了被伪装的字段",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        if (status.isNotBlank()) {
            Text(status, fontSize = 12.sp, color = Color(0xFF6B5B95),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }
        if (!loading) {
            Text("${recs.size} 条", fontSize = 12.sp, color = Color(0xFF9AA0B4),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("读取中…", fontSize = 13.sp, color = Color(0xFF9AA0B4))
            }
            return@Column
        }
        if (recs.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "暂无隐私记录：\n" +
                        "1) 需在应用详情·隐私里开启对应伪装（设备标识 / ANDROID_ID / 序列号）\n" +
                        "2) 需 Xposed 模块生效（LSPosed 作用域含 com.android.phone / providers.settings）\n" +
                        "3) 若已开启「尽力省电」会暂停记录",
                    fontSize = 13.sp, color = Color(0xFF9AA0B4)
                )
            }
            return@Column
        }

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            itemsIndexed(recs) { _, r ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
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
                                    r.op, fontSize = 10.sp, color = Color(0xFF3D5AFE),
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFE3E8FF))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Text(
                                "→ ${r.value}",
                                fontSize = 12.sp, color = Color(0xFF7B7F92),
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(timeAgo(r.millis), fontSize = 11.sp, color = Color(0xFF9AA0B4))
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清空隐私记录") },
            text = { Text("将删除全部伪装访问记录（不影响伪装开关）。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch {
                        withContext(Dispatchers.IO) { PrivacyRecords.clear() }
                        reload()
                        status = "已清空"
                    }
                }) { Text("清空") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } }
        )
    }
}

/** 相对时间（对齐官方 FuzzyDateTimeFormatter.getTimeAgo 的简单版）。 */
private fun timeAgo(ms: Long): String {
    val diff = System.currentTimeMillis() - ms
    if (diff < 0) return "刚刚"
    val sec = diff / 1000
    val min = sec / 60
    val hour = min / 60
    val day = hour / 24
    return when {
        sec < 60 -> "刚刚"
        min < 60 -> "${min}分钟前"
        hour < 24 -> "${hour}小时前"
        day < 30 -> "${day}天前"
        else -> SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
    }
}
