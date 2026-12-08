package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

data class AppEntry(val pkg: String, val label: String, val system: Boolean)

/** 列表 + 批量 AppOps/待机桶 应用（root 执行）。 */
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

    /** 压：后台运行忽略 + 待机桶受限 + 立即强停。 */
    fun restrict(pkgs: List<String>): Int {
        var ok = 0
        for (p in pkgs) {
            Shell.runSu("cmd appops set $p RUN_IN_BACKGROUND ignore")
            Shell.runSu("cmd appops set $p RUN_ANY_IN_BACKGROUND ignore")
            Shell.runSu("am set-standby-bucket $p restricted")
            Shell.runSu("am force-stop $p")
            ok++
        }
        return ok
    }

    /** 放：恢复默认 + 待机桶 active。 */
    fun allow(pkgs: List<String>): Int {
        var ok = 0
        for (p in pkgs) {
            Shell.runSu("cmd appops set $p RUN_IN_BACKGROUND default")
            Shell.runSu("cmd appops set $p RUN_ANY_IN_BACKGROUND default")
            Shell.runSu("am set-standby-bucket $p active")
            ok++
        }
        return ok
    }

    /** 读回某 App 的后台/待机状态，用于校验。 */
    fun readState(pkg: String): String = Shell.runSu(
        "cmd appops get $pkg RUN_IN_BACKGROUND; am get-standby-bucket $pkg"
    )
}
