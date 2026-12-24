package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

object UpdateManager {
    private const val PROXY_PREFIX = "https://gh-proxy.com/"
    private const val OWNER = "tomcat927"
    private const val REPO = "thanox"
    private const val MANIFEST_URL =
        PROXY_PREFIX + "https://github.com/" + OWNER + "/" + REPO + "/releases/latest/download/latest.json"
    private const val API_URL = "https://api.github.com/repos/" + OWNER + "/" + REPO + "/releases/latest"

    private const val PREF = "thanox_update"
    const val KEY_AUTO = "auto_check"
    const val KEY_DIRECT = "direct_update"
    const val KEY_NOTIF = "download_notification"

    data class Info(
        val versionCode: Int,
        val versionName: String,
        val tagName: String,
        val downloadUrl: String,
        val fallbackDownloadUrl: String,
        val sha256: String,
        val fallbackSha256: String,
        val releaseUrl: String,
        val notes: String
    ) {
        /** 展示用版本：精确到分钟（yyyy.MM.dd HH:mm），由 versionCode 反推构建时刻，可区分同日多版；绝不裸露 versionCode 数字。 */
        fun display(): String = UpdateManager.prettyVersion(versionName, versionCode)
    }

    /** 可读版本（yyyy.MM.dd HH:mm）：名称已含「日期+时分」则直接用；否则由 versionCode 反推构建时刻（分钟级，同日多版可区分）；再退回名称/数字。 */
    fun prettyVersion(name: String?, code: Int): String {
        val full = name?.let { Regex("\\d{4}\\.\\d{1,2}\\.\\d{1,2}[ T]\\d{1,2}:\\d{2}").find(it)?.value?.replace('T', ' ') }
        if (full != null) return full
        if (code > 0) return dateFromVersionCode(code)
        val d = name?.let { Regex("\\d{4}\\.\\d{1,2}\\.\\d{1,2}").find(it)?.value }
        return d ?: name?.takeIf { it.isNotBlank() } ?: ("v" + code)
    }

    /** 把 versionCode（自 2020-01-01 UTC 起分钟数）反推为构建时刻 yyyy.MM.dd HH:mm（设备本地时区，精确到分钟，可区分同日多版）。 */
    fun dateFromVersionCode(code: Int): String = try {
        val t = java.time.Instant.parse("2020-01-01T00:00:00Z").plusSeconds(code.toLong() * 60L)
        java.time.format.DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm").withZone(java.time.ZoneId.systemDefault()).format(t)
    } catch (_: Throwable) { "v" + code }

    /** 从 tag（如 v2026.12.23-3669329 / v2026.12.23）提取日期部分；取不到返回空串。 */
    private fun dateFromTag(tag: String): String =
        Regex("^v?(\\d{4}\\.\\d{1,2}\\.\\d{1,2})").find(tag)?.groupValues?.get(1) ?: ""

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun isDirect(ctx: Context) = prefs(ctx).getBoolean(KEY_DIRECT, true)
    fun isNotif(ctx: Context) = prefs(ctx).getBoolean(KEY_NOTIF, true)
    fun isAuto(ctx: Context) = prefs(ctx).getBoolean(KEY_AUTO, true)
    fun setBool(ctx: Context, key: String, v: Boolean) { prefs(ctx).edit().putBoolean(key, v).apply() }

