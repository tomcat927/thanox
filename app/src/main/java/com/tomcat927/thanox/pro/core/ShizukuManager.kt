package com.tomcat927.thanox.pro.core

import rikka.shizuku.Shizuku

/** Shizuku 连接/授权状态封装。 */
object ShizukuManager {
    fun status(): String {
        return try {
            if (Shizuku.pingBinder()) "已连接 (uid=${Shizuku.getUid()})" else "未连接"
        } catch (t: Throwable) {
            "未就绪 (${t.javaClass.simpleName})"
        }
    }

    fun hasPermission(): Boolean = try {
        Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun requestPermission(onResult: ((Boolean) -> Unit)? = null) {
        try {
            if (Shizuku.isPreV11()) return
            if (!Shizuku.pingBinder()) return
            if (hasPermission()) { onResult?.invoke(true); return }
            Shizuku.addRequestPermissionResultListener(object : Shizuku.OnRequestPermissionResultListener {
                override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                    onResult?.invoke(grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED)
                    Shizuku.removeRequestPermissionResultListener(this)
                }
            })
            Shizuku.requestPermission(0)
        } catch (_: Throwable) { }
    }
}
