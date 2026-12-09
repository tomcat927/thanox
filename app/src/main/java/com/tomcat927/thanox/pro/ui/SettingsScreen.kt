package com.tomcat927.thanox.pro.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.Backup
import com.tomcat927.thanox.pro.core.Rules
import com.tomcat927.thanox.pro.core.Shell
import com.tomcat927.thanox.pro.core.ShizukuManager
import com.tomcat927.thanox.pro.core.Stats
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.UpdateManager
import com.tomcat927.thanox.pro.core.UpdateDownloadManager
import android.app.DownloadManager
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

private fun backendLabelText(): String = when {
    ShizukuManager.canExec() -> "Shizuku ✓"
    Shell.hasRoot() -> "Root ✓"
    else -> "未授权（请授权 Shizuku 或 root）"
}

private const val DEFAULT_MANIFEST = "https://github.com/tomcat927/thanox/releases/latest/download/latest.json"

private fun currentVersionCode(ctx: Context): Int = try {
    val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
    if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else pi.versionCode
} catch (_: Throwable) {
    0
}

private fun copyToClipboard(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("thanox", text))
}

@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    var backend by remember { mutableStateOf("检测中…") }
    var ioText by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val updateScope = rememberCoroutineScope()
    var manifest by remember { mutableStateOf(Prefs.getStr(Prefs.KEY_UPDATE_MANIFEST, DEFAULT_MANIFEST)) }
    var upInfo by remember { mutableStateOf<UpdateManager.Info?>(null) }
    var upStatus by remember { mutableStateOf("") }
    var upProgress by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        backend = withContext(Dispatchers.IO) { backendLabelText() }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("设置", style = MaterialTheme.typography.titleMedium)

        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("应用更新", fontSize = 15.sp)
                OutlinedTextField(
                    value = manifest,
                    onValueChange = { manifest = it; Prefs.putStr(Prefs.KEY_UPDATE_MANIFEST, it) },
                    label = { Text("manifest 地址（latest.json）") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        updateScope.launch {
                            upStatus = "检查中…"
                            val vc = currentVersionCode(ctx)
                            val info = withContext(Dispatchers.IO) { UpdateManager.check(manifest, vc) }
                            upInfo = info
                            upStatus = if (info != null) "发现新版本 v${info.versionCode}（当前 $vc）" else "已是最新（当前 $vc）"
                        }
                    }) { Text("检查更新") }
                    if (upInfo != null) {
                        Button(onClick = {
                            updateScope.launch {
                                val info = upInfo ?: return@launch
                                upStatus = "下载中…"; upProgress = 0
                                val id = withContext(Dispatchers.IO) {
                                    UpdateDownloadManager.enqueue(ctx, info.apkUrl, info.sha256, "Thanox v${info.versionCode}")
                                }
                                if (id <= 0) { upStatus = "下载器启动失败"; return@launch }
                                while (true) {
                                    val q = withContext(Dispatchers.IO) { UpdateDownloadManager.query(ctx, id) }
                                    val total = q["total"] as Long
                                    val bytes = q["bytes"] as Long
                                    if (total > 0) upProgress = ((bytes * 100) / total).toInt().coerceIn(0, 100)
                                    if (q["ready"] as Boolean) break
                                    if ((q["status"] as Int) == DownloadManager.STATUS_FAILED) {
                                        upStatus = "系统下载失败"; return@launch
                                    }
                                    delay(700)
                                }
                                withContext(Dispatchers.IO) { UpdateDownloadManager.processCompleted(ctx, id) }
                                upStatus = "下载完成·SHA 校验通过，准备安装"
                                upStatus = UpdateManager.installUpdate(ctx, UpdateDownloadManager.canonicalApk(ctx))
                            }
                        }) { Text("下载并安装") }
                    }
                }
                if (upProgress in 1..99) Text("下载进度：$upProgress%", fontSize = 12.sp)
                if (upStatus.isNotBlank()) Text(upStatus, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                if (upInfo?.notes?.isNotBlank() == true) Text(upInfo!!.notes, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text("执行后端：$backend", fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                Button(onClick = {
                    if (!ShizukuManager.hasPermission()) {
                        ShizukuManager.requestPermission { backend = backendLabelText() }
                    }
                    backend = backendLabelText()
                }) { Text("请求 Shizuku 授权 / 刷新") }
            }
        }

        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("导入 / 导出", fontSize = 15.sp)
                Text(
                    "导出当前压名单+设置+场景为 JSON；或粘贴 JSON 后导入。",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val backupFile = File(ctx.filesDir, "thanox_backup.json")
                    Button(onClick = {
                        val j = Backup.export()
                        ioText = j
                        msg = try {
                            backupFile.writeText(j)
                            "已导出到 files/thanox_backup.json"
                        } catch (e: Throwable) {
                            "写文件失败：${e.message}"
                        }
                    }) { Text("导出") }
                    Button(onClick = {
                        val j = if (ioText.isNotBlank()) ioText
                        else if (backupFile.exists()) backupFile.readText() else ""
                        val ok = Backup.import(j)
                        if (ok) {
                            msg = "导入成功，正在重放规则…"
                            Thread {
                                val n = Rules.reapplyAll()
                                Stats.log("导入后重放 $n 个")
                            }.start()
                        } else {
                            msg = "导入失败：无可用 JSON"
                        }
                    }) { Text("导入") }
                    Button(onClick = { copyToClipboard(ctx, ioText); msg = "已复制到剪贴板" }) { Text("复制") }
                }
                OutlinedTextField(
                    value = ioText, onValueChange = { ioText = it },
                    label = { Text("JSON") }, minLines = 4, modifier = Modifier.fillMaxWidth()
                )
                if (msg.isNotBlank()) Text(msg, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
            }
        }

        Card {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text("Thanox v0.11.0", fontSize = 15.sp)
                Text("github.com/tomcat927/thanox", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("纯 GitHub Actions 构建 · 无本地 Android 环境", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
