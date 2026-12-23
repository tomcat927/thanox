package com.tomcat927.thanox.pro.core

import android.app.DownloadManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.io.File
import java.security.MessageDigest

/**
 * 系统 DownloadManager 下载更新包（对齐 notion-app-android）：
 * 交给系统后台下载（进程冻结/被杀不中断）→ 完成后流式 SHA-256 校验 →
 * 落盘 filesDir/apk_updates → 发「更新就绪」通知。
 */
object UpdateDownloadManager {
    private const val PREFS = "update_download_state"
    private const val KEY_ID = "download_id"
    private const val KEY_URL = "download_url"
    private const val KEY_SHA = "expected_sha256"
    private const val KEY_VERIFIED = "verified_sha256"
    private const val KEY_ERR = "last_error"
    private const val SUB_PATH = "apk_updates/thanox-update.apk"
    private const val NOTIF_CHANNEL = "thanox_update"
    private const val NOTIF_ID = 1002

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun canonicalApk(ctx: Context): File {
        val f = File(File(ctx.filesDir, "apk_updates"), "thanox-update.apk")
        f.parentFile?.mkdirs()
        return f
    }

    fun isTracked(ctx: Context, downloadId: Long): Boolean =
        downloadId > 0 && prefs(ctx).getLong(KEY_ID, -1) == downloadId

    fun enqueue(ctx: Context, url: String, sha256: String, title: String): Long {
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val p = prefs(ctx)
        val existing = p.getLong(KEY_ID, -1)
        if (existing > 0 && p.getString(KEY_URL, null) == url) {
            p.edit().putString(KEY_SHA, sha256).apply()
            return existing
        }
        if (existing > 0) try { dm.remove(existing) } catch (_: Throwable) {}
        val req = DownloadManager.Request(Uri.parse(url))
            .setTitle(title)
            .setDescription("Thanox 更新包")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationInExternalFilesDir(ctx, null, SUB_PATH)
        val id = dm.enqueue(req)
        p.edit().putLong(KEY_ID, id).putString(KEY_URL, url).putString(KEY_SHA, sha256)
            .remove(KEY_VERIFIED).remove(KEY_ERR).apply()
        return id
    }

    fun query(ctx: Context, downloadId: Long): Map<String, Any> {
        val p = prefs(ctx)
        var status = DownloadManager.STATUS_FAILED
        var bytes = 0L
        var total = 0L
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        if (dm != null && downloadId > 0) {
            try {
                dm.query(DownloadManager.Query().setFilterById(downloadId)).use { c ->
                    if (c.moveToFirst()) {
                        status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                        bytes = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                        total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    }
                }
            } catch (_: Throwable) { status = DownloadManager.STATUS_FAILED }
        }
        val expected = p.getString(KEY_SHA, null)
        val verified = p.getString(KEY_VERIFIED, null)
        val ready = expected != null && verified?.equals(expected, true) == true &&
            canonicalApk(ctx).exists()
        return mapOf("status" to status, "bytes" to bytes, "total" to total, "ready" to ready)
    }

    /** 校验并落盘；接收器与前台轮询共用，幂等。 */
    fun processCompleted(ctx: Context, downloadId: Long) {
        val p = prefs(ctx)
        val expected = p.getString(KEY_SHA, null) ?: return
        if (p.getString(KEY_VERIFIED, null)?.equals(expected, true) == true &&
            canonicalApk(ctx).exists()
        ) return
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        val uri = try { dm.getUriForDownloadedFile(downloadId) } catch (_: Throwable) { null }
        if (uri == null) { p.edit().putString(KEY_ERR, "download missing").apply(); return }
        val target = canonicalApk(ctx)
        val part = File(target.parentFile, "thanox-update.apk.part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                part.outputStream().use { out ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        digest.update(buf, 0, n); out.write(buf, 0, n)
                    }
                }
            } ?: throw IllegalStateException("无法读取下载内容")
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actual.equals(expected, true)) {
                part.delete(); p.edit().putString(KEY_ERR, "sha256 mismatch").apply()
                try { dm.remove(downloadId) } catch (_: Throwable) {}
                return
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) { part.copyTo(target, overwrite = true); part.delete() }
            p.edit().putString(KEY_VERIFIED, actual).remove(KEY_ID).remove(KEY_URL).apply()
            try { dm.remove(downloadId) } catch (_: Throwable) {}
            showReadyNotification(ctx)
        } catch (e: Exception) {
            part.delete(); p.edit().putString(KEY_ERR, e.message ?: "copy failed").apply()
        }
    }

    fun showReadyNotification(ctx: Context) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(NOTIF_CHANNEL, "更新通知", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            // 引擎已无自带 UI（退休旧 UI）：通知点击打开 port（官方 UI 壳）。
            val launch = ctx.packageManager.getLaunchIntentForPackage("github.tornaco.android.thanos.pro")
            val n = android.app.Notification.Builder(ctx, NOTIF_CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Thanox 更新就绪")
                .setContentText("点击打开")
                .setAutoCancel(true)
                .apply {
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        setContentIntent(
                            PendingIntent.getActivity(
                                ctx, 0, launch,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                        )
                    }
                }
                .build()
            nm.notify(NOTIF_ID, n)
        } catch (_: Throwable) {}
    }
}