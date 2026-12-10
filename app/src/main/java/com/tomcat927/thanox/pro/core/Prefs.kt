package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.SharedPreferences

/**
 * 全局配置/名单持久化（SharedPreferences）。
 * 所有入口（Application / Service / Receiver / Activity）都会先 init。
 */
object Prefs {
    private const val NAME = "thanox_prefs"
    private lateinit var sp: SharedPreferences

    // keys
    const val KEY_RESTRICTED = "restricted_pkgs"      // 压名单（含清理/重放/划卡监控来源）
    const val KEY_SERVICE_ENABLED = "service_enabled"
    const val KEY_LOCK_ENABLED = "lockscreen_cleanup_enabled"
    const val KEY_LOCK_DELAY = "lockscreen_delay_min"
    const val KEY_SWIPE_ENABLED = "swipe_kill_enabled"
    const val KEY_BOOT_REPLAY = "boot_replay_enabled"
    const val KEY_PROFILES = "profiles_json"
    const val KEY_STATS = "stats_json"
    const val KEY_ECO_SAVER = "eco_saver_enabled"   // 尽力省电：暂停运行记录
    const val KEY_UPDATE_MANIFEST = "update_manifest_url"

    fun init(ctx: Context) {
        if (!::sp.isInitialized) {
            sp = ctx.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        }
    }

    fun getStr(key: String, def: String = ""): String = sp.getString(key, def) ?: def
    fun putStr(key: String, v: String) { sp.edit().putString(key, v).apply() }

    fun getBool(key: String, def: Boolean = false): Boolean = sp.getBoolean(key, def)
    fun putBool(key: String, v: Boolean) { sp.edit().putBoolean(key, v).apply() }

    fun getInt(key: String, def: Int = 0): Int = sp.getInt(key, def)
    fun putInt(key: String, v: Int) { sp.edit().putInt(key, v).apply() }

    /** 压名单（可变副本）。 */
    fun restricted(): MutableSet<String> =
        (sp.getStringSet(KEY_RESTRICTED, emptySet()) ?: emptySet()).toMutableSet()

    fun setRestricted(s: Set<String>) {
        sp.edit().putStringSet(KEY_RESTRICTED, s.toHashSet()).apply()
    }
}
