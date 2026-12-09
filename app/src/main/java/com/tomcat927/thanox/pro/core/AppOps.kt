package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo

data class AppEntry(val pkg: String, val label: String, val system: Boolean)

/**
 * 列表 + 批量/单个 AppOps 应用（后台运行、后台任意、唤醒锁、待机桶、强停）。
 * 执行后端：Shizuku 优先，su 兜底（见 Shell）。
 */
object AppOps {

    fun listLaunchable(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val ris = pm.queryIntentActivities(intent, 0)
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
        out.sortBy { it.label.lowercase() }
        return out
    }

    /** 压：后台运行忽略 + 后台任意忽略 + 唤醒锁忽略 + 待机桶受限 + 立即强停。 */
    fun restrict(pkgs: List<String>): Int {
        for (p in pkgs) {
            Shell.exec("cmd appops set $p RUN_IN_BACKGROUND ignore")
            Shell.exec("cmd appops set $p RUN_ANY_IN_BACKGROUND ignore")
            Shell.exec("cmd appops set $p WAKE_LOCK ignore")
            Shell.exec("am set-standby-bucket $p restricted")
            Shell.exec("am force-stop $p")
        }
        return pkgs.size
    }

    /** 放：恢复默认 + 唤醒锁允许 + 待机桶 active。 */
    fun allow(pkgs: List<String>): Int {
        for (p in pkgs) {
            Shell.exec("cmd appops set $p RUN_IN_BACKGROUND default")
            Shell.exec("cmd appops set $p RUN_ANY_IN_BACKGROUND default")
            Shell.exec("cmd appops set $p WAKE_LOCK allow")
            Shell.exec("am set-standby-bucket $p active")
        }
        return pkgs.size
    }

    fun forceStop(pkgs: List<String>): Int {
        for (p in pkgs) Shell.exec("am force-stop $p")
        return pkgs.size
    }

    /** 读回某 App 的后台/唤醒锁/待机状态，用于校验与详情页展示。 */
    fun readState(pkg: String): String = Shell.exec(
        "cmd appops get $pkg RUN_IN_BACKGROUND; " +
        "cmd appops get $pkg RUN_ANY_IN_BACKGROUND; " +
        "cmd appops get $pkg WAKE_LOCK; " +
        "am get-standby-bucket $pkg"
    )

    /** 打开该 App。 */
    fun launch(context: Context, pkg: String): Boolean {
        return try {
            val it = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(it)
            true
        } catch (t: Throwable) {
            false
        }
    }
}