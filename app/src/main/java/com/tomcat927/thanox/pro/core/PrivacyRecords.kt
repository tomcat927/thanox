package com.tomcat927.thanox.pro.core

/**
 * 隐私伪装记录（对齐官方 CheatRecordViewerActivity / PrivacyCheatRecord）：
 *  - 伪装 hook 命中时由 system_server / com.android.phone 进程写 `/data/system/thanox_x/cheat_log`
 *  - 行格式：`<epochMillis>|<pkg>|<op>|<fakeValue>`（op 用官方 PrivacyOp 文案：Android ID / IMEI / MEID / Device Id / Sim serial …）
 *  - 该文件必须由 App 先创建为 666（hook 进程是 system/phone，无权在 755 的 root 目录里建文件）：
 *    页面打开、开启伪装开关、设置里开关切换时都会调用 [ensure]
 *  - 「尽力省电」开启时写 `/data/system/thanox_x/cheat_log_off`，hook 侧据此暂停记录（对齐官方摘要）
 */
object PrivacyRecords {

    private const val FILE_LOG = "/data/system/thanox_x/cheat_log"
    private const val FILE_OFF = "/data/system/thanox_x/cheat_log_off"

    data class Rec(
        val millis: Long,
        val pkg: String,
        val op: String,
        val value: String,
    )

    /** 创建/放权记录文件，让 system_server 等进程可追加（幂等）。 */
    fun ensure() {
        val cur = try { Xposed.request(Prefs.appCtx, "fileread", FILE_LOG) } catch (_: Throwable) { null }\r\n        if (cur != null) {
            try { Xposed.request(Prefs.appCtx, "filewrite", "$FILE_LOG|$cur") } catch (_: Throwable) { }
        }
    }

    /** 尽力省电：暂停/恢复隐私伪装记录。 */
    fun setRecording(enabled: Boolean) {
        if (enabled) {
            val r = try { Xposed.request(Prefs.appCtx, "filedel", FILE_OFF) } catch (_: Throwable) { null }
        } else {
            val r = try { Xposed.request(Prefs.appCtx, "filewrite", "$FILE_OFF|1") } catch (_: Throwable) { null }
        }
    }

    fun isRecording(): Boolean = try {
        val s = Xposed.request(Prefs.appCtx, "fileread", FILE_OFF)
        if (s != null) s.trim().isEmpty()
        else true
    } catch (_: Throwable) { true }

    /** 读取全部记录（新→旧）。 */
    fun all(limit: Int = 500): List<Rec> {
        val out = try {
            Xposed.request(Prefs.appCtx, "fileread", FILE_LOG)
                ?: ""
        } catch (_: Throwable) { "" }
        if (out.isBlank()) return emptyList()
        return out.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.count { c -> c == '|' } >= 3 }
            .mapNotNull { line ->
                val p = line.split("|")
                if (p.size < 4) return@mapNotNull null
                val ms = p[0].toLongOrNull()
                    ?: runCatching {
                        java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.getDefault())
                            .parse(p[0])?.time
                    }.getOrNull()
                    ?: return@mapNotNull null
                Rec(ms, p[1], p[2], p[3])
            }
            .toList()
            .asReversed()
            .take(limit)
    }

    fun clear() {
        val r = try { Xposed.request(Prefs.appCtx, "filewrite", "$FILE_LOG|") } catch (_: Throwable) { null }
    }
}
