package com.tomcat927.thanox.pro.core

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process

/**
 * 跨进程配置桥：供 port 官方 UI 壳（不同签名、不同包名）读写引擎 SharedPreferences 的
 * 名单与开关。运行在引擎 app 进程（`ThanoxApplication.onCreate` 已 `Prefs.init`）。
 *
 * 设计边界：
 *  - 只做「名单 get/add/del/set」「bool/str/int KV 读写」与「守护服务启停」，不含其他业务逻辑；
 *    `CleanupService` 行为不变（它照旧读 `Prefs`，只是名单被更新）。
 *  - 守护服务启停：退休引擎自带旧 UI 后，原 `AutomationScreen` 的 `ServiceControl.start/stop`
 *    入口消失，改由本 Provider 的 `service` op（arg=`start`/`stop`）暴露给 port 官方 UI 壳。
 *  - 之所以要单独进程内的 Provider，是因为引擎 hook（`XposedServer`）跑在 system_server，
 *    那里没有引擎 Application 上下文，无法直接访问 App 的 SharedPreferences。
 *
 * 安全：port 与引擎签名不同，无法使用签名级权限，故 `exported=true` 后在 `call()` 内按
 * callingUid → 包名校验，只放行本机受控包（port 壳 `github.tornaco.android.thanos*`）与自身。
 */
class PrefsProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (!isTrustedCaller()) return null
        val ctx = context ?: return null
        Prefs.init(ctx.applicationContext)
        val out = Bundle()
        try {
            when (method) {
                // ---- 名单 ----
                "getlist" -> out.putString("value", listGet(arg.orEmpty()).joinToString("\n"))
                "setlist" -> {
                    val (n, body) = split2(arg)
                    listSet(
                        n,
                        body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    )
                    out.putString("value", "ok")
                }
                "addlist" -> {
                    val (n, p) = split2(arg)
                    listSet(n, listGet(n) + p)
                    out.putString("value", "ok")
                }
                "dellist" -> {
                    val (n, p) = split2(arg)
                    listSet(n, listGet(n) - p)
                    out.putString("value", "ok")
                }
                // ---- 标量 KV（按原始 pref key 读写）----
                "getbool" -> out.putBoolean("value", Prefs.getBool(arg.orEmpty(), false))
                "setbool" -> {
                    val (k, v) = split2(arg)
                    Prefs.putBool(k, v == "1" || v.equals("true", ignoreCase = true))
                    out.putString("value", "ok")
                }
                "getstr" -> out.putString("value", Prefs.getStr(arg.orEmpty(), ""))
                "setstr" -> {
                    val (k, v) = split2(arg)
                    Prefs.putStr(k, v)
                    out.putString("value", "ok")
                }
                "getint" -> out.putInt("value", Prefs.getInt(arg.orEmpty(), 0))
                "setint" -> {
                    val (k, v) = split2(arg)
                    Prefs.putInt(k, v.toIntOrNull() ?: 0)
                    out.putString("value", "ok")
                }
                // ---- 守护服务启停（退休旧 UI 后由 port 经桥控制；复用 ServiceControl）----
                "service" -> {
                    when (arg.orEmpty()) {
                        "start" -> { ServiceControl.start(ctx); out.putString("value", "ok") }
                        "stop" -> { ServiceControl.stop(ctx); out.putString("value", "ok") }
                        else -> out.putString("value", "ERR|unknown service action $arg")
                    }
                }
                else -> out.putString("value", "ERR|unknown method $method")
            }
        } catch (t: Throwable) {
            out.putString("value", "ERR|${t.javaClass.simpleName}:${t.message}")
        }
        return out
    }

    private fun split2(arg: String?): Pair<String, String> {
        val s = arg.orEmpty()
        val i = s.indexOf('|')
        return if (i < 0) s to "" else s.substring(0, i) to s.substring(i + 1)
    }

    /** 逻辑名单名 → Prefs 集合（只读副本）。 */
    private fun listGet(name: String): Set<String> = when (name) {
        "allow" -> Prefs.allow()
        "taskClean" -> Prefs.taskClean()
        "freeze" -> Prefs.freeze()
        "protect" -> Prefs.protect()
        "bootAllow" -> Prefs.bootAllow()
        "lockKill" -> Prefs.lockKill()
        "logger" -> Prefs.logger()
        "applockLocal" -> Prefs.applockLocal()
        "recentExclude" -> Prefs.recentExcludes()
        "ask" -> Prefs.ask()
        else -> emptySet()
    }

    /** 逻辑名单名 → Prefs 集合写入。 */
    private fun listSet(name: String, s: Set<String>) {
        when (name) {
            "allow" -> Prefs.setAllow(s)
            "taskClean" -> Prefs.setTaskClean(s)
            "freeze" -> Prefs.setFreeze(s)
            "protect" -> Prefs.setProtect(s)
            "bootAllow" -> Prefs.setBootAllow(s)
            "lockKill" -> Prefs.setLockKill(s)
            "logger" -> Prefs.setLogger(s)
            "applockLocal" -> Prefs.setApplockLocal(s)
            "recentExclude" -> Prefs.setRecentExcludes(s)
            "ask" -> Prefs.setAsk(s)
        }
    }

    /** 仅放行自身与受控 port 壳；其余调用方一律拒绝。 */
    private fun isTrustedCaller(): Boolean {
        val uid = Binder.getCallingUid()
        val ctx = context ?: return false
        if (uid == Process.myUid()) return true
        val pkgs = try {
            ctx.packageManager.getPackagesForUid(uid)
        } catch (_: Throwable) {
            null
        } ?: return false
        return pkgs.any { p -> p == ctx.packageName || p.startsWith("github.tornaco.android.thanos") }
    }
}