    private fun openConn(url: String, forceProxy: Boolean, direct: Boolean): HttpURLConnection {
        val u = URL(url)
        val c = if (direct && !forceProxy) u.openConnection(Proxy.NO_PROXY) as HttpURLConnection
        else u.openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 25000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "thanox-update")
        return c
    }

    /** 抓取文本，返回 (正文, 错误原因)。正文为 null 时第二项是失败原因（HTTP 码/异常），便于区分失败与“已是最新”。 */
    private fun httpGetDetailed(url: String, forceProxy: Boolean, direct: Boolean, accept: String?): Pair<String?, String?> = try {
        val c = openConn(url, forceProxy, direct)
        if (accept != null) c.setRequestProperty("Accept", accept)
        val code = c.responseCode
        Stats.log("update: http=" + code + " url=" + url.take(60))
        if (code != 200) null to ("HTTP " + code) else c.inputStream.bufferedReader().use { it.readText() to null }
    } catch (t: Throwable) {
        val m = t.javaClass.simpleName + (t.message?.let { ": $it" } ?: "")
        Stats.log("update fetch err: " + m + " url=" + url.take(60))
        null to m
    }

    /** 检查结果：区分「有新版本」「已最新」「检查失败（网络/DNS）」，避免把抓取失败误报成“已是最新”。 */
    sealed class CheckResult {
        data class Found(val info: Info) : CheckResult()
        object UpToDate : CheckResult()
        data class Error(val reason: String) : CheckResult()
    }

    fun checkForUpdate(ctx: Context, currentVersionCode: Int): CheckResult {
        val direct = isDirect(ctx)
        val errors = ArrayList<String>()

        fun parseManifest(text: String): Info? = try {
            val o = JSONObject(text)
            val vc = o.optInt("version_code", 0)
            val tag = o.optString("tag_name", "")
            val apk = o.optString("apk", "")
            val gApk = o.optString("github_apk", apk)
            val sha = o.optString("apk_sha256", "")
            val gSha = o.optString("github_apk_sha256", sha)
            val vn = o.optString("version_name", "").ifBlank { dateFromTag(tag) }.ifBlank { dateFromVersionCode(vc) }
            if (vc <= 0 || apk.isBlank()) { errors.add("latest.json 字段无效"); null }
            else Info(vc, vn, tag, apk, gApk, sha, gSha,
                o.optString("release_url", ""), o.optString("release_notes", ""))
        } catch (t: Throwable) { errors.add("latest.json 解析失败: " + t.javaClass.simpleName); null }

        fun parseApi(text: String): Info? = try {
            val o = JSONObject(text)
            val tag = o.optString("tag_name", "")
            val assets = o.optJSONArray("assets") ?: JSONArray()
            var apkUrl = ""
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name", "")
                if (name.endsWith(".apk")) { apkUrl = a.optString("browser_download_url", ""); break }
            }
            val vc = versionCodeFromTag(tag)
            val vn = dateFromTag(tag).ifBlank { dateFromVersionCode(vc) }
            if (vc <= 0 || apkUrl.isBlank()) { errors.add("GitHub API 字段无效"); null }
            else Info(vc, vn, tag, PROXY_PREFIX + apkUrl, apkUrl, "", "", o.optString("html_url", ""), o.optString("body", ""))
        } catch (t: Throwable) { errors.add("GitHub API 解析失败: " + t.javaClass.simpleName); null }

        fun tryManifest(forceProxy: Boolean): Info? {
            val (text, err) = httpGetDetailed(MANIFEST_URL, forceProxy, direct, null)
            if (text == null) { err?.let { errors.add("latest.json " + it) }; return null }
            return parseManifest(text)
        }
        fun tryApi(forceProxy: Boolean): Info? {
            val (text, err) = httpGetDetailed(API_URL, forceProxy, direct, "application/vnd.github+json")
            if (text == null) { err?.let { errors.add("GitHub API " + it) }; return null }
            return parseApi(text)
        }

        var info = tryManifest(false) ?: tryApi(false)
        if (info == null) {
            Stats.log("update: retry with system proxy")
            info = tryManifest(true) ?: tryApi(true)
        }
        if (info == null) {
            val reason = errors.distinct().joinToString(" / ").ifBlank { "未知网络错误" }
            Stats.log("update: check failed: " + reason)
            return CheckResult.Error(reason)
        }
        Stats.log("update: current=" + currentVersionCode + " latest=" + info.versionCode)
        return if (info.versionCode > currentVersionCode) CheckResult.Found(info) else CheckResult.UpToDate
    }

    private fun versionCodeFromTag(tag: String): Int {
        // 优先解析 -<数字> 后缀（如 v2026.12.21-3600000）
        Regex("-(\\d+)$").find(tag)?.let { return it.groupValues[1].toIntOrNull() ?: 0 }
        // 兼容 vYYYY.MM.DD：转成「自 2020-01-01 UTC 起的分钟数」，与 build.gradle 的 versionCode 同口径
        val m = Regex("^v?(\\d{4})\\.(\\d{1,2})\\.(\\d{1,2})$").find(tag) ?: return 0
        return try {
            val epoch = java.time.LocalDate.of(
                m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()
            ).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
            val base = java.time.Instant.parse("2020-01-01T00:00:00Z").toEpochMilli()
            if (epoch < base) 0 else ((epoch - base) / 60_000L).toInt()
        } catch (_: Throwable) { 0 }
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
        } catch (e: Throwable) { "启动安装器失败: " + (e.message ?: "") }
    }

    fun resumePendingInstall(ctx: Context) {
        val path = prefs(ctx).getString("pending_path", null) ?: return
        if (!hasInstallPermission(ctx)) return
        prefs(ctx).edit().remove("pending_path").apply()
        val f = File(path)
        if (!f.exists()) return
        installUpdate(ctx, f)
    }
}