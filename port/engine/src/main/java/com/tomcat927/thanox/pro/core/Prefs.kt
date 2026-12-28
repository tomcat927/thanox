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
    lateinit var appCtx: Context  // 供后台清理发通知等使用（init 时赋值）

    // keys
    const val KEY_RESTRICTED = "restricted_pkgs"      // 旧「压名单」键（仅用于迁移到白名单/任务清理）
    const val KEY_ALLOW = "allow_pkgs"                // 白名单：允许后台、免清理/免冻结
    const val KEY_TASK_CLEAN = "task_clean_pkgs"      // 任务清理：划卡后清理其后台
    const val KEY_BOOT_ALLOW = "boot_allow_pkgs"      // 后台启动：允许自启（设备未暴露 op，仅记录）
    const val KEY_SERVICE_ENABLED = "service_enabled"
    const val KEY_LOCK_ENABLED = "lockscreen_cleanup_enabled"
    const val KEY_LOCK_DELAY = "lockscreen_delay_min"
    const val KEY_SWIPE_ENABLED = "swipe_kill_enabled"
    const val KEY_SWIPE_SCOPE = "swipe_kill_scope"     // 划卡即停范围："watch"=仅任务清理名单(默认) / "global"=全部应用(白名单豁免)
    const val KEY_BOOT_REPLAY = "boot_replay_enabled"
    const val KEY_PROFILES = "profiles_json"
    const val KEY_STATS = "stats_json"
    const val KEY_ECO_SAVER = "eco_saver_enabled"   // 尽力省电：暂停运行记录
    const val KEY_APPSETS = "appsets_json"           // 应用集（分组）
    const val KEY_RULES = "profile_rules_json"       // 官方情景规则（RuleRecord.rawJson）
    const val KEY_RULE_VARS = "profile_rule_vars_json" // 官方规则全局变量
    const val KEY_APPLOCK_PIN = "applock_pin"        // 应用锁 PIN（默认 1234）
    const val KEY_APPLOCK_LOCAL = "applock_local"    // 应用锁本地名单（供前台服务判断）
    const val KEY_APPLOCK_RELOCK_SCREEN = "applock_relock_screen"   // 锁屏后重新验证（默认开）
    const val KEY_APPLOCK_RELOCK_TASK = "applock_relock_task"       // 任务移除重新验证（默认开）
    const val KEY_APPLOCK_RELOCK_SWITCH = "applock_relock_switch"   // 应用切换重新验证（默认开）
    const val KEY_APPLOCK_VERIFY_MODE = "applock_verify_mode"       // 验证方式："pin"(默认) / "system"(跟随系统锁屏)
    const val KEY_LOGGER = "logger_pkgs"            // 记录器：记录这些应用的前台活动
    const val KEY_WECHAT_LOG = "wechat_notif_log"    // 微信代收：监听到的通知记录
    const val KEY_FREEZE = "freeze_pkgs"             // 冻结名单（智能冻结列表回显）
    const val KEY_RECENT_EXCLUDE = "recent_exclude_pkgs"  // 最近任务排除名单
    const val KEY_FREEZE_WARN_ACK = "freeze_warn_ack"  // 智能冻结：持久化警告是否已确认（首次进入提示一次）
    const val KEY_FREEZE_METHOD = "freeze_method"      // 冻结方式："suspend"(默认) / "disable"
    const val KEY_FREEZE_TIP = "freeze_tip_enabled"    // 冻结/解冻时显示提示（默认开）
    const val KEY_FREEZE_BOOST = "freeze_on_one_key_boost" // 一键加速时同时冻结冻名单（官方 OneKeyBoostSettings）
    const val KEY_FREEZE_SCREEN_OFF = "freeze_on_screen_off" // 锁屏后整理（灭屏后冻结冻名单）
    const val KEY_FREEZE_SCREEN_OFF_DELAY = "freeze_screen_off_delay_min" // 锁屏后整理延时（分钟）
    const val KEY_FREEZE_TASK_REMOVED = "freeze_on_task_removed" // 划卡冻结（从最近任务移除时冻结）
    const val KEY_SCENES_MASTER = "scenes_master_enabled"  // 情景模式总开关
    const val KEY_UPDATE_MANIFEST = "update_manifest_url"
    const val KEY_GLOBAL_WHITELIST = "global_whitelist_enabled"  // 全局白名单（危险设置项，默认开）
    const val KEY_RUN_KEEP_FG = "run_keep_fg"          // 后台运行策略：不清理前台应用（默认开）
    const val KEY_RUN_KEEP_NOTIF = "run_keep_notif"    // 后台运行策略：不清理有通知应用
    const val KEY_RUN_KEEP_RECENT = "run_keep_recent"  // 后台运行策略：不清理最近任务里的应用
    const val KEY_RUN_SHOW_NOTIF = "run_show_notif"    // 后台运行策略：清理时显示通知
    const val KEY_RUN_KEEP_AUDIO = "run_keep_audio"    // 后台运行策略：不清理正在播放音频的应用
    const val KEY_PROTECT = "protect_pkgs"             // 后台保护名单（清理/锁屏时保留）
    const val KEY_LOCK_KILL_PKGS = "lock_kill_pkgs"    // 锁屏后停止名单（秒级 force-stop）
    const val KEY_LOCK_KILL_ENABLED = "lock_kill_enabled" // 锁屏后停止指定名单开关
    const val KEY_LOCK_KILL_DELAY_SEC = "lock_kill_delay_sec" // 锁屏后停止延时(秒)
    const val KEY_OPENAPP_ASK = "openapp_ask"          // 打开其他应用：询问名单（跨应用启动控制，默认允许）
    const val KEY_SMART_STANDBY_ENABLED = "smart_standby_enabled"           // 乖巧模式总开关
    const val KEY_SMART_STANDBY_PKGS = "smart_standby_pkgs"                 // 乖巧模式名单
    const val KEY_SMART_STANDBY_STOP_SERVICE = "smart_standby_stop_service" // 乖巧模式：停止服务
    const val KEY_SMART_STANDBY_UNBIND_SERVICE = "smart_standby_unbind_service" // 乖巧模式：解绑服务
    const val KEY_SMART_STANDBY_INACTIVE = "smart_standby_inactive"         // 乖巧模式：休眠应用（standby restricted）
    const val KEY_SMART_STANDBY_BLOCK_BG_START = "smart_standby_block_bg_service_start" // 乖巧模式：阻止后台服务重启
    const val KEY_SMART_STANDBY_BYPASS_NOTIF = "smart_standby_bypass_notification"      // 乖巧模式：跳过有通知的
    const val KEY_SMART_STANDBY_BYPASS_WINDOW = "smart_standby_bypass_visible_windows"  // 乖巧模式：跳过有可见窗口的
    const val KEY_RECENT_BLUR_ENABLED = "recent_task_blur_enabled"           // 任务模糊总开关
    const val KEY_RECENT_BLUR_PKGS = "recent_task_blur_pkgs"                 // 任务模糊名单
    const val KEY_RECENT_BLUR_MODE = "recent_task_blur_mode"                 // 任务模糊模式：1=BLUR 2=MASK
    const val KEY_AUTO_CONFIG = "auto_config_enabled"        // 策略：启用自动配置（新装 App 套用模板）
    const val KEY_TEMPLATE_NOTIFY = "template_notify_enabled" // 策略：自动配置模板后显示通知
    const val KEY_TEMPLATE = "template_policy"                // 策略：模板策略(逗号分隔 allow_bg/task_clean/freeze/bgrestrict)

    fun init(ctx: Context) {
        if (!::sp.isInitialized) {
            appCtx = ctx.applicationContext
            sp = ctx.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)
            // 迁移旧「压名单」→ 任务清理名单（保持既有数据意图）
            if (!sp.contains(KEY_TASK_CLEAN) && sp.contains(KEY_RESTRICTED)) {
                val old = sp.getStringSet(KEY_RESTRICTED, emptySet()) ?: emptySet()
                if (old.isNotEmpty()) sp.edit().putStringSet(KEY_TASK_CLEAN, old.toHashSet()).apply()
            }
        }
    }

    fun getStr(key: String, def: String = ""): String = sp.getString(key, def) ?: def
    fun putStr(key: String, v: String) { sp.edit().putString(key, v).apply() }

    fun getBool(key: String, def: Boolean = false): Boolean = sp.getBoolean(key, def)
    fun putBool(key: String, v: Boolean) { sp.edit().putBoolean(key, v).apply() }

    fun getInt(key: String, def: Int = 0): Int = sp.getInt(key, def)
    fun putInt(key: String, v: Int) { sp.edit().putInt(key, v).apply() }

    /** 白名单（可变副本）：允许后台运行、清理/冻结时豁免。 */
    fun allow(): MutableSet<String> =
        (sp.getStringSet(KEY_ALLOW, emptySet()) ?: emptySet()).toMutableSet()

    fun setAllow(s: Set<String>) {
        sp.edit().putStringSet(KEY_ALLOW, s.toHashSet()).apply()
    }

    /** 任务清理名单（可变副本）：划卡后清理其后台。 */
    fun taskClean(): MutableSet<String> =
        (sp.getStringSet(KEY_TASK_CLEAN, emptySet()) ?: emptySet()).toMutableSet()

    fun setTaskClean(s: Set<String>) {
        sp.edit().putStringSet(KEY_TASK_CLEAN, s.toHashSet()).apply()
    }

    /** 清除所有应用锁的"免锁宽限"时间戳（锁屏后重新验证）。 */
    fun clearApplockUnlocks() {
        val e = sp.edit()
        for (k in sp.all.keys) {
            // 损坏的 prefs XML 会产生 null key；跳过并交给 remove 清理。
            if (k != null && k.startsWith("applock_unlock_")) e.remove(k)
        }
        e.apply()
    }

    /** 清除某应用的免锁宽限时间戳（任务移除/应用切换重新验证）。 */
    fun clearApplockUnlock(pkg: String) { sp.edit().remove("applock_unlock_$pkg").apply() }

    /** 策略模板策略集合（allow_bg/task_clean/freeze/bgrestrict）。 */
    fun templateFlags(): Set<String> =
        getStr(KEY_TEMPLATE, "").split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()

    fun setTemplateFlags(s: Set<String>) { putStr(KEY_TEMPLATE, s.joinToString(",")) }

    /** 乖巧模式名单。 */
    fun smartStandby(): MutableSet<String> =
        (sp.getStringSet(KEY_SMART_STANDBY_PKGS, emptySet()) ?: emptySet()).toMutableSet()

    fun setSmartStandby(s: Set<String>) {
        sp.edit().putStringSet(KEY_SMART_STANDBY_PKGS, s.toHashSet()).apply()
    }

    /** 任务模糊名单。 */
    fun recentBlur(): MutableSet<String> =
        (sp.getStringSet(KEY_RECENT_BLUR_PKGS, emptySet()) ?: emptySet()).toMutableSet()

    fun setRecentBlur(s: Set<String>) {
        sp.edit().putStringSet(KEY_RECENT_BLUR_PKGS, s.toHashSet()).apply()
    }

    /** 后台启动允许名单（可变副本）：仅记录，设备未暴露自启 op。 */
    fun bootAllow(): MutableSet<String> =
        (sp.getStringSet(KEY_BOOT_ALLOW, emptySet()) ?: emptySet()).toMutableSet()

    /** 最近任务排除名单（本版用于最近任务页过滤；系统 Recents 需额外 hook）。 */
    fun recentExcludes(): MutableSet<String> =
        (sp.getStringSet(KEY_RECENT_EXCLUDE, emptySet()) ?: emptySet()).toMutableSet()

    fun setRecentExcludes(s: Set<String>) {
        sp.edit().putStringSet(KEY_RECENT_EXCLUDE, s.toHashSet()).apply()
    }

    fun setBootAllow(s: Set<String>) {
        sp.edit().putStringSet(KEY_BOOT_ALLOW, s.toHashSet()).apply()
    }

    /** 锁屏后停止名单（可变副本）：息屏 N 秒后 force-stop 这些应用。 */
    fun lockKill(): MutableSet<String> =
        (sp.getStringSet(KEY_LOCK_KILL_PKGS, emptySet()) ?: emptySet()).toMutableSet()

    fun setLockKill(s: Set<String>) { sp.edit().putStringSet(KEY_LOCK_KILL_PKGS, s.toHashSet()).apply() }

    /** 记录器名单（可变副本）：记录这些应用的前台活动。 */
    fun logger(): MutableSet<String> =
        (sp.getStringSet(KEY_LOGGER, emptySet()) ?: emptySet()).toMutableSet()

    fun setLogger(s: Set<String>) { sp.edit().putStringSet(KEY_LOGGER, s.toHashSet()).apply() }

    /** 应用锁本地名单（可变副本）。 */
    fun applockLocal(): MutableSet<String> =
        (sp.getStringSet(KEY_APPLOCK_LOCAL, emptySet()) ?: emptySet()).toMutableSet()

    fun setApplockLocal(s: Set<String>) {
        sp.edit().putStringSet(KEY_APPLOCK_LOCAL, s.toHashSet()).apply()
    }

    /** 冻结名单（可变副本）：智能冻结列表回显。 */
    fun freeze(): MutableSet<String> =
        (sp.getStringSet(KEY_FREEZE, emptySet()) ?: emptySet()).toMutableSet()

    fun setFreeze(s: Set<String>) {
        sp.edit().putStringSet(KEY_FREEZE, s.toHashSet()).apply()
    }

    /** 后台保护名单（可变副本）：清理/锁屏时保留。 */
    fun protect(): MutableSet<String> =
        (sp.getStringSet(KEY_PROTECT, emptySet()) ?: emptySet()).toMutableSet()

    fun setProtect(s: Set<String>) {
        sp.edit().putStringSet(KEY_PROTECT, s.toHashSet()).apply()
    }

    /** 打开其他应用「询问」名单（可变副本）；其余默认允许。 */
    fun ask(): MutableSet<String> =
        (sp.getStringSet(KEY_OPENAPP_ASK, emptySet()) ?: emptySet()).toMutableSet()

    fun setAsk(s: Set<String>) {
        sp.edit().putStringSet(KEY_OPENAPP_ASK, s.toHashSet()).apply()
    }
}
