package com.tomcat927.thanox.pro.core

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 官方 `RuleRecord` 的可执行子集。未支持方言在导入时跳过，不伪装成可运行规则。 */
data class ProfileRule(
    val id: Int,
    val name: String,
    val description: String,
    val ruleString: String,
    val author: String,
    val updateTimeMills: Long,
    val enabled: Boolean,
    val format: Int,
    val versionCode: Int,
    val priority: Int,
)

data class ProfileRuleVar(val name: String, val values: List<String> = emptyList())

object ProfileRules {
    enum class UpsertResult { ADDED, UPDATED, UNCHANGED }

    fun getRuleById(id: Int): ProfileRule? = load().firstOrNull { it.id == id }
    fun getRuleByName(name: String?): ProfileRule? = name?.let { value -> load().firstOrNull { it.name == value } }

    /** 编辑器/文件导入用的解析入口；官方 JSON 数组只取第一个规则对象（与样本库一致）。 */
    fun parseRuleOrNull(ruleJson: String?): ProfileRule? {
        if (ruleJson.isNullOrBlank()) return null
        val parsed = try { SceneJson.parse(ruleJson).firstOrNull() } catch (_: Throwable) { null } ?: return null
        return ProfileRule(
            id = 0,
            name = parsed.name,
            description = parsed.description,
            ruleString = ruleJson,
            author = "Thanox",
            updateTimeMills = System.currentTimeMillis(),
            enabled = false,
            format = 0,
            versionCode = 1,
            priority = parsed.priority,
        )
    }

    fun addRule(author: String, versionCode: Int, ruleJson: String?, parsed: ProfileRule): Boolean {
        if (ruleJson.isNullOrBlank()) return false
        val list = load().toMutableList()
        if (list.any { it.name == parsed.name }) return false
        val id = (list.maxOfOrNull { it.id } ?: 0) + 1
        list.add(parsed.copy(id = id, author = author, versionCode = versionCode, updateTimeMills = System.currentTimeMillis()))
        save(list)
        return true
    }

    fun updateRule(id: Int, ruleJson: String?, parsed: ProfileRule): Boolean {
        val list = load().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return false
        list[index] = parsed.copy(
            id = id,
            author = list[index].author,
            enabled = list[index].enabled,
            updateTimeMills = System.currentTimeMillis(),
        )
        save(list)
        return true
    }

    /** 供 addRule/checkRule 复用；传入已解析的规则避免重复解析失败时误报。 */
    fun unsupportedRuleReason(ruleJson: String?, parsed: ProfileRule): String? {
        if (ruleJson.isNullOrBlank()) return "rawJson 为空"
        return unsupportedReason(ruleJson, varNames())
    }

