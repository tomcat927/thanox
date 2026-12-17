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
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.UpdateDownloadManager
import com.tomcat927.thanox.pro.core.UpdateManager
import com.tomcat927.thanox.pro.ui.ThanoxApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        maybeRequestNotif()
        if (intent?.getBooleanExtra("install_update", false) == true) {
            val f = UpdateDownloadManager.canonicalApk(this)
            if (f.exists()) UpdateManager.installUpdate(this, f)
        }
        setContent {
            MaterialTheme {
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

    private fun maybeRequestNotif() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
        }
    }
}
