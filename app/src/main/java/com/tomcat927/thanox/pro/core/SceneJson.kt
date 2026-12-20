package com.tomcat927.thanox.pro.core

import android.content.Context
import android.widget.Toast
import org.json.JSONArray

/**
 * 最小官方 JSON 场景 DSL 子集：
 * [
 *  {"name":"x","condition":"frontPkgChanged == true && to == \"pkg\"",
 *   "actions":["ui.showShortToast(\"hi\");","killer.killPackage(to);"]}
 * ]
 * 条件支持 fact（SceneFacts）及 frontPkgChanged/to/pkgKilled/pkgName/from 变量比较；
 * action 支持 ui.showShortToast / killer.killPackage / activity.launchProcessForPackage。
 */
object SceneJson {
    data class Rule(val name: String, val condition: String, val actions: List<String>)

    fun parse(json: String): List<Rule> {
        val arr = try { JSONArray(json) } catch (_: Throwable) { return emptyList() }
        val out = ArrayList<Rule>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val acts = ArrayList<String>()
            val aa = o.optJSONArray("actions") ?: JSONArray()
            for (j in 0 until aa.length()) acts.add(aa.optString(j))
            out.add(Rule(o.optString("name", "rule"), o.optString("condition", ""), acts))
        }
        return out
    }

    fun run(ctx: Context, json: String, vars: Map<String, Any?> = emptyMap()): List<String> {
        val out = ArrayList<String>()
        for (r in parse(json)) {
            val ok = try { eval(ctx, r.condition, vars) } catch (_: Throwable) { false }
            if (!ok) { out.add("skip ${r.name}"); continue }
            out.add("run ${r.name}")
            for (a in r.actions) out.add(exec(ctx, a, vars))
        }
        return out
    }

    private fun eval(ctx: Context, condition: String, vars: Map<String, Any?>): Boolean {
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
        if (!term.contains("==")) return SceneFacts.fact(ctx, term)
        val left = term.substringBefore("==").trim()
        val right = term.substringAfter("==").trim().trim('"')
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
                    if (arg.isNullOrBlank()) "kill: missing pkg" else { AppOps.forceStop(listOf(arg)); "kill $arg" }
                }
                "activity.launchProcessForPackage" -> {
                    if (arg.isNullOrBlank()) "launch: missing pkg" else "launch $arg=" + AppOps.launch(ctx, arg)
                }
                else -> "unknown fn $fn"
            }
        } catch (t: Throwable) {
            "error $fn: " + (t.message ?: "?")
        }
    }

    private fun argValue(raw: String, vars: Map<String, Any?>): String? {
        val a = raw.trim()
        if (a.isEmpty()) return ""
        if ((a.startsWith("\"") && a.endsWith("\"")) || (a.startsWith("'") && a.endsWith("'"))) return a.substring(1, a.length - 1)
        if (a.toIntOrNull() != null || a.toLongOrNull() != null) return a
        return vars[a]?.toString() ?: a
    }
}