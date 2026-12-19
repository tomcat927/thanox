package com.tomcat927.thanox.pro.core

/**
 * 打开其他应用的规则（对齐官方 LaunchOtherAppRuleActivity / ActivityStackSupervisor 的
 * `addLaunchOtherAppRule` / `isLaunchOtherAppRuleCascadeEnabled`）：
 *
 *  - 规则语法：`MODE 启动者 目标`，MODE ∈ {ALLOW, DENY, ASK}，两段包名可用 `*` 通配。
 *    （官方文档：`ALLOW com.tencent.mm com.tencent.qq`、`DENY * com.tencent.mm`）
 *  - 优先级：DENY > ASK > ALLOW；同优先级里更具体的规则优先（非 `*` 段更多者）。
 *  - 级联查询模式（cascade）：开启后 ALLOW 规则还会再查单应用设置（本版=每应用「询问」名单），
 *    只有明确配置过的单应用设置能覆盖 ALLOW；DENY 始终优先。
 *  - 规则落盘到 `/data/system/thanox/openapp_rules`（hook 位于 system_server，只能读 644 的 root 文件），
 *    级联开关落盘为 `/data/system/thanox/openapp_rules_cascade`（存在=开启）。
 *  - 本版无系统级悬浮「询问」窗，因此 ASK 按「阻止并记录」呈现（README 已声明该降级）。
 */
object LaunchRules {

    const val KEY_CASCADE = "openapp_rule_cascade"
    private const val FILE_RULES = "/data/system/thanox/openapp_rules"
    private const val FILE_CASCADE = "/data/system/thanox/openapp_rules_cascade"

    enum class Mode { ALLOW, DENY, ASK }

    /** 一条已解析规则；[caller]/[target] 为 `*` 或包名。 */
    data class Rule(val mode: Mode, val caller: String, val target: String) {
        val text: String get() = "${mode.name} $caller $target"
        /** 精确度：非通配段数量（用于同优先级取舍）。 */
        val specificity: Int
            get() = (if (caller == "*") 0 else 1) + (if (target == "*") 0 else 1)
    }

    /** 解析一行文本，语法不对返回 null。 */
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

    fun all(): List<Rule> = try {
        val out = Shell.exec("cat $FILE_RULES 2>/dev/null")
        out.lineSequence().mapNotNull { parse(it) }.toList()
    } catch (_: Throwable) { emptyList() }

    /** 写回规则文件（root 644，system_server 可读）。 */
    fun save(rules: List<Rule>) {
        val body = rules.joinToString("\n") { it.text }
        Shell.exec(
            "mkdir -p /data/system/thanox; : > $FILE_RULES; " +
                (if (body.isBlank()) "" else "printf '%s\\n' " +
                    rules.joinToString(" ") { "'${it.text}'" } + " > $FILE_RULES; ") +
                "chmod 644 $FILE_RULES"
        )
    }

    fun add(rule: Rule): Boolean {
        val cur = all().toMutableList()
        if (cur.any { it.sameAs(rule) }) return false
        cur.add(rule)
        save(cur)
        return true
    }

    fun remove(rule: Rule) {
        save(all().filterNot { it.sameAs(rule) })
    }

    private fun Rule.sameAs(o: Rule) =
        mode == o.mode && caller == o.caller && target == o.target

    /** 级联查询模式（cascade）。 */
    fun cascade(): Boolean = Prefs.getBool(KEY_CASCADE, false)

    fun setCascade(enabled: Boolean) {
        Prefs.putBool(KEY_CASCADE, enabled)
        if (enabled) {
            Shell.exec("mkdir -p /data/system/thanox; echo 1 > $FILE_CASCADE; chmod 644 $FILE_CASCADE")
        } else {
            Shell.exec("rm -f $FILE_CASCADE")
        }
    }

    /**
     * 本地判定一次跨应用启动：返回命中的规则（无命中返回 null）。
     * 用于页面展示「当前会怎样」，与 hook 侧 [OpenAppAskHook] 的判定保持一致。
     */
    fun decide(caller: String, target: String, perAppAsk: Set<String> = Prefs.ask()): Mode? {
        val hits = all().filter { matches(it, caller, target) }
        val deny = hits.filter { it.mode == Mode.DENY }.maxByOrNull { it.specificity }
        if (deny != null) return Mode.DENY
        val ask = hits.filter { it.mode == Mode.ASK }.maxByOrNull { it.specificity }
        val allow = hits.filter { it.mode == Mode.ALLOW }.maxByOrNull { it.specificity }
        val perApp = perAppAsk.contains(caller)
        if (allow != null) {
            // 级联查询模式：ALLOW 规则还要再查单应用设置，明确配置的单应用 ASK 覆盖 ALLOW。
            // 非级联：ALLOW 规则直接生效，仅被更具体的 ASK 规则压过。
            if (cascade() && perApp) return Mode.ASK
            if (ask != null && ask.specificity >= allow.specificity) return Mode.ASK
            return Mode.ALLOW
        }
        if (ask != null) return Mode.ASK
        // 无规则命中：每应用「询问」名单生效；否则默认允许（返回 null）
        return if (perApp) Mode.ASK else null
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
