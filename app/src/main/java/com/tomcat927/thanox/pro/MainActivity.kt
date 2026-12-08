package com.tomcat927.thanox.pro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tomcat927.thanox.pro.core.Shell
import com.tomcat927.thanox.pro.core.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) { HomeScreen() }
            }
        }
    }
}

@androidx.compose.runtime.Composable
fun HomeScreen() {
    var output by remember { mutableStateOf("就绪。") }
    var shizuku by remember { mutableStateOf(ShizukuManager.status()) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Thanox（MyThanox）v0.1", style = MaterialTheme.typography.headlineSmall)
        Text("Shizuku：$shizuku")
        Button(onClick = {
            scope.launch {
                val r = withContext(Dispatchers.IO) { Shell.runSu("id") }
                output = "root 测试输出：\n$r"
            }
        }) { Text("测试 Root（su -c id）") }
        Button(onClick = {
            ShizukuManager.requestPermission { ok ->
                shizuku = ShizukuManager.status() + if (ok) " · 已授权" else " · 未授权"
            }
            shizuku = ShizukuManager.status()
        }) { Text("请求 Shizuku 权限") }
        Text(output)
    }
}
