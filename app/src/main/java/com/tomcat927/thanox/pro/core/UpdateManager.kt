package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * 应用内热更新（v0.10）：
 * 检查远端 manifest（version_code 对比当前）→ 下载 APK → SHA-256 校验 → PackageInstaller 安装。
 * manifest 字段：version_code / tag_name / apk / apk_sha256 / release_notes。
 */
object UpdateManager {

    data class Info(
        val versionCode: Int,
        val tagName: String,
        val apkUrl: String,
        val sha256: String,
        val notes: String
    )

    fun apkFile(context: Context): File {
        val dir = File(context.filesDir, "apk_updates")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "thanox-update.apk")
    }

    /** 读取远端 manifest；失败返回 null。 */
    fun check(manifestUrl: String, currentVersionCode: Int): Info? {
        val text = httpGet(manifestUrl) ?: return null
        return try {
            val o = JSONObject(text)
            val vc = o.optInt("version_code", 0)
            val apk = o.optString("apk", "")
            val sha = o.optString("apk_sha256", "")
            if (vc <= currentVersionCode || apk.isBlank()) return null
            Info(vc, o.optString("tag_name", ""), apk, sha, o.optString("release_notes", ""))
        } catch (_: Throwable) {
            null
        }
    }

    private fun httpGet(url: String): String? = try {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 25000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "thanox-update")
            instanceFollowRedirects = true
        }
        if (conn.responseCode != 200) null
        else conn.inputStream.bufferedReader().use { it.readText() }
    } catch (_: Throwable) {
        null
    }

    /** 下载并流式校验 SHA-256；成功返回文件，失败返回 null。 */
    fun download(context: Context, info: Info, onProgress: (Int) -> Unit): File? {
        val target = apkFile(context)
        val part = File(target.parentFile, "thanox-update.apk.part")
        return try {
            val conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 60000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "thanox-update")
                instanceFollowRedirects = true
            }
            if (conn.responseCode != 200) return null
            val total = conn.contentLengthLong
            val digest = MessageDigest.getInstance("SHA-256")
            var read = 0L
            conn.inputStream.use { input ->
                part.outputStream().use { output ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        digest.update(buf, 0, n)
                        output.write(buf, 0, n)
                        read += n
                        if (total > 0) onProgress(((read * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (info.sha256.isNotBlank() && !actual.equals(info.sha256, ignoreCase = true)) {
                part.delete()
                return null
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            onProgress(100)
            target
        } catch (_: Throwable) {
            part.delete()
            null
        }
    }

    /** 是否允许本 App 安装未知来源应用。 */
    fun canInstall(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        try {
            val it = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + context.packageName))
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(it)
        } catch (_: Throwable) {
        }
    }

    /** 通过 PackageInstaller 提交安装；系统随后弹安装确认。 */
    fun install(context: Context, file: File): Boolean {
        return try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(context.packageName)
            val sessionId = installer.createSession(params)
            val session = installer.openSession(sessionId)
            session.openWrite("thanox-update", 0, file.length()).use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
                session.fsync(out)
            }
            val result = Intent(context, InstallResultReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            val pending = PendingIntent.getBroadcast(context, sessionId, result, flags)
            session.commit(pending.intentSender)
            session.close()
            true
        } catch (_: Throwable) {
            false
        }
    }
}