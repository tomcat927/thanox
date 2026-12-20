package com.tomcat927.thanox.pro.core

/**
 * 唤醒锁（WakeLock）数据源与拦截名单，对齐官方 WakeLockBlockerScreen：
 *  - 总开关：/data/system/thanox_x/wakelock_enabled（1/0；文件缺失视为开启，保持旧名单继续生效）
 *  - 名单：/data/system/thanox_x/wakelock_block，每行 `pkg#tag` 精确拦截某个 tag；
 *    仅写 `pkg` 表示拦截该应用全部唤醒锁（兼容旧版包级名单与官方导入的 `pkg-tag` 形式）。
 *  - 数据来源：`dumpsys power` 当前持有 + `dumpsys batterystats` 历史累计，uid 用 `pm list packages -U` 映射到包名。
 */
object WakeLocks {

    private const val FILE_BLOCK = "/data/system/thanox_x/wakelock_block"
    private const val FILE_ENABLED = "/data/system/thanox_x/wakelock_enabled"
    private val pkgRe = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

    data class Item(val pkg: String, val tag: String, val held: Boolean)

    data class Group(val pkg: String, val label: String, val items: List<Item>) {
        val hasHeld: Boolean get() = items.any { it.held }
    }

    // ---- 总开关 ----

    fun isEnabled(): Boolean = try {
        val out = (try { Xposed.request(Prefs.appCtx, "fileread", FILE_ENABLED) } catch (_: Throwable) { null })
            ?: Shell.exec("cat $FILE_ENABLED 2>/dev/null").trim()
        // 文件存在以文件为准；文件缺失时回落到功能开关（首页磁贴/设置页共用同一状态）
        if (out.isNotEmpty()) out != "0" else Features.isEnabled("唤醒锁拦截")
    } catch (_: Throwable) { true }

    fun setEnabled(enabled: Boolean) {
        val r = try { Xposed.request(Prefs.appCtx, "filewrite", "$FILE_ENABLED|${if (enabled) "1" else "0"}") } catch (_: Throwable) { null }
        if (r != "ok") Shell.exec("mkdir -p /data/system/thanox_x; echo ${if (enabled) "1" else "0"} > $FILE_ENABLED; chmod 644 $FILE_ENABLED")
        Features.setEnabled("唤醒锁拦截", enabled)
        Stats.log("唤醒锁拦截 总开关 -> $enabled")
    }

    // ---- 名单读写 ----

