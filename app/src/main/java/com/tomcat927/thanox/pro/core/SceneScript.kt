package com.tomcat927.thanox.pro.core

/**
 * 最小场景脚本引擎：一行一条命令，支持
 *  allow/restrict/kill/freeze/unfreeze/hide/unhide/wakeblock/wakeallow <pkg>、cleanall。
 * 所有动作复用现有 Xposed 后端（AppOps/Freeze/XposedFiles/Rules）。
 */
object SceneScript {
    fun run(script: String): List<String> {
        val out = ArrayList<String>()
        for (raw in script.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val cmd = line.substringBefore(" ").lowercase()
            val arg = if (line.contains(" ")) line.substringAfter(" ").trim() else ""
            try {
                when (cmd) {
                    "allow" -> {
                        if (arg.isBlank()) { out.add("allow: missing pkg"); continue }
                        AppOps.setOp(arg, "RUN_IN_BACKGROUND", "allow")
                        AppOps.setOp(arg, "RUN_ANY_IN_BACKGROUND", "allow")
                        AppOps.setOp(arg, "WAKE_LOCK", "allow")
                        AppOps.setStandby(arg, "active")
                        out.add("allow $arg")
                    }
                    "restrict" -> { if (arg.isBlank()) out.add("restrict: missing pkg") else { AppOps.restrict(listOf(arg)); out.add("restrict $arg") } }
                    "kill" -> { if (arg.isBlank()) out.add("kill: missing pkg") else { AppOps.forceStop(listOf(arg)); out.add("kill $arg") } }
                    "freeze" -> { if (arg.isBlank()) out.add("freeze: missing pkg") else out.add("freeze $arg=" + Freeze.freeze(arg)) }
                    "unfreeze" -> { if (arg.isBlank()) out.add("unfreeze: missing pkg") else out.add("unfreeze $arg=" + Freeze.unfreeze(arg)) }
                    "hide" -> { if (arg.isBlank()) out.add("hide: missing pkg") else { XposedFiles.add("hide_apps", arg); out.add("hide $arg") } }
                    "unhide" -> { if (arg.isBlank()) out.add("unhide: missing pkg") else { XposedFiles.remove("hide_apps", arg); out.add("unhide $arg") } }
                    "wakeblock" -> { if (arg.isBlank()) out.add("wakeblock: missing pkg") else { XposedFiles.add("wakelock_block", arg); out.add("wakeblock $arg") } }
                    "wakeallow" -> { if (arg.isBlank()) out.add("wakeallow: missing pkg") else { XposedFiles.remove("wakelock_block", arg); out.add("wakeallow $arg") } }
                    "cleanall" -> out.add("cleanall n=" + Rules.cleanBackground())
                    else -> out.add("unknown: $line")
                }
            } catch (t: Throwable) {
                out.add("error $line: " + (t.message ?: "?"))
            }
        }
        return out
    }
}