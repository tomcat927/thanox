package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.XposedFiles

/** 精细自启规则：目标包 + intent action / 调用方包名（显式广播/服务）。 */
@Composable
fun StartRulesScreen(onBack: () -> Unit) {
    var actions by remember { mutableStateOf(XposedFiles.lines("start_block_actions")) }
    var callers by remember { mutableStateOf(XposedFiles.lines("start_block_callers")) }
    var pkgA by remember { mutableStateOf("") }
    var act by remember { mutableStateOf("") }
    var pkgC by remember { mutableStateOf("") }
    var caller by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "精细自启规则", onBack = onBack, actions = {})
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(14.dp)) {
            Text("按目标包 + intent action / 调用方包名拦截显式广播与服务启动；目标包名填 * 可匹配隐式广播（需 Xposed）。",
                fontSize = 13.sp, color = OxColors.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))

            Text("阻止指定 Action", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = OxColors.onSurface)
            OutlinedTextField(value = pkgA, onValueChange = { pkgA = it }, label = { Text("目标包名") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = act, onValueChange = { act = it }, label = { Text("action（如 com.foo.PUSH，* 表示全部）") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            TextButton(onClick = {
                if (pkgA.isNotBlank() && act.isNotBlank()) {
                    actions = actions + "$pkgA|$act"
                    XposedFiles.writeLines("start_block_actions", actions)
                }
            }) { Text("添加 Action 规则", color = OxColors.primary) }
            actions.forEach { line ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(line, fontSize = 13.sp, color = OxColors.onSurface, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        actions = actions - line
                        XposedFiles.writeLines("start_block_actions", actions)
                    }) { Text("删除", fontSize = 13.sp, color = OxColors.error) }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("阻止指定调用方", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = OxColors.onSurface)
            OutlinedTextField(value = pkgC, onValueChange = { pkgC = it }, label = { Text("目标包名") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = caller, onValueChange = { caller = it }, label = { Text("调用方包名") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            TextButton(onClick = {
                if (pkgC.isNotBlank() && caller.isNotBlank()) {
                    callers = callers + "$pkgC|$caller"
                    XposedFiles.writeLines("start_block_callers", callers)
                }
            }) { Text("添加调用方规则", color = OxColors.primary) }
            callers.forEach { line ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(line, fontSize = 13.sp, color = OxColors.onSurface, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        callers = callers - line
                        XposedFiles.writeLines("start_block_callers", callers)
                    }) { Text("删除", fontSize = 13.sp, color = OxColors.error) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("说明：规则由 system_server hook 读取并拦截；命中会写入 start_log（block 类型）。",
                fontSize = 12.sp, color = OxColors.onSurfaceVariant)
        }
    }
}