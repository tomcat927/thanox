package com.tomcat927.thanox.pro.core

/**
 * 状态栏通知记录的文件后端。开关/包名由 UI 经 XposedFiles 通道写入，
 * system_server 里的 HookEntry 直接追加日志，应用端只通过 XposedFiles 读取。
 */
object NotificationRecords {
    private const val ENABLED = "notif_record_enabled"
    private const val ALL_PKGS = "notif_record_all"
    private const val PKGS = "notif_record_apps"
    private const val LOG = "notif_record_log"
    private const val MAX_LOG_BYTES = 512_000
    private const val ROTATE_KEEP_LINES = 200

    private val rotateLock = Any()

    data class LogEntry(
        val creationTime: Long,
        val whenMills: Long,
        val pkgName: String,
        val userId: Int,
        val notificationId: Int,
        val notificationIdText: String,
        val channelId: String,
        val title: String,
        val content: String,
        val tickerText: String,
        val visibility: Int,
        val foreground: Boolean,
        val autoCancel: Boolean,
    )

    private fun directFlag(name: String): Boolean = try {
        val f = java.io.File("/data/system/thanox_x/$name")
        f.exists() && f.canRead() && f.readText().trim() == "1"
    } catch (_: Throwable) {
        false
    }

    private fun directPkgs(): Set<String> = try {
        val f = java.io.File("/data/system/thanox_x/$PKGS")
        if (f.exists() && f.canRead()) {
            f.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
        } else emptySet()
    } catch (_: Throwable) {
        emptySet()
    }

    /** Hook 侧零 Binder 检查；与 UI 写入的三个文件保持同一语义。 */
    fun recordingAllowed(pkg: String): Boolean {
        if (!directFlag(ENABLED)) return false
        return directFlag(ALL_PKGS) || directPkgs().contains(pkg)
    }

    fun isEnabled(): Boolean = XposedFiles.read(ENABLED).trim() == "1"

    fun setEnabled(enabled: Boolean) {
        if (enabled) XposedFiles.writeLines(ENABLED, listOf("1")) else XposedFiles.delete(ENABLED)
    }

    fun isAllPkgsEnabled(): Boolean = XposedFiles.read(ALL_PKGS).trim() == "1"

    fun setAllPkgsEnabled(enabled: Boolean) {
        if (enabled) XposedFiles.writeLines(ALL_PKGS, listOf("1")) else XposedFiles.delete(ALL_PKGS)
    }

    fun selectedPkgs(): Set<String> = XposedFiles.lines(PKGS)

    fun setPkgEnabled(pkg: String, enabled: Boolean) {
        if (pkg.isBlank()) return
        XposedFiles.setMembership(PKGS, pkg, enabled)
    }

    fun clear() {
        XposedFiles.delete(LOG)
    }

    fun entries(
        start: Int,
        limit: Int,
        keyword: String = "",
        startTimeMills: Long = Long.MIN_VALUE,
        endTimeMills: Long = Long.MAX_VALUE,
        pkgName: String? = null,
    ): MutableList<LogEntry> {
        if (limit <= 0 || start < 0) return ArrayList()
        val query = keyword.trim()
        val items = XposedFiles.read(LOG)
            .lineSequence()
            .mapNotNull { parse(it) }
            .filter {
                it.whenMills in startTimeMills..endTimeMills &&
                    (pkgName == null || it.pkgName == pkgName)
            }
            .filter {
                query.isEmpty() || listOf(
                    it.pkgName,
                    it.title,
                    it.content,
                    it.tickerText,
                    it.channelId,
                    it.notificationIdText,
                ).any { text -> text?.contains(query, ignoreCase = true) == true }
            }
            .sortedByDescending { it.whenMills }
            .toList()
        if (start >= items.size) return ArrayList()
        return items.subList(start, minOf(items.size, start + limit)).toMutableList()
    }

    /** Hook 侧直接落盘；不从 system_server 回调 XposedClient，避免递归请求。 */
    fun record(
        pkg: String,
        whenMills: Long,
        userId: Int,
        notificationId: Int,
        title: String,
        content: String,
        ticker: String,
        channel: String,
        visibility: Int,
        foreground: Boolean,
        autoCancel: Boolean,
    ) {
        if (pkg.isBlank()) return
        val line = listOf(
            System.currentTimeMillis().toString(),
            whenMills.toString(),
            "0",
            pkg,
            userId.toString(),
            notificationId.toString(),
            encode(notificationId.toString()),
            encode(channel),
            encode(title),
            encode(content),
            encode(ticker),
            visibility.toString(),
            if (foreground) "1" else "0",
            if (autoCancel) "1" else "0",
        ).joinToString("|")
        append(line)
    }

    private fun encode(value: String): String =
        java.util.Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decode(value: String): String = runCatching {
        String(java.util.Base64.getDecoder().decode(value), Charsets.UTF_8)
    }.getOrDefault("")

    private fun append(line: String) {
        synchronized(rotateLock) {
            try {
                val file = java.io.File("/data/system/thanox_x/$LOG")
                if (file.length() > MAX_LOG_BYTES) {
                    val kept = file.readLines().takeLast(ROTATE_KEEP_LINES)
                    file.writeText((kept + line).joinToString("\n") + "\n")
                } else {
                    val separator = if (file.exists() && file.length() > 0L && !file.readText().endsWith("\n")) "\n" else ""
                    file.appendText(separator + line + "\n")
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun parse(raw: String): LogEntry? {
        val p = raw.split('|')
        if (p.size < 14) return null
        val creationTime = p[0].toLongOrNull() ?: return null
        val whenMills = p[1].toLongOrNull() ?: return null
        val type = p[2].toIntOrNull() ?: return null
        if (type != 0) return null
        val notificationId = p[5].toIntOrNull() ?: return null
        val visibility = p[11].toIntOrNull() ?: return null
        val foreground = p[12] == "1"
        val autoCancel = p[13] == "1"
        return LogEntry(
            creationTime = creationTime,
            whenMills = whenMills,
            pkgName = p[3],
            userId = p[4].toIntOrNull() ?: 0,
            notificationId = notificationId,
            notificationIdText = decode(p[6]),
            channelId = decode(p[7]),
            title = decode(p[8]),
            content = decode(p[9]),
            tickerText = decode(p[10]),
            visibility = visibility,
            foreground = foreground,
            autoCancel = autoCancel,
        )
    }
}
