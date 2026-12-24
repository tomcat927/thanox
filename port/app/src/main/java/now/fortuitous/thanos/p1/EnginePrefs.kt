package now.fortuitous.thanos.p1

import android.content.Context
import android.net.Uri
import android.os.Bundle

/**
 * 通过引擎 `PrefsProvider`（authority `com.tomcat927.thanox.pro.prefs`）跨进程读写引擎
 * SharedPreferences 的名单与开关。用于官方 UI 壳里「存引擎 prefs、由 CleanupService 消费」
 * 的服务型名单（后台保护 resident / 任务清理 taskClean / 智能冻结 freeze 等）。
 *
 * 引擎 Provider 内做了调用方包名校验，这里只需正确传参。所有失败静默降级（不抛），
 * 避免影响列表渲染；失败时读空、写无效。
 */
object EnginePrefs {

    private const val AUTHORITY_SUFFIX = ".prefs"
    private fun uri(ctx: Context) = "content://${ctx.packageName}$AUTHORITY_SUFFIX/prefs"

    private fun call(ctx: Context, method: String, arg: String?): Bundle? = try {
        ctx.contentResolver.call(Uri.parse(uri(ctx)), method, arg, null)
    } catch (_: Throwable) {
        null
    }

    fun getList(ctx: Context, name: String): Set<String> {
        val v = call(ctx, "getlist", name)?.getString("value") ?: return emptySet()
        if (v.startsWith("ERR|")) return emptySet()
        return v.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    }

    fun setMembership(ctx: Context, name: String, pkg: String, present: Boolean) {
        if (present) call(ctx, "addlist", "$name|$pkg")
        else call(ctx, "dellist", "$name|$pkg")
    }

    fun getBool(ctx: Context, key: String, def: Boolean = false): Boolean =
        call(ctx, "getbool", key)?.getBoolean("value", def) ?: def

    fun putBool(ctx: Context, key: String, v: Boolean) {
        call(ctx, "setbool", "$key|${if (v) 1 else 0}")
    }
}
