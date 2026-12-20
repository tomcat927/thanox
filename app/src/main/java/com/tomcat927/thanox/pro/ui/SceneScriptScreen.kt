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
import com.tomcat927.thanox.pro.core.SceneScript
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 最小场景脚本编辑器：一行一条命令，立即执行。 */
@Composable
fun SceneScriptScreen(onBack: () -> Unit) {
    var script by remember { mutableStateOf("allow com.example.app\nrestrict com.example.other\ncleanall") }
    var result by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(OxColors.background)) {
        OxMediumTopBar(title = "场景脚本", onBack = onBack, actions = {})
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(14.dp)) {
            Text("命令：allow/restrict/kill/freeze/unfreeze/hide/unhide/wakeblock/wakeallow <pkg>，cleanall。每行一条，# 注释。",
                fontSize = 12.sp, color = OxColors.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = script, onValueChange = { script = it },
                modifier = Modifier.fillMaxWidth().height(200.dp),
                label = { Text("脚本") }
            )
            TextButton(onClick = {
                scope.launch {
                    val lines = withContext(Dispatchers.IO) { SceneScript.run(script) }
                    Stats.log("场景脚本执行: " + lines.joinToString("; "))
                    result = lines.joinToString("\n")
                }
            }) { Text("运行", fontSize = 14.sp, color = OxColors.primary) }
            Text(result, fontSize = 12.sp, color = OxColors.onSurface)
        }
    }
}