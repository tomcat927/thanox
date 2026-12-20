package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.SceneJson
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SceneJsonScreen(onBack: () -> Unit) {
    var json by remember {
        mutableStateOf(
            """[
  {"name":"demo","condition":"screenOn == true || screenOn == false","actions":["ui.showShortToast(\"JSON OK\");"]}
]"""
        )
    }
    var result by remember { mutableStateOf("") }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "JSON 规则", onBack = onBack, actions = {})
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(14.dp)) {
            Text("官方 JSON 子集：condition 支持 SceneFacts 与 frontPkgChanged/to/pkgKilled/pkgName；action 支持 ui.showShortToast/killer.killPackage/activity.launchProcessForPackage。",
                fontSize = 12.sp, color = OxColors.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = json, onValueChange = { json = it },
                modifier = Modifier.fillMaxWidth().height(240.dp), label = { Text("JSON") })
            TextButton(onClick = {
                scope.launch {
                    val lines = withContext(Dispatchers.IO) { SceneJson.run(ctx, json, mapOf("frontPkgChanged" to true)) }
                    Stats.log("JSON 规则执行: " + lines.joinToString("; "))
                    result = lines.joinToString("\n")
                }
            }) { Text("解析并执行", fontSize = 14.sp, color = OxColors.primary) }
            Text(result, fontSize = 12.sp, color = OxColors.onSurface)
        }
    }
}