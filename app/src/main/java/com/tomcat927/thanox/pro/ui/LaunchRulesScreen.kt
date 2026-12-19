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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.OutlinedTextField
import com.tomcat927.thanox.pro.core.LaunchRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 打开其他应用「规则」（对齐官方 LaunchOtherAppRuleActivity）：
 *  - 级联查询模式开关（cascade）：开启后 ALLOW 规则也会再查单应用设置，仅明确配置过单应用设置可覆盖 ALLOW，
 *    DENY 始终优先。开启时在开关下方显示摘要（同官方 launch_other_app_rule_cascade_summary）。
 *  - 规则列表：每行一条规则文本 + 删除按钮；右上「＋」弹输入框新增。
 *  - 语法：`MODE 启动者 目标`（ALLOW/DENY/ASK，`*` 通配），非法输入给出提示。
 */
@Composable
fun LaunchRulesScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var rules by remember { mutableStateOf<List<LaunchRules.Rule>>(emptyList()) }
    var cascade by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }

    suspend fun reload() {
        val (r, c) = withContext(Dispatchers.IO) {
            LaunchRules.migrateLegacy()
            LaunchRules.all() to LaunchRules.cascade()
        }
        rules = r
        cascade = c
    }

    LaunchedEffect(Unit) { reload() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("规则", fontSize = 20.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            TextButton(onClick = {
                try {
                    val ctx = context
                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://tornaco.github.io/Thanox-Docs/zh/guide/launch_other_app.html"))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Throwable) { }
            }) { Text("Wiki", fontSize = 14.sp) }
            TextButton(onClick = { input = ""; error = ""; showAdd = true }) { Text("＋", fontSize = 20.sp) }
        }

        // 级联查询模式（对齐官方 ListItem + Switch）
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("级联查询模式", fontSize = 16.sp, modifier = Modifier.weight(1f))
            Switch(checked = cascade, onCheckedChange = { v ->
                cascade = v
                scope.launch {
                    withContext(Dispatchers.IO) { LaunchRules.setCascade(v) }
                    status = if (v) "级联查询模式已开启" else "级联查询模式已关闭"
                }
            })
        }
        if (cascade) {
            Text(
                "开启后 ALLOW 规则匹配时，还会再查询应用的单独设置；只有用户明确设置过的单独配置才能覆盖 ALLOW 规则。DENY 规则始终优先。",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }
        if (status.isNotBlank()) {
            Text(status, fontSize = 12.sp, color = Color(0xFF6B5B95),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        if (rules.isEmpty()) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    "暂无规则。点右上「＋」添加，例如：\n" +
                        "ALLOW com.tencent.mm com.tencent.qq\n" +
                        "DENY * com.tencent.mm",
                    fontSize = 13.sp, color = Color(0xFF9AA0B4)
                )
            }
            return@Column
        }

        Text("${rules.size} 条规则", fontSize = 12.sp, color = Color(0xFF9AA0B4),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))

        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(rules) { r ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val (chipText, chipBg, chipFg) = when (r.mode) {
                            LaunchRules.Mode.ALLOW -> Triple("ALLOW", Color(0xFFE3F2E5), Color(0xFF2E7D32))
                            LaunchRules.Mode.ASK -> Triple("ASK", Color(0xFFFFF3DC), Color(0xFFB26A00))
                            LaunchRules.Mode.DENY -> Triple("DENY", Color(0xFFFFE6E6), Color(0xFFC62828))
                        }
                        Text(
                            chipText, fontSize = 10.sp, color = chipFg,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(chipBg)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "${r.caller} → ${r.target}",
                            fontSize = 14.sp, fontFamily = FontFamily.Monospace,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "删除", fontSize = 13.sp, color = Color(0xFFC62828),
                            modifier = Modifier.clickable {
                                scope.launch {
                                    withContext(Dispatchers.IO) { LaunchRules.remove(r) }
                                    reload()
                                    status = "已删除规则"
                                }
                            }.padding(8.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("新增规则") },
            text = {
                Column {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it; error = "" },
                        singleLine = true,
                        label = { Text("ALLOW/DENY/ASK 启动者 目标") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (error.isNotBlank()) {
                        Text(error, fontSize = 12.sp, color = Color(0xFFC62828),
                            modifier = Modifier.padding(top = 6.dp))
                    }
                    Text(
                        LaunchRules.SYNTAX_HINT,
                        fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val rule = LaunchRules.parse(input)
                    if (rule == null) {
                        error = "语法不对：需要 模式 + 启动者 + 目标 三段"
                    } else {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { LaunchRules.add(rule) }
                            showAdd = false
                            reload()
                            status = if (ok) "已添加：${rule.text}" else "规则已存在"
                        }
                    }
                }) { Text("添加") }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("取消") }
            }
        )
    }
}