    /** 名单原始行（`pkg` 或 `pkg#tag`）。 */
    fun blockLines(): List<String> = try {
        val raw = (try { Xposed.request(Prefs.appCtx, "fileread", FILE_BLOCK) } catch (_: Throwable) { null })
            ?: Shell.exec("cat $FILE_BLOCK 2>/dev/null")
        raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("(") }.toList()
    } catch (_: Throwable) { emptyList() }

    private fun pkgOf(line: String): String =
        if (line.contains("#")) line.substringBefore("#") else line.substringBefore("-")

    private fun writeLines(lines: Collection<String>) {
        val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val cmd = buildString {
            append("mkdir -p /data/system/thanox_x; : > $FILE_BLOCK; ")
            for (l in clean) append("printf '%s\\n' '").append(l.replace("'", "")).append("' >> $FILE_BLOCK; ")
            append("chmod 644 $FILE_BLOCK")
        }
        val r = try { Xposed.request(Prefs.appCtx, "filewrite", "$FILE_BLOCK|" + clean.joinToString("\n")) } catch (_: Throwable) { null }
        if (r != "ok") Shell.exec(cmd)
    }

    /** 拦截/放行一条 (pkg, tag)；tag 为空表示整包。 */
    fun setBlock(pkg: String, tag: String, block: Boolean) {
        val lines = blockLines().toMutableList()
        if (tag.isBlank()) {
            lines.removeAll { pkgOf(it) == pkg }
            if (block) lines.add(pkg)
        } else {
            val key = "$pkg#$tag"
            lines.removeAll { it == key }
            if (block && !lines.contains(pkg)) lines.add(key)
        }
        writeLines(lines)
        Stats.log("唤醒锁拦截 ${if (block) "拦截" else "放行"} $pkg${if (tag.isBlank()) "" else " / $tag"}")
    }

    /** 批量：某应用全部 tag 一起拦截/放行（官方 batchSelect）。 */
    fun setBlockAll(pkg: String, block: Boolean) {
        val lines = blockLines().toMutableList()
        lines.removeAll { pkgOf(it) == pkg }
        if (block) lines.add(pkg)
        writeLines(lines)
        val n = blockLines().size
        Stats.log("唤醒锁拦截 批量 ${if (block) "全部拦截" else "全部放行"} $pkg（名单共 $n 行）")
    }

    // ---- 数据读取 ----

    /** uid → 包名（`pm list packages -U`，支持一行多 uid）。 */
    fun uidMap(): Map<Int, String> {
        val out = Shell.exec("pm list packages -U")
        val map = HashMap<Int, String>()
        val re = Regex("package:(\\S+)\\s+uid:([0-9,]+)")
        for (m in re.findAll(out)) {
            val pkg = m.groupValues[1]
            for (u in m.groupValues[2].split(",")) {
                u.trim().toIntOrNull()?.let { map.putIfAbsent(it, pkg) }
            }
        }
        return map
    }

    /** 当前持有中的唤醒锁（`dumpsys power` 的 Wake Locks 段）。 */
    fun held(): List<Item> {
        val out = try { (Xposed.dumpsys("power") ?: Shell.exec("dumpsys power")) } catch (_: Throwable) { "" }
        val items = ArrayList<Item>()
        val start = out.indexOf("Wake Locks:")
        if (start < 0) return items
        var uids: Map<Int, String>? = null
        val tagRe = Regex("'([^']*)'")
        val uidRe = Regex("uid=(\\d+)")
        for (line in out.substring(start).lineSequence().drop(1)) {
            val t = line.trim()
            if (t.isEmpty()) break
            if (!t.contains("WAKE_LOCK")) continue
            val tag = tagRe.find(t)?.groupValues?.get(1) ?: continue
            val uid = uidRe.find(t)?.groupValues?.get(1)?.toIntOrNull() ?: continue
            val map = uids ?: uidMap().also { uids = it }
            val pkg = map[uid] ?: continue
            if (!pkgRe.matches(pkg)) continue
            items.add(Item(pkg, tag, true))
        }
        return items
    }

    /**
     * 历史出现过的唤醒锁（`dumpsys batterystats` 的「All partial wake locks」段）。
     * 行形如 `Wake lock u0a260 AudioMix: 16h 37m ...` / `Wake lock 1041 AudioMix: ...`。
     */
    fun history(limitPerApp: Int = 12): List<Item> {
        val out = try { (Xposed.dumpsys("batterystats") ?: Shell.exec("dumpsys batterystats")) } catch (_: Throwable) { "" }
        if (out.isBlank()) return emptyList()
        val items = ArrayList<Item>()
        var inSection = false
        var uids: Map<Int, String>? = null
        val re = Regex("^\\s*Wake lock (?:u(\\d+)a(\\d+)|(\\d+)) (.+?): \\d")
        for (line in out.lineSequence()) {
            val lt = line.trim()
            if (lt.startsWith("All partial wake locks")) { inSection = true; continue }
            if (!inSection) continue
            if (lt.isNotEmpty() && lt.startsWith("All ") && !lt.startsWith("All partial")) break
            val m = re.find(line) ?: continue
            val uid = if (m.groupValues[3].isNotEmpty()) m.groupValues[3].toIntOrNull()
            else {
                val user = m.groupValues[1].toIntOrNull() ?: 0
                val app = m.groupValues[2].toIntOrNull() ?: -1
                if (app < 0) null else user * 100000 + 10000 + app
            } ?: continue
            val tag = m.groupValues[4].trim()
            if (tag.isBlank()) continue
            if (uids == null) uids = uidMap()
            val pkg = uids[uid] ?: continue
            if (!pkgRe.matches(pkg)) continue
            items.add(Item(pkg, tag, false))
        }
        return items.groupBy { it.pkg }.flatMap { (_, list) -> list.take(limitPerApp) }
    }

    /** 汇总按应用分组：持有中的应用/条目排前；type = "三方"/"系统"/"全部"（官方默认按三方应用集过滤）。 */
    fun groups(ctx: android.content.Context, heldOnly: Boolean, query: String = "", type: String = "三方"): List<Group> {
        val heldList = held()
        val hist = if (heldOnly) emptyList() else history()
        val pm = ctx.packageManager
        fun isSystem(pkg: String): Boolean = try {
            (pm.getApplicationInfo(pkg, 0).flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
        } catch (_: Throwable) { false }
        val all = (heldList + hist)
            .distinctBy { it.pkg + "\u0000" + it.tag }
            .filter { it.pkg != ctx.packageName }
            .filter {
                when (type) {
                    "三方" -> !isSystem(it.pkg)
                    "系统" -> isSystem(it.pkg)
                    else -> true
                }
            }
            .filter { query.isBlank() || it.pkg.contains(query, true) || it.tag.contains(query, true) }
        return all.groupBy { it.pkg }.map { (pkg, list) ->
            val label = try {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Throwable) { pkg }
            Group(pkg, label, list.sortedWith(compareByDescending<Item> { it.held }.thenBy { it.tag.lowercase() }))
        }.sortedWith(compareByDescending<Group> { it.hasHeld }.thenBy { it.label.lowercase() })
    }
}
