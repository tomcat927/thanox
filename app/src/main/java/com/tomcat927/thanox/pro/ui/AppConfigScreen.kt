package com.tomcat927.thanox.pro.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.Stats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppConfigScreen(pkg: String, label: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var bg by remember { mutableStateOf(false) }
    var any by remember { mutableStateOf(false) }
    var wake by remember { mutableStateOf(false) }
    var standby by remember { mutableStateOf(false) }
    var suspended by remember { mutableStateOf(false) }
    var disabled by remember { mutableStateOf(false) }
    var inRestricted by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var confirmDisable by remember { mutableStateOf(false) }

    suspend fun refresh() {
        withContext(Dispatchers.IO) {
            bg = AppOps.readOp(pkg, "RUN_IN_BACKGROUND").contains("ignore")
            any = AppOps.readOp(pkg, "RUN_ANY_IN_BACKGROUND").contains("ignore")
            wake = AppOps.readOp(pkg, "WAKE_LOCK").contains("ignore")
            val b = AppOps.readBucket(pkg)
            standby = b.contains("restricted") || b.trim().contains("45")
            suspended = AppOps.isSuspended(pkg)
            disabled = AppOps.isDisabled(pkg)
            inRestricted = Prefs.restricted().contains(pkg)
        }
    }
    LaunchedEffect(pkg) { refresh() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←", fontSize = 22.sp) }
            Spacer(Modifier.weight(1f))
            Text("⚙", fontSize = 18.sp, modifier = Modifier.padding(12.dp))
        }

        Section("应用信息")
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFEDEFF6)), contentAlignment = Alignment.Center) {
                val ic = remember(pkg) { loadAppIcon(ctx, pkg) }
                if (ic != null) Image(bitmap = ic, contentDescription = label, modifier = Modifier.size(36.dp))
                else Text(label.take(1), fontSize = 16.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(label, fontSize = 17.sp)
                Text(pkg, fontSize = 11.sp, color = Color(0xFF9AA0B4))
            }
        }

        Section("配置项")
        Item("后台运行", "允许应用在后台运行（关闭=忽略后台）", bg) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "RUN_IN_BACKGROUND", if (v) "ignore" else "default") }
                status = "后台运行 -> ${if (v) "ignore" else "default"}"; refresh()
            }
        }
        Item("后台任意", "常驻后台 / 关联启动", any) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "RUN_ANY_IN_BACKGROUND", if (v) "ignore" else "default") }
                status = "后台任意 -> ${if (v) "ignore" else "default"}"; refresh()
            }
        }
        Item("唤醒锁", "允许持有唤醒锁", wake) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setOp(pkg, "WAKE_LOCK", if (v) "ignore" else "allow") }
                status = "唤醒锁 -> ${if (v) "ignore" else "allow"}"; refresh()
            }
        }
        Item("待机桶受限", "把应用限制到受限待机桶", standby) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { AppOps.setStandby(pkg, if (v) "restricted" else "active") }
                status = "待机桶 -> ${if (v) "restricted" else "active"}"; refresh()
            }
        }
        Item("冻结", "暂停应用（pm suspend）", suspended) { v ->
            scope.launch {
                withContext(Dispatchers.IO) { if (v) AppOps.suspendApp(pkg) else AppOps.unsuspendApp(pkg) }
                Stats.log("详情 冻结 ${pkg} -> $v"); status = "冻结 -> $v"; refresh()
            }
        }
        Item("停用应用", "pm disable-user（可在此启用）", disabled) { v ->
            if (v) confirmDisable = true else scope.launch {
                withContext(Dispatchers.IO) { AppOps.enableApp(pkg) }
                Stats.log("详情 启用 ${pkg}"); status = "已启用"; refresh()
            }
        }

        Item("后台启动", "允许自启动 / 关联启动（本版仅记录，设备未暴露自启 op）", false, enabled = false) {}
        Item("任务清理", "清除最近任务后同时清理后台（加入压名单 / 划卡即停）", inRestricted) { v ->
            val r = Prefs.restricted()
            if (v) r.add(pkg) else r.remove(pkg)
            Prefs.setRestricted(r)
            inRestricted = r.contains(pkg)
            Stats.log("详情 任务清理 ${pkg} -> $v"); status = "任务清理 -> $v"
        }
        Item("隐匿", "隐私伪装（需 Xposed，本版不支持）", false, enabled = false) {}
        Item("受监视的应用", "应用使用权限时提醒（需 Xposed，本版不支持）", false, enabled = false) {}
        Item("通知亮屏", "收到通知时亮屏（需 Xposed，本版不支持）", false, enabled = false) {}

        Section("操作")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch { withContext(Dispatchers.IO) { AppOps.forceStop(listOf(pkg)) }; Stats.log("详情强停 $pkg"); status = "已强停"; refresh() }
            }) { Text("强停") }
            Button(onClick = { status = if (AppOps.launch(ctx, pkg)) "已请求打开" else "打开失败" }) { Text("打开") }
            Button(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { AppOps.restrict(listOf(pkg)) }
                    val r = Prefs.restricted(); r.add(pkg); Prefs.setRestricted(r)
                    Stats.log("详情压 $pkg"); status = "已压（加入压名单）"; refresh()
                }
            }) { Text("压全部") }
            Button(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { AppOps.allow(listOf(pkg)) }
                    val r = Prefs.restricted(); r.remove(pkg); Prefs.setRestricted(r)
                    Stats.log("详情放 $pkg"); status = "已放行（移出压名单）"; refresh()
                }
            }) { Text("放全部") }
        }
        if (status.isNotBlank()) Text(status, fontSize = 12.sp, color = Color(0xFF6B5B95),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
        Spacer(Modifier.size(8.dp))
    }

    if (confirmDisable) {
        AlertDialog(
            onDismissRequest = { confirmDisable = false },
            title = { Text("停用应用？") },
            text = { Text("将执行 pm disable-user 停用 $pkg，可在此启用；系统关键应用已受保护。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisable = false
                    scope.launch {
                        withContext(Dispatchers.IO) { AppOps.disableApp(pkg) }
                        Stats.log("详情 停用 $pkg"); status = "已请求停用"; refresh()
                    }
                }) { Text("停用") }
            },
            dismissButton = { TextButton(onClick = { confirmDisable = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(title, fontSize = 13.sp, color = Color(0xFF9AA0B4),
        modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 4.dp))
}

@Composable
private fun Item(title: String, summary: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 16.sp)
            Text(summary, fontSize = 11.sp, color = Color(0xFF9AA0B4))
        }
        Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
    }
}