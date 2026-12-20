package com.tomcat927.thanox.pro

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.tomcat927.thanox.pro.core.AppOps
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.UpdateDownloadManager
import com.tomcat927.thanox.pro.core.UpdateManager
import com.tomcat927.thanox.pro.ui.ThanoxApp
import com.tomcat927.thanox.pro.ui.OxColors
import com.tomcat927.thanox.pro.ui.oxDarkColorScheme
import com.tomcat927.thanox.pro.ui.oxLightColorScheme
import com.tomcat927.thanox.pro.ui.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        ThemeMode.load()
        sanitizeProtectedLists()
        maybeRequestNotif()
        // 若守护服务本应开启（曾启用过），打开 App 时自动拉起，确保前台/白名单豁免文件持续更新
        if (Prefs.getBool(Prefs.KEY_SERVICE_ENABLED, false)) {
            try {
                androidx.core.content.ContextCompat.startForegroundService(
                    this, android.content.Intent(this, com.tomcat927.thanox.pro.core.CleanupService::class.java)
                )
            } catch (_: Throwable) {}
        }
        if (Prefs.getBool(com.tomcat927.thanox.pro.core.CurrentActivityOverlayService.PREF_KEY, false)) {
            com.tomcat927.thanox.pro.core.CurrentActivityOverlayService.start(this)
        }
        if (intent?.getBooleanExtra("install_update", false) == true) {
            val f = UpdateDownloadManager.canonicalApk(this)
            if (f.exists()) UpdateManager.installUpdate(this, f)
        }
        setContent {
            val dark = when (ThemeMode.mode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            val dyn = ThemeMode.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val scheme = when {
                dyn && dark -> dynamicDarkColorScheme(this@MainActivity)
                dyn && !dark -> dynamicLightColorScheme(this@MainActivity)
                dark -> oxDarkColorScheme()
                else -> oxLightColorScheme()
            }
            OxColors.systemDark = dark
            MaterialTheme(colorScheme = scheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // Android 15+ 强制 edge-to-edge：给根布局留出状态栏/导航栏(含任务栏)内边距
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) { ThanoxApp() }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        UpdateManager.resumePendingInstall(this)
    }

    /** 全局白名单：把系统/核心/自身应用从本地各名单移除，避免误伤系统应用。 */
    private fun sanitizeProtectedLists() {
        if (!Prefs.getBool(Prefs.KEY_GLOBAL_WHITELIST, true)) return
        Thread {
            try {
                val prot = AppOps.systemProtected(this)
                fun clean(get: () -> MutableSet<String>, set: (Set<String>) -> Unit) {
                    val s = get()
                    val n = s.filterNot { it in prot }.toHashSet()
                    if (n.size != s.size) set(n)
                }
                clean(Prefs::allow, Prefs::setAllow)
                clean(Prefs::protect, Prefs::setProtect)
                clean(Prefs::taskClean, Prefs::setTaskClean)
                clean(Prefs::freeze, Prefs::setFreeze)
                clean(Prefs::applockLocal, Prefs::setApplockLocal)
            } catch (_: Throwable) {
            }
        }.start()
    }

    private fun maybeRequestNotif() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }
}
