package com.tomcat927.thanox.pro.ui

import android.widget.Toast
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 拓展「打开其他应用」：应用选择器，点选即拉起该应用。 */
@Composable
fun OpenOtherAppScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var typeFilter by remember { mutableStateOf("三方") }
    var ask by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showRules by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(showSearch) {
        if (showSearch) { focusRequester.requestFocus(); keyboard?.show() }
    }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) }
        ask = Prefs.ask().toSet()
    }
    fun syncAsk(s: Set<String>) {
        Prefs.setAsk(s)
        var cmd = "mkdir -p /data/system/thanox; : > /data/system/thanox/openapp_ask; "
        for (p in s) cmd += "echo $p >> /data/system/thanox/openapp_ask; "
        cmd += "chmod 644 /data/system/thanox/openapp_ask"
        Shell.runSu(cmd)
    }
    val shown = remember(apps, query, typeFilter) {
        apps.filter { a ->
            (query.isBlank() || a.label.contains(query, true) || a.pkg.contains(query, true)) &&
                (typeFilter == "所有" || !a.system)
        }
    }

    if (showRules) {
        LaunchRulesScreen(onBack = { showRules = false })
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (showSearch) { showSearch = false; query = "" } else onBack() }) { Text("←", fontSize = 22.sp) }
            if (showSearch) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("搜索应用") },
                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp).focusRequester(focusRequester)
                )
                TextButton(onClick = { query = "" }) { Text("✕", fontSize = 18.sp) }
            } else {
                Text("打开其他应用", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { showSearch = true }) { Text("🔍", fontSize = 18.sp) }
                TextButton(onClick = { showRules = true }) { Text("规则", fontSize = 14.sp) }
            }
        }
        if (!showSearch) {
            Text("跨应用启动控制：每行「允许/询问」。询问=该应用打开其他应用时被阻止并记录（无浮窗，需 Xposed 模块生效）。",
                fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { typeFilter = "三方" }) {
                Text("三方", fontSize = 14.sp, color = if (typeFilter == "三方") Color(0xFF6B5B95) else Color(0xFF9AA0B4))
            }
            TextButton(onClick = { typeFilter = "所有" }) {
                Text("所有", fontSize = 14.sp, color = if (typeFilter == "所有") Color(0xFF6B5B95) else Color(0xFF9AA0B4))
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(shown, key = { it.pkg }) { a ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        val ok = AppOps.launch(ctx, a.pkg)
                        Toast.makeText(ctx, if (ok) "已打开 ${a.label}" else "打开失败", Toast.LENGTH_SHORT).show()
                    }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    androidx.compose.foundation.layout.Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFFEDEFF6)),
                        contentAlignment = Alignment.Center
                    ) {
                        val icon = remember(a.pkg) { loadAppIcon(ctx, a.pkg) }
                        if (icon != null) Image(bitmap = icon, contentDescription = a.label, modifier = Modifier.size(40.dp))
                        else Text(a.label.take(1), fontSize = 17.sp)
                    }
                    Spacer(Modifier.width(16.dp))
                    Text(a.label, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        if (a.pkg in ask) "询问" else "允许",
                        fontSize = 13.sp,
                        color = if (a.pkg in ask) Color(0xFFB26A00) else Color(0xFF2E7D32),
                        modifier = Modifier.clickable {
                            val s = Prefs.ask()
                            if (a.pkg in s) s.remove(a.pkg) else s.add(a.pkg)
                            syncAsk(s)
                            ask = s.toSet()
                        }.padding(8.dp)
                    )
                }
            }
        }
    }
}
