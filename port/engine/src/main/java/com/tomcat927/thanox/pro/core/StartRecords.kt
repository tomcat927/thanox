package com.tomcat927.thanox.pro.core

/**
 * 后台启动记录（对齐官方 DetailedStartRecordsActivity / StartRecord）：
 *  - 记录来源：Xposed `ProcStartObserver` 在 `ProcessList.startProcessLocked` 处写入 `/data/system/thanox_x/start_log`
 *  - 行格式：`MM-dd HH:mm:ss|allow|pkg|method|starter`（method = broadcast/service/content provider/activity…）
 *  - allow = 名单内应用被豁免放行（前台/全局白名单）；block = 被自启拦截、后台限制或应用锁拦下
 *  - 「尽力省电」开启时写 `/data/system/thanox_x/start_log_off`，hook 侧据此停止记录
 */
object StartRecords {

    private const val FILE_LOG = "/data/system/thanox_x/start_log"
    private const val FILE_OFF = "/data/system/thanox_x/start_log_off"

    /** 一条记录；result = "allow" / "block"。 */
    data class Rec(
        val time: String,
        val result: String,
        val pkg: String,
        val method: String,
        val starter: String,
    ) {
        val allowed: Boolean get() = result == "allow"
    }

    /** 尽力省电：暂停/恢复后台启动记录（对齐官方「尽力省电」摘要里的「暂停后台启动记录」）。 */
    fun setRecording(enabled: Boolean) {
        if (enabled) {
            Xposed.request(Prefs.appCtx, "filedel", FILE_OFF)
        } else {
            Xposed.request(Prefs.appCtx, "filewrite", "$FILE_OFF|1")
        }
    }

    fun isRecording(): Boolean = try {
        val out = Xposed.request(Prefs.appCtx, "fileread", FILE_OFF) ?: ""
        out.trim().isEmpty()
    } catch (_: Throwable) { true }

    /** 读取全部记录（新→旧）；pkg 非空时只看该应用。 */
    fun all(pkg: String? = null, limit: Int = 1000): List<Rec> {
        val out = try { Xposed.request(Prefs.appCtx, "fileread", FILE_LOG) ?: "" } catch (_: Throwable) { "" }
        if (out.isBlank()) return emptyList()
        return out.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.contains("|") }
            .mapNotNull { line ->
                val p = line.split("|")
                if (p.size < 5) return@mapNotNull null
                Rec(p[0], p[1], p[2], p[3], p[4])
            }
            .filter { pkg == null || it.pkg == pkg }
            .toList()
            .asReversed()
            .take(limit)
    }

    /** 统计：各应用被拦截次数（用于列表徽标）。 */
    fun blockedCount(pkgs: Collection<String>): Map<String, Int> {
        val set = pkgs.toHashSet()
        return all(limit = 2000).filter { !it.allowed && set.contains(it.pkg) }
            .groupingBy { it.pkg }.eachCount()
    }

    fun clear() {
        Xposed.request(Prefs.appCtx, "filewrite", "$FILE_LOG|")
    }

    /** 按分类统计各应用启动次数（对齐官方 StartChartViewModel：允许/阻止/合并，排除 android 与 systemui）。 */
    fun counts(allow: Boolean, blocked: Boolean): List<Pair<String, Int>> {
        if (!allow && !blocked) return emptyList()
        val map = HashMap<String, Int>()
        for (r in all(limit = 5000)) {
            if (r.pkg == "android" || r.pkg == "com.android.systemui") continue
            if (r.allowed && !allow) continue
            if (!r.allowed && !blocked) continue
            map[r.pkg] = (map[r.pkg] ?: 0) + 1
        }
        return map.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }

    /**
     * 只清空某一分类（对齐官方 resetStartRecordsAllowed/Blocked）：
     * keepResults 为要保留的 result 集合（"allow"/"block"），其余行删除。
     */
    fun clearOf(keepResults: Set<String>) {
        if (keepResults.isEmpty()) { clear(); return }
        val out = try { Xposed.request(Prefs.appCtx, "fileread", FILE_LOG) ?: "" } catch (_: Throwable) { "" }
        val kept = out.lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() && it.count { c -> c == '|' } >= 4 }
            .filter { it.split("|")[1] in keepResults }
            .toList()
        if (kept.isEmpty()) { clear(); return }
        val text = kept.joinToString("\n") + "\n"
        val b64 = android.util.Base64.encodeToString(
            text.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP
        )
        val txt = try { String(android.util.Base64.decode(b64, android.util.Base64.NO_WRAP)) } catch (_: Throwable) { text }
        Xposed.request(Prefs.appCtx, "filewrite", "$FILE_LOG|$txt")
    }
}
