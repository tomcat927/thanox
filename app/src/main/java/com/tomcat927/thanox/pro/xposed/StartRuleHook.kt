package com.tomcat927.thanox.pro.xposed

import android.os.Binder
import android.os.SystemClock
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers

/**
 * 精细自启规则：按显式广播/服务/Provider 冷启动的目标包 + intent action 或调用方包名拦截。
 * 规则文件：
 *  - /data/system/thanox_x/start_block_actions: `targetPkg|action`（action 可为 *）
 *  - /data/system/thanox_x/start_block_callers: `targetPkg|callerPkg`
 *
 * 调用方取证要点（2026-12-22）：
 *  - 广播/服务：AMS.broadcastIntent/startService 在调用方 binder 线程执行，Binder.getCallingUid() 就是真实调用方；
 *    另有 HostingRecord.getDefiningPackageName() 兜底。
 *  - Provider 冷启动：调用链 caller→AMS→ContentProviderHelper.getContentProviderImpl→ProcessList.startProcessLocked。
 *    getContentProviderImpl 内部先 Binder.clearCallingIdentity() 再 startProcessLocked()，因此到 ProcessList 时
 *    Binder.getCallingUid() 已变成 system(1000)，且 HostingRecord 只有 ComponentName、getDefiningPackageName() 为空。
 *    真实调用方由 getContentProviderImpl(caller,name,token,**callingUid**,**callingPackage**,...) 的显式入参携带，
 *    故 hook getContentProviderImpl 把 callingUid/callingPackage 暂存到当前 binder 线程，供同一线程的
 *    ProcessList.startProcessLocked hook 读取，实现 Provider 冷启动的 caller 规则匹配与取证。
 */
object StartRuleHook {
    private const val FILE_ACTIONS = "/data/system/thanox_x/start_block_actions"
    private const val FILE_CALLERS = "/data/system/thanox_x/start_block_callers"
    private const val START_LOG = "/data/system/thanox_x/start_log"
    private const val PROVIDER_PROBE = "/data/system/thanox_x/provider_probe"
    @Volatile private var lastRead = 0L
    @Volatile private var actions: List<Pair<String, String>> = emptyList()
    @Volatile private var callers: List<Pair<String, String>> = emptyList()

    /** getContentProviderImpl 的 callingUid/callingPackage 显式入参快照，绑定到当前 binder 线程。 */
    private data class ProviderCtx(val name: String, val uid: Int, val callingPkg: String)
    private val providerCtx = ThreadLocal<ProviderCtx?>()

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

    /** uid → 包名列表（AppGlobals.PackageManager.getPackagesForUid）。 */
    private fun pkgsForUid(cl: ClassLoader, uid: Int): List<String> = try {
        if (uid <= 0) emptyList() else {
            val ag = XposedHelpers.findClass("android.app.AppGlobals", cl)
            val ipm = XposedHelpers.callStaticMethod(ag, "getPackageManager")
            @Suppress("UNCHECKED_CAST")
            (XposedHelpers.callMethod(ipm, "getPackagesForUid", uid) as? Array<String>)?.toList() ?: emptyList()
        }
    } catch (_: Throwable) { emptyList() }

