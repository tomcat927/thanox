package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

data class AppEntry(val pkg: String, val label: String, val system: Boolean)

/**
 * 列表 + 单/批量 AppOps 应用（后台运行、后台任意、唤醒锁、待机桶、强停、停用/启用）。
 * 执行后端：Shizuku 优先，su 兜底（见 Shell）。
 */
object AppOps {

    /** 受保护、不允许停用的包（系统关键 + 自身）。 */
    private val guard = setOf(
        "com.tomcat927.thanox.pro",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.launcher3",
        "com.google.android.gms",
        "android"
    )

    fun canDisable(pkg: String): Boolean =
        !(Prefs.getBool(Prefs.KEY_GLOBAL_WHITELIST, true) && guard.contains(pkg))

    /** 全局白名单保护集：系统应用(FLAG_SYSTEM) + 核心 guard + 自身。用于限制名单/清理/冻结时豁免系统应用。 */
    fun systemProtected(ctx: Context): Set<String> {
        val sys = try {
            ctx.packageManager.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 }
                .map { it.packageName }.toSet()
        } catch (_: Throwable) { emptySet() }
        return sys + guard + ctx.packageName
    }

    fun listLaunchable(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val ris = try { pm.queryIntentActivities(intent, 0) } catch (e: Exception) { emptyList() }
        val seen = HashSet<String>()
        val out = ArrayList<AppEntry>()
        for (ri in ris) {
            val pkg = ri.activityInfo.packageName
            if (!seen.add(pkg)) continue
            val ai: ApplicationInfo? = try { pm.getApplicationInfo(pkg, 0) } catch (e: Exception) { null }
            val label = if (ai != null) {
                try { pm.getApplicationLabel(ai).toString() } catch (e: Exception) { pkg }
            } else pkg
            val sys = ((ai?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0
            out.add(AppEntry(pkg, label.ifBlank { pkg }, sys))
        }
        if (out.isEmpty()) {
            val raw = try { Xposed.packages("all") ?: Shell.exec("pm list packages") } catch (e: Throwable) { "" }
            for (line in raw.lineSequence()) {
                val pkg = line.removePrefix("package:").trim()
                if (pkg.isBlank() || pkg == "android" || !seen.add(pkg)) continue
                val ai: ApplicationInfo? = try { pm.getApplicationInfo(pkg, 0) } catch (e: Exception) { null }
                val label = if (ai != null) {
                    try { pm.getApplicationLabel(ai).toString() } catch (e: Exception) { pkg }
                } else pkg
                val sys = ((ai?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0
                out.add(AppEntry(pkg, label.ifBlank { pkg }, sys))
            }
        }
        out.sortBy { it.label.lowercase() }
        return out
    }

    /** 压：后台运行忽略 + 后台任意忽略 + 唤醒锁忽略 + 待机桶受限 + 立即强停；优先 Xposed binder。 */
    fun restrict(pkgs: List<String>): Int {
        for (p in pkgs) {
            setOp(p, "RUN_IN_BACKGROUND", "ignore")
            setOp(p, "RUN_ANY_IN_BACKGROUND", "ignore")
            setOp(p, "WAKE_LOCK", "ignore")
            setStandby(p, "restricted")
            forceStop(listOf(p))
        }
        return pkgs.size
    }

    /** 放：恢复默认 + 唤醒锁允许 + 待机桶 active；优先 Xposed binder。 */
    fun allow(pkgs: List<String>): Int {
        for (p in pkgs) {
            setOp(p, "RUN_IN_BACKGROUND", "default")
            setOp(p, "RUN_ANY_IN_BACKGROUND", "default")
            setOp(p, "WAKE_LOCK", "allow")
            setStandby(p, "active")
        }
        return pkgs.size
    }

    // ---- 逐项 AppOps（v0.7 详情页勾选） ----
    fun setOp(pkg: String, op: String, mode: String) {
        val r = try { Xposed.request(Prefs.appCtx, "appops", "$pkg|$op|$mode") } catch (_: Throwable) { null }
        if (r != "ok") Shell.exec("cmd appops set $pkg $op $mode")
    }

    fun setStandby(pkg: String, bucket: String) {
        val r = try { Xposed.request(Prefs.appCtx, "standby", "$pkg|$bucket") } catch (_: Throwable) { null }
        if (r != "ok") Shell.exec("am set-standby-bucket $pkg $bucket")
    }

    fun readOp(pkg: String, op: String): String =
        Xposed.appOpsGet(pkg, op) ?: Shell.exec("cmd appops get $pkg $op")

    fun readBucket(pkg: String): String =
        Xposed.standbyGet(pkg) ?: Shell.exec("am get-standby-bucket $pkg")

    fun forceStop(pkgs: List<String>): Int {
        for (p in pkgs) {
            val r = try { Xposed.request(Prefs.appCtx, "forcestop", p) } catch (_: Throwable) { null }
            if (r != "ok") Shell.exec("am force-stop $p")
        }
        return pkgs.size
    }

    /** 读回多行状态（用于详情展示）。 */
    fun readState(pkg: String): String = Shell.exec(
        "cmd appops get $pkg RUN_IN_BACKGROUND; " +
        "cmd appops get $pkg RUN_ANY_IN_BACKGROUND; " +
        "cmd appops get $pkg WAKE_LOCK; " +
        "am get-standby-bucket $pkg"
    )

    // ---- 组件/应用禁用（v0.7） ----
    fun disableApp(pkg: String): String {
        if (!canDisable(pkg)) return "受保护，拒绝停用"
        val r = try { Xposed.request(Prefs.appCtx, "disable", pkg) } catch (_: Throwable) { null }
        if (r == "ok") return "ok"
        return Shell.exec("pm disable-user --user 0 $pkg")
    }

    fun enableApp(pkg: String): String {
        val r = try { Xposed.request(Prefs.appCtx, "enable", pkg) } catch (_: Throwable) { null }
        if (r == "ok") return "ok"
        return Shell.exec("pm enable $pkg")
    }

    fun isDisabled(pkg: String): Boolean =
        Shell.exec("pm list packages -d").contains(":$pkg")

    // ---- 冻结 / 解冻（v0.8，pm suspend/unsuspend） ----
    fun suspendApp(pkg: String): String {
        if (!canDisable(pkg)) return "受保护，拒绝冻结"
        val r = try { Xposed.request(Prefs.appCtx, "suspend", pkg) } catch (_: Throwable) { null }
        if (r == "ok") return "ok"
        return Shell.exec("pm suspend --user 0 $pkg")
    }

    fun unsuspendApp(pkg: String): String {
        val r = try { Xposed.request(Prefs.appCtx, "unsuspend", pkg) } catch (_: Throwable) { null }
        if (r == "ok") return "ok"
        return Shell.exec("pm unsuspend --user 0 $pkg")
    }

    fun isSuspended(pkg: String): Boolean =
        (Xposed.dumpsys("package", pkg) ?: Shell.exec("dumpsys package $pkg")).contains("suspended=true")

    /** 打开该 App。 */
    fun launch(context: Context, pkg: String): Boolean {
        try {
            val it = context.packageManager.getLaunchIntentForPackage(pkg)
            if (it != null) {
                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(it)
                return true
            }
        } catch (_: Throwable) { }
        // 兜底：某些机型 queryIntentActivities 受限，用 monkey 拉起
        if (Xposed.launch(pkg) == "ok") return true
        return try {
            val out = Shell.exec("monkey -p $pkg -c android.intent.category.LAUNCHER 1")
            !out.contains("No activities found") && !out.contains("aborted") && !out.startsWith("错误")
        } catch (_: Throwable) { false }
    }
}