    fun load(): List<ProfileRule> {
        val arr = try { JSONArray(Prefs.getStr(Prefs.KEY_RULES, "[]")) } catch (_: Throwable) { JSONArray() }
        val out = ArrayList<ProfileRule>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                ProfileRule(
                    id = o.optInt("id"),
                    name = o.optString("name"),
                    description = o.optString("description"),
                    ruleString = o.optString("ruleString"),
                    author = o.optString("author", "Thanox"),
                    updateTimeMills = o.optLong("updateTimeMills"),
                    enabled = o.optBoolean("enabled", false),
                    format = o.optInt("format", 0),
                    versionCode = o.optInt("versionCode", 1),
                    priority = o.optInt("priority", 0),
                )
            )
        }
        return out
    }

    private fun save(list: List<ProfileRule>) {
        val arr = JSONArray()
        for (r in list) {
            val o = JSONObject()
                .put("id", r.id)
                .put("name", r.name)
                .put("description", r.description)
                .put("ruleString", r.ruleString)
                .put("author", r.author)
                .put("updateTimeMills", r.updateTimeMills)
                .put("enabled", r.enabled)
                .put("format", r.format)
                .put("versionCode", r.versionCode)
                .put("priority", r.priority)
            arr.put(o)
        }
        Prefs.putStr(Prefs.KEY_RULES, arr.toString())
    }

    fun upsert(rule: ProfileRule): UpsertResult {
        val list = load().toMutableList()
        val old = list.firstOrNull { it.id == rule.id || it.name == rule.name }
        if (old != null) {
            if (old == rule) return UpsertResult.UNCHANGED
            val index = list.indexOf(old)
            list[index] = rule.copy(id = old.id)
            save(list)
            return UpsertResult.UPDATED
        }
        val id = if (rule.id > 0 && list.none { it.id == rule.id }) rule.id else (list.maxOfOrNull { it.id } ?: 0) + 1
        list.add(rule.copy(id = id))
        save(list)
        return UpsertResult.ADDED
    }

    fun insert(rule: ProfileRule): UpsertResult {
        val list = load().toMutableList()
        if (list.any { it.name == rule.name }) return UpsertResult.UNCHANGED
        val id = (list.maxOfOrNull { it.id } ?: 0) + 1
        list.add(rule.copy(id = id))
        save(list)
        return UpsertResult.ADDED
    }

    fun setEnabled(id: Int, enabled: Boolean): Boolean {
        val list = load().toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index < 0) return false
        list[index] = list[index].copy(enabled = enabled)
        save(list)
        return true
    }

    fun remove(id: Int) = save(load().filterNot { it.id == id })

    fun vars(): List<ProfileRuleVar> {
        val arr = try { JSONArray(Prefs.getStr(Prefs.KEY_RULE_VARS, "[]")) } catch (_: Throwable) { JSONArray() }
        val out = ArrayList<ProfileRuleVar>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val values = ArrayList<String>()
            val a = o.optJSONArray("values") ?: JSONArray()
            for (j in 0 until a.length()) values.add(a.optString(j))
            out.add(ProfileRuleVar(o.optString("name"), values))
        }
        return out
    }

    private fun saveVars(list: List<ProfileRuleVar>) {
        val arr = JSONArray()
        for (v in list) {
            val o = JSONObject().put("name", v.name).put("values", JSONArray(v.values))
            arr.put(o)
        }
        Prefs.putStr(Prefs.KEY_RULE_VARS, arr.toString())
    }

    fun setVar(name: String, values: List<String>) {
        val list = vars().toMutableList()
        val index = list.indexOfFirst { it.name == name }
        if (index >= 0) list[index] = ProfileRuleVar(name, values) else list.add(ProfileRuleVar(name, values))
        saveVars(list)
    }

    fun appendVar(name: String, values: List<String>) {
        val list = vars().toMutableList()
        val old = list.firstOrNull { it.name == name } ?: ProfileRuleVar(name)
        setVar(name, (old.values + values).distinct())
    }

    fun removeVar(name: String) = saveVars(vars().filterNot { it.name == name })

    fun varNames(): Set<String> = vars().map { it.name }.toSet()

    /** 判断官方规则是否命中当前触发器；简单条件与 if 块中的首个事件都按事件名检查。 */
    fun triggerMatches(raw: String, trigger: String): Boolean {
        val condition = try { SceneJson.parse(raw).firstOrNull()?.condition ?: "" } catch (_: Throwable) { "" }
        val triggers = mapOf(
            "screen_off" to listOf("screenOff"),
            "screen_on" to listOf("screenOn"),
            "unlock" to listOf("userPresent"),
            "front_pkg" to listOf("frontPkgChanged", "frontActivityChanged", "activityResumed"),
            "pkg_killed" to listOf("pkgKilled"),
            "bluetooth_connected" to listOf("btConnectionStateChanged"),
            "bluetooth_disconnected" to listOf("btConnectionStateChanged"),
        )
        val names = triggers[trigger] ?: emptyList()
        return names.any { condition.contains(it) }
    }

    /** 返回 null 表示导入为可运行子集；否则导入必须跳过并报告该原因。 */
    fun unsupportedReason(raw: String, availableVars: Set<String>): String? {
        val missing = SceneJson.globalVarNames(raw).filterNot { it in availableVars }
        if (missing.isNotEmpty()) return "缺全局变量 " + missing.joinToString(",")

        val condition = try { SceneJson.parse(raw).firstOrNull()?.condition ?: "" } catch (_: Throwable) { return "rawJson 解析失败" }
        if (Regex("""\b(for|foreach)\s*\(""").containsMatchIn(condition)) return "if/循环方言未实现"
        val parsed = try { SceneJson.parse(raw).firstOrNull() } catch (_: Throwable) { null }
        if (parsed != null && parsed.branches.isNotEmpty()) {
            val allowed = Regex("^(ui\\.showShortToast|audio\\.setRingerMode|sh\\.exe|su\\.exe|killer\\.killPackage|activity\\.launchProcessForPackage)\\(.*\\)$")
            val safe = parsed.branches.all { b -> b.actions.all { allowed.matches(it) } }
            if (!safe) return "if/循环方言未实现"
        } else if (parsed != null && parsed.branches.isEmpty() && Regex("""\bif\s*\(""").containsMatchIn(condition)) {
            return "if/循环方言未实现"
        }
        if (condition.contains("return")) return "条件内 return 未实现"

        // 包名本身可能包含 ".thanos."；API 检测只排除点/词字符前缀，避免误伤官方包名。
        if (hasUnsupportedApi(raw)) {
            return "未支持 API/高风险动作"
        }
        if (raw.contains("new String[]") ||
            raw.contains("/sys/devices/system/cpu/") || raw.contains("settings put secure")) {
            return "未支持 API/高风险动作"
        }
        if (raw.contains("shortcutValue") || raw.contains("args[")) return "快捷指令事实未实现"
        return null
    }

    internal fun hasUnsupportedApi(raw: String): Boolean {
        val unsupported = Regex("""(?:^|[^\w.])(hw|pkg|task|data|io|thanos|System|Long|Thread)\.""")
        return unsupported.containsMatchIn(raw)
    }

    /** 执行当前触发器命中的启用规则；返回日志行，供 Stats/logcat 取证。 */
    fun run(ctx: Context, trigger: String, eventVars: Map<String, Any?>): List<String> {
        if (!Prefs.getBool(Prefs.KEY_SCENES_MASTER, true)) return emptyList()
        val vars = HashMap<String, Any?>()
        for (v in vars()) vars["globalVarOf$" + v.name] = v.values
        vars.putAll(eventVars)
        val out = ArrayList<String>()
        for (r in load()) {
            if (!r.enabled || r.format != 0 || !triggerMatches(r.ruleString, trigger)) continue
            try {
                val lines = SceneJson.run(ctx, r.ruleString, vars)
                out.add("${r.name}: ${lines.joinToString(" | ")}")
            } catch (t: Throwable) {
                out.add("${r.name}: error ${t.message ?: "?"}")
            }
        }
        return out
    }
}
