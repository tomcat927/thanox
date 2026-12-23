package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

data class AppEntry(val pkg: String, val label: String, val system: Boolean)

/**
 * 列表 + 单/批量 AppOps 应用（后台运行、后台任意、唤醒锁、待机桶、强停、停用/启用）。
 * 执行后端：system_server 的 Xposed 模块（Binder `thanox_xposed`，见 Xposed / XposedServer）；无模块时相关操作为 no-op。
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

    /** 当前/默认输入法包名（清理/冻结绝不能动，否则输入法被切换、无法打字）。 */
    fun currentImePkg(): String = try {
        (android.provider.Settings.Secure.getString(
            Prefs.appCtx.contentResolver,
            android.provider.Settings.Secure.DEFAULT_INPUT_METHOD
        ) ?: "").substringBefore('/')
    } catch (_: Throwable) { "" }

    /** 桌面启动器包名（强停/冻结桌面会导致整机无法回桌面）。 */
    fun homePkg(): String = try {
        Prefs.appCtx.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName ?: ""
    } catch (_: Throwable) { "" }

    /** 系统级永久保护集：当前输入法 + 桌面。清理/划卡/场景/一键加速/冻结一律豁免。 */
    fun protectedSystemPkgs(): Set<String> = setOfNotNull(
        currentImePkg().ifBlank { null },
        homePkg().ifBlank { null }
    )

    fun canDisable(pkg: String): Boolean {
        if (pkg in protectedSystemPkgs()) return false   // 输入法/桌面永不禁用、不冻结
        return !(Prefs.getBool(Prefs.KEY_GLOBAL_WHITELIST, true) && guard.contains(pkg))
    }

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
            val raw = try { Xposed.packages("all") ?: "" } catch (e: Throwable) { "" }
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
        val self = Prefs.appCtx.packageName
        for (p in pkgs) {
            if (p == self) { Stats.log("跳过限制(自身保护)：$p"); continue }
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
    }

    fun setStandby(pkg: String, bucket: String) {
        val r = try { Xposed.request(Prefs.appCtx, "standby", "$pkg|$bucket") } catch (_: Throwable) { null }
    }

    fun readOp(pkg: String, op: String): String =
        Xposed.appOpsGet(pkg, op) ?: ""

    fun readBucket(pkg: String): String =
        Xposed.standbyGet(pkg) ?: ""

    fun forceStop(pkgs: List<String>): Int {
        val sysProt = protectedSystemPkgs()
        val self = Prefs.appCtx.packageName
        var n = 0
        for (p in pkgs) {
            // 保护：自身永不强停（否则任何清理/场景/手动操作都可能把 Thanox 自己杀掉，后台服务随之停摆）
            if (p == self) { Stats.log("跳过强停(自身保护)：$p"); continue }
            // 保护：当前输入法 / 桌面 永不强停（否则锁屏清理会把输入法杀掉 → 键盘被切换）
            if (p in sysProt) { Stats.log("跳过强停(输入法/桌面保护)：$p"); continue }
            val r = try { Xposed.request(Prefs.appCtx, "forcestop", p) } catch (_: Throwable) { null }
            n++
        }
        return n
    }

    /** 读回多行状态（用于详情展示）。 */
    fun readState(pkg: String): String = buildString {
        append("RUN_IN_BACKGROUND: ").append(readOp(pkg, "RUN_IN_BACKGROUND")).append("\n")
        append("RUN_ANY_IN_BACKGROUND: ").append(readOp(pkg, "RUN_ANY_IN_BACKGROUND")).append("\n")
        append("WAKE_LOCK: ").append(readOp(pkg, "WAKE_LOCK")).append("\n")
        append("BUCKET: ").append(readBucket(pkg))
    }

    // ---- 组件/应用禁用（v0.7） ----
    fun disableApp(pkg: String): String {
        if (!canDisable(pkg)) return "protected"
        val r = try { Xposed.request(Prefs.appCtx, "disable", pkg) } catch (_: Throwable) { null }
        return r ?: "ERR"
    }

    fun enableApp(pkg: String): String {
        val r = try { Xposed.request(Prefs.appCtx, "enable", pkg) } catch (_: Throwable) { null }
        return r ?: "ERR"
    }

    fun isDisabled(pkg: String): Boolean {
        val st = Xposed.pkgState(pkg)?.toIntOrNull() ?: -1
        return st == 2 || st == 3
    }

    // ---- 冻结 / 解冻（v0.8，pm suspend/unsuspend） ----
    fun suspendApp(pkg: String): String {
        if (!canDisable(pkg)) return "protected"
        val r = try { Xposed.request(Prefs.appCtx, "suspend", pkg) } catch (_: Throwable) { null }
        return r ?: "ERR"
    }

    fun unsuspendApp(pkg: String): String {
        val r = try { Xposed.request(Prefs.appCtx, "unsuspend", pkg) } catch (_: Throwable) { null }
        return r ?: "ERR"
    }

    fun isSuspended(pkg: String): Boolean =
        (Xposed.dumpsys("package", pkg) ?: "").contains("suspended=true")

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
        return Xposed.launch(pkg) == "ok"
    }
}