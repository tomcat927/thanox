package com.tomcat927.thanox.pro

import android.app.Activity
import android.app.KeyguardManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Stats

/** 应用锁：被锁应用打开时展示的密码解锁页。 */
class LockActivity : ComponentActivity() {
    private val credLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) unlockAndFinish("系统")
    }

    private fun unlockAndFinish(via: String) {
        val pkg = intent.getStringExtra("pkg") ?: ""
        if (pkg.isNotBlank()) Prefs.putStr("applock_unlock_" + pkg, (System.currentTimeMillis() + 60_000).toString())
        Stats.log("应用锁 解锁成功($via)")
        finish()
    }

    private fun launchSystemVerify() {
        val km = getSystemService(KeyguardManager::class.java)
        val i = try { km?.createConfirmDeviceCredentialIntent("应用锁", "验证以解锁") } catch (_: Throwable) { null }
        if (i != null) credLauncher.launch(i)
        else Toast.makeText(this, "未设置系统锁屏，请用 PIN", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        val label = intent.getStringExtra("label") ?: ""
        val mode = Prefs.getStr(Prefs.KEY_APPLOCK_VERIFY_MODE, "pin")
        setContent {
            MaterialTheme {
                BackHandler { } // 阻止返回绕过锁屏
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) { LockScreen(label, mode, { launchSystemVerify() }) { finish() } }
                }
            }
        }
    }

    @Composable
    private fun LockScreen(appLabel: String, mode: String, onSystemVerify: () -> Unit, onUnlocked: () -> Unit) {
        val ctx = LocalContext.current
        val pkg = intent.getStringExtra("pkg") ?: ""
        var pin by remember { mutableStateOf("") }
        var msg by remember { mutableStateOf("") }
        val fr = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }

        Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("🔒", fontSize = 44.sp)
            Spacer(Modifier.height(12.dp))
            Text("应用已锁定", fontSize = 22.sp)
            if (appLabel.isNotBlank()) Text(appLabel, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            if (mode == "system") {
                Button(onClick = { onSystemVerify() }, modifier = Modifier.fillMaxWidth()) { Text("使用系统锁屏验证") }
                Spacer(Modifier.height(8.dp))
                Text("或输入 PIN 兜底", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
            }
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
                label = { Text("输入密码") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth().focusRequester(fr)
            )
            if (msg.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(msg, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = {
                val expect = Prefs.getStr(Prefs.KEY_APPLOCK_PIN, "1234")
                if (pin == expect) {
                    Stats.log("应用锁 解锁成功")
                    if (pkg.isNotBlank()) Prefs.putStr("applock_unlock_" + pkg, (System.currentTimeMillis() + 60_000).toString())
                    Toast.makeText(ctx, "解锁成功", Toast.LENGTH_SHORT).show()
                    onUnlocked()
                } else {
                    msg = "密码错误"
                    Stats.log("应用锁 解锁失败")
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("解锁") }
        }
    }
}