    private fun record(pkg: String, kind: String, action: String, caller: String) {
        try {
            val ts = java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())
            java.io.File(START_LOG).appendText("$ts|block|$pkg|$kind|$caller|action=$action\n")
        } catch (_: Throwable) { }
    }

    /** Provider 冷启动取证：把真实拿到的调用方信息（uid/包名/definingPackage）写入 provider_probe。 */
    private fun probe(target: String, action: String, typ: String, uid: Int, pkgs: List<String>, callingPkg: String, defPkg: String) {
        try {
            val ts = java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date())
            val line = "$ts|provider|target=$target|type=$typ|uid=$uid|pkgs=${pkgs.joinToString(",")}|callingPkg=$callingPkg|defPkg=$defPkg|action=$action"
            val f = java.io.File(PROVIDER_PROBE)
            f.appendText("$line\n")
            if (f.length() > 64_000L) {
                val keep = f.readLines().takeLast(200)
                f.writeText(keep.joinToString("\n") + "\n")
            }
            XposedBridge.log("[Thanox] provider-probe $line")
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
                        val uidPkgs = pkgsForUid(cl, Binder.getCallingUid())
                        val caller0 = uidPkgs.firstOrNull { it != pkg } ?: ""
                        if (callers.any { (it.first == pkg || it.first == "*") && it.second == caller0 }) why = "caller"
                    }
                    if (why.isEmpty()) return
                    val kind = if (mn.startsWith("broadcast")) "broadcast" else "service"
                    try {
                        if (kind == "broadcast") param.setResult(0) else param.setResult(null)
                    } catch (_: Throwable) { }
                    val caller = pkgsForUid(cl, Binder.getCallingUid()).firstOrNull { it != pkg } ?: ""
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
        // Provider 冷启动调用方取证：暂存 getContentProviderImpl 的 callingUid/callingPackage（显式入参，最可靠）。
        try {
            val helper = XposedHelpers.findClass("com.android.server.am.ContentProviderHelper", cl)
            val pcb = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    try {
                        val name = param.args.getOrNull(1) as? String ?: ""
                        val uid = (param.args.getOrNull(3) as? Int) ?: Binder.getCallingUid()
                        val callingPkg = param.args.getOrNull(4) as? String ?: ""
                        providerCtx.set(ProviderCtx(name, uid, callingPkg))
                    } catch (_: Throwable) { }
                }
                override fun afterHookedMethod(param: MethodHookParam) {
                    try { providerCtx.remove() } catch (_: Throwable) { }
                }
            }
            XposedBridge.hookAllMethods(helper, "getContentProviderImpl", pcb)
            XposedBridge.log("[Thanox] StartRuleHook provider-caller hook installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
        // ProcessList.startProcessLocked：按 HostingRecord action/来源包做 Provider/广播冷启动规则
        try {
            val pl = XposedHelpers.findClass("com.android.server.am.ProcessList", cl)
            val pcb = object : XC_MethodHook() {
                override fun beforeHookedMethod(param: MethodHookParam) {
                    try { checkProcessStart(param, cl) } catch (t: Throwable) { XposedBridge.log(t) }
                }
            }
            XposedBridge.hookAllMethods(pl, "startProcessLocked", pcb)
            XposedBridge.log("[Thanox] StartRuleHook process hook installed")
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }

    private fun checkProcessStart(param: XC_MethodHook.MethodHookParam, cl: ClassLoader) {
        var target = ""
        var hr: Any? = null
        for (a in param.args) {
            if (a == null) continue
            val cn = a.javaClass.name
            if (cn.endsWith("HostingRecord")) hr = a
            if (target.isEmpty() && cn.endsWith("ProcessRecord")) {
                try {
                    val info = XposedHelpers.getObjectField(a, "info")
                    target = XposedHelpers.getObjectField(info, "packageName") as? String ?: ""
                } catch (_: Throwable) { }
            }
            if (target.isEmpty() && a is String && a.contains(".") && !a.contains("/")) {
                target = a.substringBefore(":")
            }
        }
        if (target.isEmpty() || hr == null) return
        val action = try { XposedHelpers.callMethod(hr, "getAction") as? String } catch (_: Throwable) { null } ?: ""
        val defPkg = try { XposedHelpers.callMethod(hr, "getDefiningPackageName") as? String } catch (_: Throwable) { null } ?: ""
        val typ = try { XposedHelpers.callMethod(hr, "getType") as? String } catch (_: Throwable) { null } ?: ""
        val isProvider = typ.contains("content", true)
        refresh()

        // 调用方候选：Provider 冷启动优先用 getContentProviderImpl 暂存的 callingUid/callingPackage（此点
        // Binder.getCallingUid 已被 clearCallingIdentity 归零，不能用）；广播/服务沿用 definingPackage + Binder。
        var callerUid = -1
        var callerPkgRaw = ""
        if (isProvider) {
            val tc = providerCtx.get()
            if (tc != null) {
                callerUid = tc.uid
                callerPkgRaw = tc.callingPkg
            }
        }
        if (callerUid <= 0) runCatching { callerUid = Binder.getCallingUid() }.getOrNull()
        val uidPkgs = pkgsForUid(cl, callerUid)
        val candidates = LinkedHashSet<String>()
        if (defPkg.isNotBlank()) candidates.add(defPkg)
        uidPkgs.forEach { if (it.isNotBlank()) candidates.add(it) }
        if (callerPkgRaw.isNotBlank()) candidates.add(callerPkgRaw)
        val caller = candidates.firstOrNull { it != target } ?: defPkg

        // Provider 取证：配置了 caller 规则时，记录每次 content provider 冷启动真实拿到的调用方信息
        if (isProvider && callers.isNotEmpty()) {
            probe(target, action, typ, callerUid, uidPkgs, callerPkgRaw, defPkg)
        }

        if (actions.isEmpty() && callers.isEmpty()) return
        var why = ""
        if (actions.any { (it.first == target || it.first == "*") && (it.second == "*" || it.second == action) }) why = "action"
        if (why.isEmpty() && callers.isNotEmpty()) {
            if (callers.any { r -> (r.first == target || r.first == "*") && candidates.contains(r.second) }) why = "caller"
        }
        if (why.isEmpty()) return
        try { param.setResult(null) } catch (_: Throwable) { }
        XposedBridge.log("[Thanox] start-rule blocked process: $target type=$typ action=$action caller=$caller uid=$callerUid by=$why")
        record(target, "process:$typ", action, caller)
    }
}
