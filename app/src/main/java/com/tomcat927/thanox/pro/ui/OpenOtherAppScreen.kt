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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppEntry
import com.tomcat927.thanox.pro.core.AppOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 拓展「打开其他应用」：应用选择器，点选即拉起该应用。 */
@Composable
fun OpenOtherAppScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("三方") }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { AppOps.listLaunchable(ctx) } }
    val shown = remember(apps, query, typeFilter) {
        apps.filter { a ->
            (query.isBlank() || a.label.contains(query, true) || a.pkg.contains(query, true)) &&
                (typeFilter == "所有" || !a.system)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Text("打开其他应用", fontSize = 20.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 6.dp))
        }
        Text("官方能力为跨应用启动控制（每行「询问/允许」，需 Xposed）；本版为启动器降级，仅提供打开应用入口。",
            fontSize = 12.sp, color = Color(0xFF9AA0B4), modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("搜索") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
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
                }
            }
        }
    }
}
