package com.tomcat927.thanox.pro.xposed

import android.os.Binder
import android.os.SystemClock
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * 精细自启规则：按显式广播/服务的目标包 + intent action 或调用方包名拦截。
 * 规则文件：
 *  - /data/system/thanox_x/start_block_actions: `targetPkg|action`（action 可为 *）
 *  - /data/system/thanox_x/start_block_callers: `targetPkg|callerPkg`
 */
object StartRuleHook {
    private const val FILE_ACTIONS = "/data/system/thanox_x/start_block_actions"
    private const val FILE_CALLERS = "/data/system/thanox_x/start_block_callers"
    private const val START_LOG = "/data/system/thanox_x/start_log"
    @Volatile private var lastRead = 0L
    @Volatile private var actions: List<Pair<String, String>> = emptyList()
    @Volatile private var callers: List<Pair<String, String>> = emptyList()

    private fun refresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRead < 3000) return
        lastRead = now
        actions = readRules(FILE_ACTIONS)
        callers = readRules(FILE_CALLERS)
    }

    private fun readRules(path: String): List<Pair<String, String>> = try {
        val f = java.io.File(path)
        if (!f.exists() || !f.canRead()) emptyList()
        else f.readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("|") }
            .map { it.substringBefore("|") to it.substringAfter("|") }
    } catch (_: Throwable) { emptyList() }

    private fun callerPkgs(cl: ClassLoader): List<String> = try {
        val uid = Binder.getCallingUid()
        val ag = XposedHelpers.findClass("android.app.AppGlobals", cl)
        val ipm = XposedHelpers.callStaticMethod(ag, "getPackageManager")
        @Suppress("UNCHECKED_CAST")
        (XposedHelpers.callMethod(ipm, "getPackagesForUid", uid) as? Array<String>)?.toList() ?: emptyList()
    } catch (_: Throwable) { emptyList() }

    private fun record(pkg: String, kind: String, action: String, caller: String) {
        try {
            val ts = java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())
            java.io.File(START_LOG).appendText("$ts|block|$pkg|$kind|$caller|action=$action\n")
        } catch (_: Throwable) { }
    }

    fun install(cl: ClassLoader) {
        val cb = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                try {
                    val mn = param.method?.name ?: return
                    if (!mn.startsWith("broadcastIntent") && mn != "startService") return
                    val intent = param.args.filterIsInstance<android.content.Intent>().firstOrNull() ?: return
                    val explicitPkg = intent.component?.packageName ?: intent.`package`
                    val pkg = explicitPkg ?: "*"
                    refresh()
                    if (actions.isEmpty() && callers.isEmpty()) return
                    val action = intent.action ?: ""
                    var why = ""
                    if (actions.any { (it.first == pkg || it.first == "*") && (it.second == "*" || it.second == action) }) why = "action"
                    if (why.isEmpty() && callers.isNotEmpty()) {
                        val caller0 = callerPkgs(cl).firstOrNull { it != pkg } ?: ""
                        if (callers.any { (it.first == pkg || it.first == "*") && it.second == caller0 }) why = "caller"
                    }
                    if (why.isEmpty()) return
                    val kind = if (mn.startsWith("broadcast")) "broadcast" else "service"
                    try {
                        if (kind == "broadcast") param.setResult(0) else param.setResult(null)
                    } catch (_: Throwable) { }
                    val caller = callerPkgs(cl).firstOrNull { it != pkg } ?: ""
                    XposedBridge.log("[Thanox] start-rule blocked: $pkg $kind action=$action caller=$caller by=$why")
                    record(pkg, kind, action, caller)
                } catch (t: Throwable) {
                    XposedBridge.log(t)
                }
            }
        }
        try {
            val ams = XposedHelpers.findClass("com.android.server.am.ActivityManagerService", cl)
            for (m in arrayOf("broadcastIntent", "broadcastIntentWithFeature", "startService")) {
                runCatching { XposedBridge.hookAllMethods(ams, m, cb) }
            }
            XposedBridge.log("[Thanox] StartRuleHook installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}