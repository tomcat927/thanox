package com.tomcat927.thanox.pro.core

/**
 * 打开其他应用的规则与单应用设置（对齐官方 LaunchOtherAppRuleActivity / AllowListActivity /
 * ActivityStackSupervisor 的 addLaunchOtherAppRule、isLaunchOtherAppRuleCascadeEnabled、
 * getLaunchOtherAppSetting、setLaunchOtherAppSetting、getLaunchOtherAppAllowListOrNull）。
 *
 * 一、规则（`openapp_rules`，每行 `MODE 启动者 目标`，`*` 通配）：
 *   - MODE ∈ {ALLOW, DENY, ASK}；优先级 DENY > ASK > ALLOW，同优先级越具体越优先。
 *   - 级联查询模式（`openapp_rules_cascade` 存在=开）：ALLOW 命中后还要再查单应用设置，
 *     只有明确配置过的单应用设置能覆盖 ALLOW；DENY 始终优先。
 *
 * 二、单应用设置（`openapp_modes`，每行 `caller|int`，对齐 LaunchOtherAppPkgSetting）：
 *   - ALLOW=0（允许，默认，不落盘）、ASK=1（询问）、ALLOW_LISTED=2（部分允许）、IGNORE=-1（拒绝=阻止）
 *
 * 三、单应用允许列表（`openapp_allowlist`，每行 `caller|target`）：
 *   - ALLOW_LISTED 模式下只放行白名单目标，其余目标按 ASK 处理。
 *
 * 四、本版无系统级悬浮「询问」窗：ASK 与 DENY 在 hook 侧都按「阻止并记录」呈现（README 已声明降级）。
 *   hook 位于 system_server，以上文件均落盘为 root:root 644，App 侧写入后 hook 轮询可读。
 */
object LaunchRules {

    const val KEY_CASCADE = "openapp_rule_cascade"
    private const val FILE_RULES = "/data/system/thanox_x/openapp_rules"
    private const val FILE_CASCADE = "/data/system/thanox_x/openapp_rules_cascade"
    private const val FILE_ALLOWLIST = "/data/system/thanox_x/openapp_allowlist"
    private const val FILE_MODES = "/data/system/thanox_x/openapp_modes"
    private const val FILE_ASK_LEGACY = "/data/system/thanox_x/openapp_ask"

    /** 单应用设置（对齐官方 ActivityStackSupervisor.LaunchOtherAppPkgSetting）。 */
    const val SETTING_ALLOW = 0
    const val SETTING_ASK = 1
    const val SETTING_ALLOW_LISTED = 2
    const val SETTING_IGNORE = -1

    private val MODE_TO_INT = mapOf(
        "ALLOW" to SETTING_ALLOW, "ASK" to SETTING_ASK,
        "ALLOW_LISTED" to SETTING_ALLOW_LISTED, "IGNORE" to SETTING_IGNORE
    )

    enum class Mode { ALLOW, DENY, ASK }

    /** 一条已解析规则；[caller]/[target] 为 `*` 或包名。 */
    data class Rule(val mode: Mode, val caller: String, val target: String) {
        val text: String get() = "${mode.name} $caller $target"
        /** 精确度：非通配段数量（用于同优先级取舍）。 */
        val specificity: Int
            get() = (if (caller == "*") 0 else 1) + (if (target == "*") 0 else 1)
    }

    private fun readFile(path: String): String = try {
        Xposed.request(Prefs.appCtx, "fileread", path) ?: Shell.exec("cat $path 2>/dev/null")
    } catch (_: Throwable) { "" }

