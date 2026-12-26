package com.tomcat927.thanox.pro.core

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.widget.Toast
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

/**
 * 最小官方 JSON 场景 DSL 子集：
 * [
 *  {"name":"x","description":"...","priority":1,"delay":0,
 *   "condition":"frontPkgChanged == true && to == \"pkg\"",
 *   "actions":["ui.showShortToast(\"hi\");","killer.killPackage(to);"]}
 * ]
 * 条件支持 fact（SceneFacts）、事件变量、官方包名别名和 globalVarOf$<name>.contains；
 * action 支持 ui / killer / activity / sh / su / audio.setRingerMode 的导入子集。
 */
object SceneJson {
    data class Rule(
        val name: String,
        val description: String,
        val priority: Int,
        val delay: Long,
        val condition: String,
        val actions: List<String>,
        val branches: List<Branch> = emptyList(),
    )

    /** 官方 if/else if 的最小分支模型；不支持嵌套块、else 和赋值。 */
    data class Branch(val condition: String, val actions: List<String>)

    private const val OFFICIAL_PKG = "github.tornaco.android.thanos"
    private const val SCANNER_STEP_LIMIT = 100_000

    fun parse(json: String): List<Rule> {
        val arr = try { JSONArray(json) } catch (_: Throwable) { return emptyList() }
        val out = ArrayList<Rule>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val acts = ArrayList<String>()
            val aa = o.optJSONArray("actions") ?: JSONArray()
            for (j in 0 until aa.length()) acts.add(aa.optString(j))
            val condition = o.optString("condition", "")
            val branches = ifDialect(condition)
            out.add(
                Rule(
                    name = o.optString("name", "rule"),
                    description = o.optString("description", ""),
                    priority = o.optInt("priority", 0),
                    delay = o.optLong("delay", 0L),
                    actions = acts,
                    condition = condition,
                    branches = branches,
                )
            )
        }
        return out
    }

    fun globalVarNames(raw: String): List<String> =
        Regex("""globalVarOf\$[^\s.)=]+""").findAll(raw)
            .map { it.value.removePrefix("globalVarOf$") }
            .distinct()
            .toList()

    /** 只解析 `if(cond){actions} else if(cond){actions}`；返回 null 表示方言语法超出该子集。 */
    private fun ifDialect(condition: String): List<Branch> {
        val s = condition.trim()
        if (!s.startsWith("if(")) return emptyList()
        val branches = ArrayList<Branch>()
        var i = 0
        while (i < s.length) {
            val isIf = s.startsWith("if(", i)
            val isElseIf = s.startsWith("else if(", i)
            if (!isIf && !isElseIf) return emptyList()
            val open = s.indexOf('(', i)
            val close = balanced(s, open, '(', ')') ?: return emptyList()
            val cond = s.substring(open + 1, close).trim()
            var j = close + 1
            while (j < s.length && s[j].isWhitespace()) j++
            if (j >= s.length || s[j] != '{') return emptyList()
            val bodyEnd = balanced(s, j, '{', '}') ?: return emptyList()
            val actions = branchActions(s.substring(j + 1, bodyEnd)) ?: return emptyList()
            branches.add(Branch(cond, actions))
            j = bodyEnd + 1
            while (j < s.length && (s[j].isWhitespace() || s[j] == ';')) j++
            if (j >= s.length) return branches
            i = j
        }
        return branches
    }

    /** 返回闭合下标；引号内的括号/花括号不参与配对。 */
    private fun balanced(s: String, start: Int, open: Char, close: Char): Int? {
        if (start < 0 || start >= s.length || s[start] != open) return null
        var depth = 0
        var quote: Char? = null
        var i = start
        var steps = 0
        while (i < s.length) {
            if (++steps > SCANNER_STEP_LIMIT) return null
            val c = s[i]
            if (quote != null) {
                if (c == '\\') i += 2
                else if (c == quote) {
                    quote = null
                    i++
                }
                continue
            }
            if (c == '"' || c == '\'') quote = c
            else if (c == open) depth++
            else if (c == close) {
                depth--
                if (depth == 0) return i
            }
            i++
        }
        return null
    }

    private fun branchActions(body: String): List<String>? {
        val out = ArrayList<String>()
        var quote: Char? = null
        var start = 0
        var i = 0
        var steps = 0
        while (i < body.length) {
            if (++steps > SCANNER_STEP_LIMIT) return null
            val c = body[i]
            if (quote != null) {
                if (c == '\\') i += 2
                else if (c == quote) {
                    quote = null
                    i++
                }
                continue
            }
            if (c == '"' || c == '\'') quote = c
            if (c == ';') {
                val part = body.substring(start, i).trim()
                if (part.isNotEmpty() && !isSimpleAction(part)) return null
                if (part.isNotEmpty()) out.add(part)
                start = i + 1
            }
            i++
        }
        val tail = body.substring(start).trim()
        if (tail.isNotEmpty()) {
            if (!isSimpleAction(tail)) return null
            out.add(tail)
        }
        return out
    }

    /** 分支动作不允许 `+` 拼接或嵌套方言；API 执行层仍有白名单。 */
    private fun isSimpleAction(action: String): Boolean {
        if (hasTopLevelPlus(action)) return false
        return Regex("^([A-Za-z0-9_.]+)\\((.*)\\)$", RegexOption.DOT_MATCHES_ALL)
            .matches(action) && action.startsWith("if(").not()
    }

    private fun hasTopLevelPlus(action: String): Boolean {
        var quote: Char? = null
        var i = 0
        var steps = 0
        while (i < action.length) {
            if (++steps > SCANNER_STEP_LIMIT) return true
            val c = action[i]
            if (quote != null) {
                if (c == '\\') i += 2
                else if (c == quote) {
                    quote = null
                    i++
                }
                continue
            }
            if (c == '"' || c == '\'') quote = c
            else if (c == '+') return true
            i++
        }
        return false
    }

    fun run(ctx: Context, json: String, vars: Map<String, Any?> = emptyMap()): List<String> {
        val out = ArrayList<String>()
        for (r in parse(json)) {
            if (r.branches.isNotEmpty()) {
                val branch = r.branches.firstOrNull {
                    try { eval(ctx, it.condition, vars) } catch (_: Throwable) { false }
                }
                if (branch == null) { out.add("skip ${r.name}"); continue }
                out.add("run ${r.name}")
                if (r.delay > 0) {
                    out.add("delay ${r.name} ${r.delay}ms")
                    val app = ctx.applicationContext
                    Handler(app.mainLooper).postDelayed({ for (a in branch.actions) exec(app, a, vars) }, r.delay)
                } else {
                    for (a in branch.actions) out.add(exec(ctx, a, vars))
                }
            } else {
                val ok = try { eval(ctx, r.condition, vars) } catch (_: Throwable) { false }
                if (!ok) { out.add("skip ${r.name}"); continue }
                out.add("run ${r.name}")
                if (r.delay > 0) {
                    out.add("delay ${r.name} ${r.delay}ms")
                    val app = ctx.applicationContext
                    Handler(app.mainLooper).postDelayed({ for (a in r.actions) exec(app, a, vars) }, r.delay)
                } else {
                    for (a in r.actions) out.add(exec(ctx, a, vars))
                }
            }
        }
        return out
    }

    fun eval(ctx: Context, condition: String, vars: Map<String, Any?>): Boolean {
        val c = condition.trim()
        if (c.isEmpty()) return true
        return c.split("||").any { group ->
            val terms = group.split("&&").map { it.trim() }.filter { it.isNotEmpty() }
            terms.isNotEmpty() && terms.all { term ->
                val neg = term.startsWith("!")
                val t = if (neg) term.substring(1).trim() else term
                val v = evalTerm(ctx, t, vars)
                if (neg) !v else v
            }
        }
    }

    private fun evalTerm(ctx: Context, term: String, vars: Map<String, Any?>): Boolean {
        val t0 = term.trim().removePrefix("(").removeSuffix(")").trim()
        val contains = Regex("""^globalVarOf\$([^.\s]+)\.contains\((.*)\)$""").find(t0)
        if (contains != null) {
            val list = vars["globalVarOf$" + contains.groupValues[1]] as? List<*> ?: return false
            val needle = argValue(contains.groupValues[2].trim(), vars)
            return needle != null && list.any { it?.toString() == needle }
        }
        if (!t0.contains("==")) return SceneFacts.fact(ctx, t0)
        val left = t0.substringBefore("==").trim()
        val right = t0.substringAfter("==").trim().trim('"')
        val lv: String? = when (left) {
            "frontPkgChanged" -> "true"
            "pkgKilled" -> "true"
            else -> vars[left]?.toString()
        }
        if (lv == null) {
            // fact == true/false
            val f = SceneFacts.fact(ctx, left)
            return f.toString() == right.lowercase()
        }
        if (left == "pkgName") return normalizePkg(ctx, lv) == normalizePkg(ctx, right)
        return lv == right
    }

    private fun exec(ctx: Context, stmt: String, vars: Map<String, Any?>): String {
        val m = Regex("^([A-Za-z0-9_.]+)\\((.*)\\)\\s*;?$").find(stmt.trim()) ?: return "unknown $stmt"
        val fn = m.groupValues[1]
        val arg = argValue(m.groupValues[2].trim(), vars)
        return try {
            when (fn) {
                "ui.showShortToast" -> {
                    val app = ctx.applicationContext
                    android.os.Handler(app.mainLooper).post {
                        try { Toast.makeText(app, arg ?: "", Toast.LENGTH_SHORT).show() } catch (_: Throwable) { }
                    }
                    "toast ${arg ?: ""}"
                }
                "killer.killPackage" -> {
                    val pkg = arg?.let { normalizePkg(ctx, it) }
                    if (pkg.isNullOrBlank()) "kill: missing pkg" else { AppOps.forceStop(listOf(pkg)); "kill $pkg" }
                }
                "activity.launchProcessForPackage" -> {
                    val pkg = arg?.let { normalizePkg(ctx, it) }
                    if (pkg.isNullOrBlank()) "launch: missing pkg" else "launch $pkg=" + AppOps.launch(ctx, pkg)
                }
                "sh.exe" -> {
                    if (arg.isNullOrBlank()) "sh: missing command" else runCommand(ctx, arg, false)
                }
                "su.exe" -> {
                    if (!hasRoot()) "skip su: no root"
                    else if (arg.isNullOrBlank()) "su: missing command" else runCommand(ctx, arg, true)
                }
                "audio.setRingerMode" -> {
                    val mode = Regex("""(?:.*RINGER_MODE\s*=\s*)?([0-2])\s*$""").find(arg ?: "")?.groupValues?.get(1)
                    if (mode == null) "ringer: missing mode"
                    else {
                        ctx.getSystemService(AudioManager::class.java)?.setRingerMode(mode.toInt())
                        "ringer $mode"
                    }
                }
                else -> "unknown fn $fn"
            }
        } catch (t: Throwable) {
            "error $fn: " + (t.message ?: "?")
        }
    }

    fun normalizePkg(ctx: Context, pkg: String): String = when (pkg) {
        OFFICIAL_PKG, "$OFFICIAL_PKG.pro" -> ctx.packageName
        else -> pkg
    }

    @Volatile private var rootCache: Pair<Long, Boolean>? = null

    private fun hasRoot(): Boolean {
        val now = System.currentTimeMillis()
        rootCache?.let { (at, ok) -> if (now - at < 60_000L) return ok }
        val ok = try {
            val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
            val text = p.inputStream.use { BufferedReader(InputStreamReader(it)).readText() }
            val exited = p.waitFor(2L, TimeUnit.SECONDS)
            if (!exited) p.destroy()
            exited && text.contains("uid=0")
        } catch (_: Throwable) { false }
        rootCache = now to ok
        return ok
    }

    private fun runCommand(ctx: Context, cmd: String, root: Boolean): String = try {
        val argv = if (root) arrayOf("su", "-c", cmd) else arrayOf("sh", "-c", cmd)
        val p = Runtime.getRuntime().exec(argv)
        val stdout = p.inputStream.use { BufferedReader(InputStreamReader(it)).readText().trim() }
        val stderr = p.errorStream.use { BufferedReader(InputStreamReader(it)).readText().trim() }
        val code = p.waitFor()
        if (code == 0) "cmd=$cmd" + stdout.take(200) else "cmd-fail($code)=$cmd" + (stderr + stdout).take(200)
    } catch (t: Throwable) {
        "cmd-error=$cmd ${t.message ?: "?"}"
    }

    private fun argValue(raw: String, vars: Map<String, Any?>): String? {
        val a = raw.trim()
        if (a.isEmpty()) return ""
        if ((a.startsWith("\"") && a.endsWith("\"")) || (a.startsWith("'") && a.endsWith("'"))) return a.substring(1, a.length - 1)
        if (a.toIntOrNull() != null || a.toLongOrNull() != null) return a
        return vars[a]?.toString() ?: a
    }
}
