package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** 检查更新 + 安装（FileProvider + 系统安装器，对齐 notion-app-android）。 */
object UpdateManager {
    data class Info(
        val versionCode: Int,
        val tagName: String,
        val apkUrl: String,
        val sha256: String,
        val notes: String
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("update_install_state", Context.MODE_PRIVATE)

    fun check(manifestUrl: String, currentVersionCode: Int): Info? {
        val text = try {
            val conn = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12000; readTimeout = 25000; requestMethod = "GET"
                setRequestProperty("User-Agent", "thanox-update")
                instanceFollowRedirects = true
            }
            Stats.log("update: http=" + conn.responseCode)
            if (conn.responseCode != 200) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } catch (t: Throwable) {
            Stats.log("update fetch err: " + t.javaClass.simpleName + ": " + (t.message ?: ""))
            null
        } ?: return null
        return try {
            val o = JSONObject(text)
            val vc = o.optInt("version_code", 0)
            val apk = o.optString("apk", "")
            val sha = o.optString("apk_sha256", "")
            if (vc <= currentVersionCode || apk.isBlank()) return null
            Info(vc, o.optString("tag_name", ""), apk, sha, o.optString("release_notes", ""))
        } catch (_: Throwable) { null }
    }

    fun hasInstallPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ctx.packageManager.canRequestPackageInstalls()

    fun openInstallSettings(ctx: Context) {
        try {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Throwable) {}
    }

    fun installUpdate(ctx: Context, file: File): String {
        if (!file.exists()) return "更新包不存在"
        if (!hasInstallPermission(ctx)) {
            prefs(ctx).edit().putString("pending_path", file.absolutePath).apply()
            openInstallSettings(ctx)
            return "请先允许「安装未知应用」，返回后自动续装"
        }
        return try {
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
            "已启动系统安装器"
        } catch (e: Throwable) {
            "启动安装器失败: " + (e.message ?: "")
        }
    }

    /** 用户从「安装未知应用」设置返回后调用，自动续装待安装包。 */
    fun resumePendingInstall(ctx: Context) {
        val path = prefs(ctx).getString("pending_path", null) ?: return
        if (!hasInstallPermission(ctx)) return
        prefs(ctx).edit().remove("pending_path").apply()
        val f = File(path)
        if (!f.exists()) return
        installUpdate(ctx, f)
    }
}