    /** 覆盖写一个 root 644 文本文件（每行一条，避免 shell 注入用单引号包裹）。 */
    private fun writeLines(path: String, lines: List<String>) {
        val body = lines.joinToString("\n")
        val r = try { Xposed.request(Prefs.appCtx, "filewrite", "$path|$body") } catch (_: Throwable) { null }
        if (r == "ok") return
        Shell.exec(
            "mkdir -p /data/system/thanox_x; : > $path; " +
                (if (body.isBlank()) "" else "printf '%s\n' " +
                    lines.joinToString(" ") { "'${it.replace("'", "")}'" } + " > $path; ") +
                "chmod 644 $path"
        )
    }

    // ---------------- 规则 ----------------

    fun parse(line: String): Rule? {
        val t = line.trim()
        if (t.isEmpty() || t.startsWith("#")) return null
        val p = t.split(Regex("\\s+"))
        if (p.size < 3) return null
        val mode = when (p[0].uppercase()) {
            "ALLOW" -> Mode.ALLOW
            "DENY" -> Mode.DENY
            "ASK" -> Mode.ASK
            else -> return null
        }
        val caller = p[1].trim()
        val target = p[2].trim()
        if (caller.isEmpty() || target.isEmpty()) return null
        return Rule(mode, caller, target)
    }

    fun all(): List<Rule> =
        readFile(FILE_RULES).lineSequence().mapNotNull { parse(it) }.toList()

    fun save(rules: List<Rule>) = writeLines(FILE_RULES, rules.map { it.text })

    fun add(rule: Rule): Boolean {
        val cur = all()
        if (cur.any { it.sameAs(rule) }) return false
        save(cur + rule)
        return true
    }

    fun remove(rule: Rule) = save(all().filterNot { it.sameAs(rule) })

    private fun Rule.sameAs(o: Rule) =
        mode == o.mode && caller == o.caller && target == o.target

    fun cascade(): Boolean = try {
        java.io.File(FILE_CASCADE).exists()
    } catch (_: Throwable) { Prefs.getBool(KEY_CASCADE, false) }

    fun setCascade(enabled: Boolean) {
        Prefs.putBool(KEY_CASCADE, enabled)
        if (enabled) {
            val r = try { Xposed.request(Prefs.appCtx, "filewrite", "$FILE_CASCADE|1") } catch (_: Throwable) { null }
            if (r != "ok") Shell.exec("mkdir -p /data/system/thanox_x; echo 1 > $FILE_CASCADE; chmod 644 $FILE_CASCADE")
        } else {
            val r = try { Xposed.request(Prefs.appCtx, "filedel", FILE_CASCADE) } catch (_: Throwable) { null }
            if (r != "ok") Shell.exec("rm -f $FILE_CASCADE")
        }
    }

    // ---------------- 单应用设置 ----------------

    fun modes(): Map<String, Int> =
        readFile(FILE_MODES).lineSequence().mapNotNull { line ->
            val p = line.trim().split("|")
            if (p.size < 2 || p[0].isBlank()) return@mapNotNull null
            val v = p[1].toIntOrNull() ?: MODE_TO_INT[p[1].uppercase()] ?: return@mapNotNull null
            p[0] to v
        }.toMap()

    fun settingOf(caller: String): Int = modes()[caller] ?: SETTING_ALLOW

    /**
     * 迁移旧数据：早期版本只把「询问」名单存在 SharedPreferences（`Prefs.ask()`），
     * 现在统一以 `openapp_modes` 文件为准（hook 处于 system_server，读不到 App 的 prefs）。
     * 仅在文件里没有该包时补写 ASK，幂等。
     */
    fun migrateLegacy() {
        val legacy = Prefs.ask()
        if (legacy.isEmpty()) return
        val m = modes().toMutableMap()
        var changed = false
        for (p in legacy) {
            if (!m.containsKey(p)) { m[p] = SETTING_ASK; changed = true }
        }
        if (changed) writeLines(FILE_MODES, m.map { (c, v) -> "$c|$v" })
        syncAskFile()
    }

    fun setSetting(caller: String, setting: Int) {
        val m = modes().toMutableMap()
        if (setting == SETTING_ALLOW) m.remove(caller) else m[caller] = setting
        writeLines(FILE_MODES, m.map { (c, v) -> "$c|$v" })
        if (setting != SETTING_ALLOW_LISTED) allowListClear(caller)
    }

    /** 批量设置（对齐官方「全部 始终允许/全部 询问/全部 拒绝」批量操作）。 */
    fun setSettingBatch(callers: Collection<String>, setting: Int) {
        if (callers.isEmpty()) return
        val m = modes().toMutableMap()
        for (c in callers) {
            if (setting == SETTING_ALLOW) m.remove(c) else m[c] = setting
        }
        writeLines(FILE_MODES, m.map { (c, v) -> "$c|$v" })
        if (setting != SETTING_ALLOW_LISTED) {
            val all = allowLists().toMutableMap()
            var changed = false
            for (c in callers) if (all.remove(c) != null) changed = true
            if (changed) saveAllowLists(all)
        }
    }

    fun settingLabel(setting: Int): String = when (setting) {
        SETTING_IGNORE -> "拒绝（阻止）"
        SETTING_ASK -> "询问（阻止并记录）"
        SETTING_ALLOW_LISTED -> "部分允许"
        else -> "允许"
    }

    /** 列表里显示的短标签（对齐官方 launch_other_app_options_*：允许/询问/拒绝/部分允许）。 */
    fun shortLabel(setting: Int): String = when (setting) {
        SETTING_IGNORE -> "拒绝"
        SETTING_ASK -> "询问"
        SETTING_ALLOW_LISTED -> "部分允许"
        else -> "允许"
    }

    // ---------------- 总开关（对齐官方 isLaunchOtherAppBlockerEnabled） ----------------

    private const val FILE_ENABLED = "/data/system/thanox_x/openapp_enabled"

    /** 总开关：关闭时 hook 完全不介入（官方 switchBarConfig.isChecked）。 */
    fun enabled(): Boolean = try {
        java.io.File(FILE_ENABLED).exists()
    } catch (_: Throwable) { Prefs.getBool(KEY_ENABLED, false) }

    fun setEnabled(on: Boolean) {
        Prefs.putBool(KEY_ENABLED, on)
        if (on) {
            val r = try { Xposed.request(Prefs.appCtx, "filewrite", "$FILE_ENABLED|1") } catch (_: Throwable) { null }
            if (r != "ok") Shell.exec("mkdir -p /data/system/thanox_x; echo 1 > $FILE_ENABLED; chmod 644 $FILE_ENABLED")
        } else {
            val r = try { Xposed.request(Prefs.appCtx, "filedel", FILE_ENABLED) } catch (_: Throwable) { null }
            if (r != "ok") Shell.exec("rm -f $FILE_ENABLED")
        }
    }

    const val KEY_ENABLED = "openapp_blocker_enabled"

    /** 兼容旧数据：早期只存 `openapp_ask` 名单，读取时视为 ASK。 */
    fun legacyAskSet(): Set<String> = try {
        val f = (Xposed.request(Prefs.appCtx, "fileread", FILE_ASK_LEGACY) ?: Shell.exec("cat $FILE_ASK_LEGACY 2>/dev/null"))
        f.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
    } catch (_: Throwable) { emptySet() }

    /**
     * 把当前「询问」名单同步到 `/data/system/thanox_x/openapp_ask`。
     * 该文件是早期格式（每行一个包名），hook 侧仍作为兼容来源读取；
     * 权威数据是 [FILE_MODES]，此函数保证两处一致。
     */
    fun syncAskFile() {
        val asks = modes().filterValues { it == SETTING_ASK }.keys + Prefs.ask()
        writeLines(FILE_ASK_LEGACY, asks.toList())
    }

    // ---------------- 单应用允许列表 ----------------

    fun allowLists(): Map<String, Set<String>> =
        readFile(FILE_ALLOWLIST).lineSequence().mapNotNull { line ->
            val p = line.trim().split("|")
            if (p.size < 2 || p[0].isBlank() || p[1].isBlank()) null else p[0] to p[1]
        }.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }

    fun allowListOf(caller: String): Set<String> = allowLists()[caller] ?: emptySet()

    fun allowListAdd(caller: String, target: String) {
        val all = allowLists().toMutableMap()
        all[caller] = (all[caller] ?: emptySet()) + target
        saveAllowLists(all)
    }

    fun allowListRemove(caller: String, target: String) {
        val all = allowLists().toMutableMap()
        val s = (all[caller] ?: emptySet()) - target
        if (s.isEmpty()) all.remove(caller) else all[caller] = s
        saveAllowLists(all)
    }

    fun allowListClear(caller: String) {
        val all = allowLists().toMutableMap()
        all.remove(caller)
        saveAllowLists(all)
    }

    private fun saveAllowLists(map: Map<String, Set<String>>) =
        writeLines(FILE_ALLOWLIST, map.flatMap { (c, ts) -> ts.map { "$c|$it" } })

    /**
     * 本地判定一次跨应用启动（与 hook 侧 OpenAppAskHook 保持一致）。
     * 返回 null = 放行（默认）；DENY/ASK 在本版都表现为阻止。
     */
    fun decide(caller: String, target: String): Mode? {
        val hits = all().filter { matches(it, caller, target) }
        val deny = hits.filter { it.mode == Mode.DENY }.maxByOrNull { it.specificity }
        if (deny != null) return Mode.DENY
        val ask = hits.filter { it.mode == Mode.ASK }.maxByOrNull { it.specificity }
        val allow = hits.filter { it.mode == Mode.ALLOW }.maxByOrNull { it.specificity }

        val perApp = perAppDecision(caller, target)   // 单应用设置：null=未配置

        if (allow != null) {
            if (cascade() && perApp != null) return perApp
            if (ask != null && ask.specificity >= allow.specificity) return Mode.ASK
            return Mode.ALLOW
        }
        if (ask != null) return Mode.ASK
        return perApp
    }

    /** 单应用设置解析为规则结果；null 表示未配置（默认允许）。 */
    private fun perAppDecision(caller: String, target: String): Mode? {
        val m = modes()[caller]
        if (m != null) return when (m) {
            SETTING_IGNORE -> Mode.DENY
            SETTING_ASK -> Mode.ASK
            SETTING_ALLOW_LISTED -> if (allowListOf(caller).contains(target)) Mode.ALLOW else Mode.ASK
            else -> null
        }
        // 允许列表只有条目但未写 modes（手工/迁移数据）→ 视为 ALLOW_LISTED
        val list = allowLists()[caller]
        if (list != null) return if (list.contains(target)) Mode.ALLOW else Mode.ASK
        // 老版本只存 openapp_ask 名单 → 视为 ASK
        if (legacyAskSet().contains(caller)) return Mode.ASK
        return null
    }

    private fun matches(r: Rule, caller: String, target: String): Boolean =
        (r.caller == "*" || r.caller == caller) && (r.target == "*" || r.target == target)

    /** 语法提示（页面用）。 */
    const val SYNTAX_HINT =
        "语法：模式 启动者 目标\n" +
            "模式 = ALLOW（允许）/ DENY（拒绝）/ ASK（询问）\n" +
            "包名可用 * 通配，例：\n" +
            "ALLOW com.tencent.mm com.tencent.qq\n" +
            "DENY * com.tencent.mm\n" +
            "优先级：DENY > ASK > ALLOW；越具体的规则优先"
}
