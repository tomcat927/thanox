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
    )

    private const val OFFICIAL_PKG = "github.tornaco.android.thanos"

    fun parse(json: String): List<Rule> {
        val arr = try { JSONArray(json) } catch (_: Throwable) { return emptyList() }
        val out = ArrayList<Rule>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val acts = ArrayList<String>()
            val aa = o.optJSONArray("actions") ?: JSONArray()
            for (j in 0 until aa.length()) acts.add(aa.optString(j))
            out.add(
                Rule(
                    name = o.optString("name", "rule"),
                    description = o.optString("description", ""),
                    priority = o.optInt("priority", 0),
                    delay = o.optLong("delay", 0L),
                    condition = o.optString("condition", ""),
                    actions = acts,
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

    fun run(ctx: Context, json: String, vars: Map<String, Any?> = emptyMap()): List<String> {
        val out = ArrayList<String>()
        for (r in parse(json)) {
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
