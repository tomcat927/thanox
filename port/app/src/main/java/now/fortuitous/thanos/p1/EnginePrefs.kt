package now.fortuitous.thanos.p1

import android.content.Context
import com.tomcat927.thanox.pro.core.Prefs

/**
 * 同进程读写引擎 `Prefs`（SharedPreferences `thanox_prefs`）的名单与开关。
 * 单 APK 合并（Phase 4.4）后官方 UI 与引擎同进程、同 applicationId，不再经
 * `PrefsProvider`（ContentProvider）跨进程桥，直接调用引擎 [Prefs]。
 *
 * 映射与旧 Provider 一致：逻辑名单名 → Prefs 集合；bool KV 按原始 key 读写。
 * 供官方 UI 里「存引擎 prefs、由 CleanupService 消费」的服务型名单
 * （后台保护 protect / 任务清理 taskClean / 智能冻结 freeze 等）。
 */
object EnginePrefs {

    private fun ensure(ctx: Context) {
        Prefs.init(ctx.applicationContext)
    }

    fun getList(ctx: Context, name: String): Set<String> {
        ensure(ctx)
        return when (name) {
            "allow" -> Prefs.allow().toSet()
            "taskClean" -> Prefs.taskClean().toSet()
            "freeze" -> Prefs.freeze().toSet()
            "protect" -> Prefs.protect().toSet()
            "bootAllow" -> Prefs.bootAllow().toSet()
            "lockKill" -> Prefs.lockKill().toSet()
            "logger" -> Prefs.logger().toSet()
            "applockLocal" -> Prefs.applockLocal().toSet()
            "recentExclude" -> Prefs.recentExcludes().toSet()
            "ask" -> Prefs.ask().toSet()
            "smartStandby" -> Prefs.smartStandby().toSet()
            "recentBlur" -> Prefs.recentBlur().toSet()
            else -> emptySet()
        }
    }

    fun setMembership(ctx: Context, name: String, pkg: String, present: Boolean) {
        ensure(ctx)
        when (name) {
            "allow" -> {
                val s = Prefs.allow()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setAllow(s)
            }
            "taskClean" -> {
                val s = Prefs.taskClean()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setTaskClean(s)
            }
            "freeze" -> {
                val s = Prefs.freeze()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setFreeze(s)
            }
            "protect" -> {
                val s = Prefs.protect()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setProtect(s)
            }
            "bootAllow" -> {
                val s = Prefs.bootAllow()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setBootAllow(s)
            }
            "lockKill" -> {
                val s = Prefs.lockKill()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setLockKill(s)
            }
            "logger" -> {
                val s = Prefs.logger()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setLogger(s)
            }
            "applockLocal" -> {
                val s = Prefs.applockLocal()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setApplockLocal(s)
            }
            "recentExclude" -> {
                val s = Prefs.recentExcludes()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setRecentExcludes(s)
            }
            "ask" -> {
                val s = Prefs.ask()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setAsk(s)
            }
            "smartStandby" -> {
                val s = Prefs.smartStandby()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setSmartStandby(s)
            }
            "recentBlur" -> {
                val s = Prefs.recentBlur()
                if (present) s.add(pkg) else s.remove(pkg)
                Prefs.setRecentBlur(s)
            }
        }
    }

    fun getBool(ctx: Context, key: String, def: Boolean = false): Boolean {
        ensure(ctx)
        return Prefs.getBool(key, def)
    }

    fun putBool(ctx: Context, key: String, v: Boolean) {
        ensure(ctx)
        Prefs.putBool(key, v)
    }

    fun getInt(ctx: Context, key: String, def: Int = 0): Int {
        ensure(ctx)
        return Prefs.getInt(key, def)
    }

    fun putInt(ctx: Context, key: String, v: Int) {
        ensure(ctx)
        Prefs.putInt(key, v)
    }
}
