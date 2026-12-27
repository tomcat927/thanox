/*
 * (C) Copyright 2022 Thanox
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package now.fortuitous.thanos.p1

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Binder
import android.os.IBinder
import android.os.SystemClock
import github.tornaco.android.thanos.BuildProp
import github.tornaco.android.thanos.core.IThanos
import github.tornaco.android.thanos.core.app.IActivityManager
import github.tornaco.android.thanos.core.app.RunningAppProcessInfoCompat
import github.tornaco.android.thanos.core.app.ThanosManagerNative
import github.tornaco.android.thanos.core.audio.IAudioManager
import github.tornaco.android.thanos.core.net.INetworkManager
import github.tornaco.android.thanos.core.net.TrafficStats
import github.tornaco.android.thanos.core.os.SwapInfo
import github.tornaco.android.thanos.core.pm.AppInfo
import github.tornaco.android.thanos.core.pm.IPkgManager
import github.tornaco.android.thanos.core.pm.PackageSet
import github.tornaco.android.thanos.core.pm.Pkg
import github.tornaco.android.thanos.core.pm.PREBUILT_PACKAGE_SET_ID_3RD
import github.tornaco.android.thanos.core.pm.PREBUILT_PACKAGE_SET_ID_ALL
import github.tornaco.android.thanos.core.pm.PREBUILT_PACKAGE_SET_ID_DISABLED
import github.tornaco.android.thanos.core.pm.PREBUILT_PACKAGE_SET_ID_SHORTCUT
import github.tornaco.android.thanos.core.pm.PREBUILT_PACKAGE_SET_ID_SYSTEM
import github.tornaco.android.thanos.core.pm.PREBUILT_PACKAGE_SET_ID_WHITELISTED
import github.tornaco.android.thanos.core.IPluginLogger
import github.tornaco.android.thanos.core.app.component.ComponentReplacement
import github.tornaco.android.thanos.core.app.activity.IActivityStackSupervisor
import github.tornaco.android.thanos.core.app.infinite.InfiniteZ
import github.tornaco.android.thanos.core.app.usage.IUsageStatsManager
import github.tornaco.android.thanos.core.backup.IBackupAgent
import github.tornaco.android.thanos.core.input.IInputManager
import github.tornaco.android.thanos.core.n.INotificationManager
import github.tornaco.android.thanos.core.n.NotificationRecord
import github.tornaco.android.thanos.core.ops.IOps
import github.tornaco.android.thanos.core.os.IServiceManager
import github.tornaco.android.thanos.core.power.IPowerManager
import github.tornaco.android.thanos.core.power.SeenWakeLock
import github.tornaco.android.thanos.core.power.WakeLockStats
import github.tornaco.android.thanos.core.pref.IPrefManager
import github.tornaco.android.thanos.core.profile.IProfileManager
import github.tornaco.android.thanos.core.profile.GlobalVar
import github.tornaco.android.thanos.core.profile.IRuleAddCallback
import github.tornaco.android.thanos.core.profile.IRuleCheckCallback
import github.tornaco.android.thanos.core.profile.RuleInfo
import github.tornaco.android.thanos.core.push.IPushManager
import github.tornaco.android.thanos.core.push.wechat.IPushDelegateManager
import github.tornaco.android.thanos.core.secure.IPrivacyManager
import github.tornaco.android.thanos.core.secure.ops.IAppOpsService
import github.tornaco.android.thanos.core.wm.IWindowManager
import com.tomcat927.thanox.pro.core.AppSet
import com.tomcat927.thanox.pro.core.AppSets
import com.tomcat927.thanox.pro.core.NotificationRecords
import com.tomcat927.thanox.pro.core.Prefs
import com.tomcat927.thanox.pro.core.ProfileRules as EngineProfileRules

/** 主用户 id（个人版设备单用户；P1 不做多用户区分）。 */
private const val CURRENT_USER_ID = 0

/**
 * P1 本地 IThanos 适配层：把官方 UI 壳对 `IThanos`/`IActivityManager`/`IPkgManager` 的调用，
 * 翻译成对已激活根模块 `XposedServer`（system_server 内）的 op 通道调用（[XposedClient]）。
 *
 * 背景：官方 UI 期待一个 `IThanos` backend。我们不去迁移整个引擎，而是用一个**同进程**的
 * `IThanos.Default` 子类充当 backend：进程/服务数据从 `proc` op 取，包列表从 `pkgmap` op 取，
 * 应用信息从 app 端 PackageManager 取；其余未覆写的方法由 `Default` 返回 no-op 值。
 *
 * 注入：必须在任何 `ThanosManager.from()` **之前**调用 [install]，否则 Singleton 可能先缓存到
 * fallback（虽 null 不粘滞，但优先注入更稳）。
 *
 * Modified by CoSpace on 2026-12-23（P1 移植新增，非上游代码）。
 */
class P1IThanosBridge private constructor(context: Context) : IThanos.Default() {

    private val appContext: Context = context.applicationContext

    /** 用一个活 Binder 满足 `ThanosManager.isServiceInstalled()` 的 asBinder()!=null&&isBinderAlive()。 */
    private val token: IBinder = Binder()

    private val activity = OurActivityManager(this)
    private val pkg = OurPkgManager(this)
    private val audio = OurAudioManager()
    private val network = OurNetworkManager()

    // 其余子管理器：官方 UI 各页会在不同位置访问，任一 getter 返回 null 都会触发 NPE
    // （例如设置页 SettingsViewModel 直接调用 powerManager.isPowerSaveModeEnabled()）。
    // 这里统一返回 Default 实例（no-op/默认值），先保证页面不崩；具体页面需要真实能力的
    // 方法再按页覆写对应子管理器。
    private val serviceManager = IServiceManager.Default()
    private val prefManager = IPrefManager.Default()
    private val activityStackSupervisor = OurActivityStackSupervisor()
    private val privacyManager = IPrivacyManager.Default()
    private val appOpsService = OurAppOpsService()
    private val pushManager = IPushManager.Default()
    private val notificationManager = OurNotificationManager()
    private val profileManager = OurProfileManager()
    private val backupAgent = IBackupAgent.Default()
    private val windowManager = IWindowManager.Default()
    private val powerManager = OurPowerManager()
    private val inputManager = IInputManager.Default()
    private val pluginLogger = IPluginLogger.Default()
    private val infiniteZ = InfiniteZ.Default()
    private val usageStatsManager = IUsageStatsManager.Default()
    private val pushDelegateManager = IPushDelegateManager.Default()
    private val opsManager = IOps.Default()

    // ---------------------------------------------------------------- IThanos

    override fun asBinder(): IBinder = token

    override fun whoAreYou(): String = "Thanox P1 bridge (port)"

    override fun getVersionName(): String = BuildProp.THANOS_VERSION_NAME

    override fun fingerPrint(): String = BuildProp.THANOS_BUILD_FINGERPRINT

    override fun hasFeature(feature: String?): Boolean = true

    override fun isLoggingEnabled(): Boolean = false

    override fun getPatchingSource(): MutableList<String> = ArrayList()

    override fun getActivityManager(): IActivityManager = activity

    override fun getPkgManager(): IPkgManager = pkg

    override fun getAudioManager(): IAudioManager = audio

    override fun getNetworkManager(): INetworkManager = network

    override fun getServiceManager(): IServiceManager = serviceManager

    override fun getPrefManager(): IPrefManager = prefManager

    override fun getActivityStackSupervisor(): IActivityStackSupervisor = activityStackSupervisor

    override fun getPrivacyManager(): IPrivacyManager = privacyManager

    override fun getAppOpsService(): IAppOpsService = appOpsService

    override fun getPushManager(): IPushManager = pushManager

    override fun getNotificationManager(): INotificationManager = notificationManager

    override fun getProfileManager(): IProfileManager = profileManager

    override fun getBackupAgent(): IBackupAgent = backupAgent

    override fun getWindowManager(): IWindowManager = windowManager

    override fun getPowerManager(): IPowerManager = powerManager

    override fun getInputManager(): IInputManager = inputManager

    override fun getPluginLogger(pluginAlias: String?): IPluginLogger = pluginLogger

    override fun getInfiniteZ(): InfiniteZ = infiniteZ

    override fun getUsageStatsManager(): IUsageStatsManager = usageStatsManager

    override fun getPushDelegateManager(): IPushDelegateManager = pushDelegateManager

    override fun getOpsManager(): IOps = opsManager

    // ------------------------------------------------------- 数据源（子管理器共用）

    @Volatile private var cachedSnapshot: ProcSnapshot? = null
    @Volatile private var snapshotAt: Long = 0L

    private val snapshotLock = Any()

    /** 取最近一次进程快照；TTL 800ms 内复用，避免一次加载里每个 pid 都发一次 proc。 */
    fun snapshot(): ProcSnapshot {
        val now = SystemClock.elapsedRealtime()
        cachedSnapshot?.let { if (now - snapshotAt < 800L) return it }
        synchronized(snapshotLock) {
            val again = SystemClock.elapsedRealtime()
            cachedSnapshot?.let { if (again - snapshotAt < 800L) return it }
            val s = buildSnapshot()
            cachedSnapshot = s
            snapshotAt = again
            return s
        }
    }

    private fun buildSnapshot(): ProcSnapshot {
        val processes = ArrayList<RunningAppProcessInfoCompat>()
        val pssByPid = HashMap<Int, Long>()
        val cpuByPid = HashMap<Int, Double>()
        val elapsedByPid = HashMap<Int, Long>()
        val services = ArrayList<ActivityManager.RunningServiceInfo>()

        val body = try {
            XposedClient.request("proc")
        } catch (_: Throwable) {
            null
        }
        if (body.isNullOrBlank() || body.startsWith("ERR")) {
            return ProcSnapshot(processes, pssByPid, cpuByPid, elapsedByPid, services)
        }
        for (line in body.lineSequence()) {
            try {
                if (line.startsWith("P|")) {
                    val t = line.split("|")
                    if (t.size < 10) continue
                    val pid = t[1].toIntOrNull() ?: continue
                    val uid = t[2].toIntOrNull() ?: 0
                    val elap = t[3].toLongOrNull() ?: 0L
                    val oom = t[4].toIntOrNull() ?: 0
                    val pss = t[5].toLongOrNull() ?: 0L
                    val ut = t[6].toLongOrNull() ?: 0L
                    val stt = t[7].toLongOrNull() ?: 0L
                    val pkgName = t[8].trim()
                    if (pkgName.isEmpty()) continue
                    val procName = t.getOrElse(9) { pkgName }.trim().ifEmpty { pkgName }

                    val info = RunningAppProcessInfoCompat()
                    info.pid = pid
                    info.uid = uid
                    info.processName = procName
                    info.pkgList = arrayOf(pkgName)
                    info.importance = importanceOf(oom)
                    processes.add(info)

                    pssByPid[pid] = pss
                    elapsedByPid[pid] = elap
                    // /proc stat 的 utime/stime 单位是 clock tick（HZ=100），elap 是秒。
                    val frac = if (elap > 0) (ut + stt).toDouble() / 100.0 / elap else 0.0
                    cpuByPid[pid] = frac.coerceIn(0.0, 1.0)
                } else if (line.startsWith("S|")) {
                    // S|uid|pid|pkg|process|class|foreground|started|elapsedSec
                    val t = line.split("|")
                    if (t.size < 9) continue
                    val uid = t[1].toIntOrNull() ?: 0
                    val pid = t[2].toIntOrNull() ?: 0
                    val svcPkg = t[3].trim()
                    val proc = t[4].trim()
                    val cls = t[5].trim()
                    val fg = t[6].trim() == "1"
                    val started = t[7].trim() == "1"
                    if (svcPkg.isEmpty() || cls.isEmpty()) continue
                    val rsi = ActivityManager.RunningServiceInfo()
                    rsi.pid = pid
                    rsi.uid = uid
                    rsi.process = proc
                    rsi.service = ComponentName(svcPkg, cls)
                    rsi.foreground = fg
                    rsi.started = started
                    services.add(rsi)
                }
            } catch (_: Throwable) {
                // 单行解析失败不影响整表
            }
        }
        return ProcSnapshot(processes, pssByPid, cpuByPid, elapsedByPid, services)
    }

    private fun importanceOf(oom: Int): Int =
        if (oom >= 900) ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED
        else ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND

    // ---------------------------------------------------------- 包列表（pkgmap op）

    @Volatile private var cachedThird: List<String>? = null
    @Volatile private var thirdAt: Long = 0L
    @Volatile private var cachedAll: List<String>? = null
    @Volatile private var allAt: Long = 0L
    private val pkgLock = Any()

    /** kind = "third" | "all"。列表由 system_server 侧枚举（绕开部分 ROM 的应用层列举限制）。 */
    fun pkgNames(kind: String): List<String> {
        val now = SystemClock.elapsedRealtime()
        if (kind == "third") {
            cachedThird?.let { if (now - thirdAt < 15_000L) return it }
            synchronized(pkgLock) {
                cachedThird?.let { if (SystemClock.elapsedRealtime() - thirdAt < 15_000L) return it }
                val r = parsePkgList(XposedClient.request("pkgmap", "third"))
                cachedThird = r
                thirdAt = SystemClock.elapsedRealtime()
                return r
            }
        }
        cachedAll?.let { if (now - allAt < 15_000L) return it }
        synchronized(pkgLock) {
            cachedAll?.let { if (SystemClock.elapsedRealtime() - allAt < 15_000L) return it }
            val r = parsePkgList(XposedClient.request("pkgmap", "all"))
            cachedAll = r
            allAt = SystemClock.elapsedRealtime()
            return r
        }
    }

    private fun parsePkgList(s: String?): List<String> =
        if (s.isNullOrBlank() || s.startsWith("ERR")) emptyList()
        else s.lineSequence().map { it.substringAfterLast(' ').trim() }
            .filter { it.isNotEmpty() }.distinct().toList()

    // ---------------------------------------------------------- 应用信息（app 端 PM）

    fun appInfoOf(pkgName: String, userId: Int): AppInfo? {
        if (pkgName.isBlank()) return null
        return try {
            val pm = appContext.packageManager
            val ai = pm.getApplicationInfo(pkgName, 0)
            val label = try {
                pm.getApplicationLabel(ai).toString()
            } catch (_: Throwable) {
                pkgName
            }
            val info = AppInfo()
            info.pkgName = pkgName
            info.appLabel = label
            info.uid = ai.uid
            info.userId = if (userId >= 0) userId else ai.uid / 100000
            // 首页按 `flags == AppInfo.FLAGS_USER` 精确过滤运行中用户应用，
            // 故这里必须写入 Thanox 自有 flags（而非 android ApplicationInfo.flags）。
            val isSystem =
                (ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            info.flags = if (isSystem) AppInfo.FLAGS_SYSTEM else AppInfo.FLAGS_USER
            try {
                val pi = pm.getPackageInfo(pkgName, 0)
                info.versionCode = pi.versionCode
                info.versionName = pi.versionName
            } catch (_: Throwable) {
            }
            info
        } catch (_: Throwable) {
            // 未安装/受限：返回带包名的最小对象，避免进程页丢行。
            try {
                AppInfo.unknown(pkgName)
            } catch (_: Throwable) {
                null
            }
        }
    }

    /** 供子管理器取应用 Context（内存 / 系统服务查询）。 */
    fun context(): Context = appContext

    // ---------------------------------------------------------------- 安装

    companion object {
        @Volatile private var installed = false

        /** 幂等安装：把本地 bridge 注入 ThanosManagerNative（须早于首次 ThanosManager.from()）。 */
        fun install(context: Context) {
            if (installed) return
            synchronized(this) {
                if (installed) return
                try {
                    ThanosManagerNative.setLocalService(P1IThanosBridge(context))
                    installed = true
                } catch (_: Throwable) {
                }
            }
        }
    }
}

/** 一次 proc 解析结果。 */
class ProcSnapshot(
    val processes: MutableList<RunningAppProcessInfoCompat>,
    val pssByPid: Map<Int, Long>,
    val cpuByPid: Map<Int, Double>,
    val elapsedByPid: Map<Int, Long>,
    val services: MutableList<ActivityManager.RunningServiceInfo>,
)

/** IActivityManager 适配：只覆写进程管理页实际用到的方法。 */
class OurActivityManager(private val b: P1IThanosBridge) : IActivityManager.Default() {

    override fun getRunningAppProcessLegacy(): MutableList<RunningAppProcessInfoCompat> =
        ArrayList(b.snapshot().processes)

    override fun getRunningServiceLegacy(max: Int): MutableList<ActivityManager.RunningServiceInfo> =
        ArrayList(b.snapshot().services)

    override fun getProcessPss(pids: IntArray): LongArray {
        val s = b.snapshot()
        return LongArray(pids.size) { i -> s.pssByPid[pids[i]] ?: 0L }
    }

    override fun getProcessStartTime(pid: Int): Long {
        val elap = b.snapshot().elapsedByPid[pid] ?: 0L
        return if (elap > 0) SystemClock.elapsedRealtime() - elap * 1000L else 0L
    }

    override fun updateProcessCpuUsageStats() {
        // 无需采样：queryCpuUsageRatio 直接基于 proc 快照的 utime/stime 估算。
    }

    override fun queryCpuUsageRatio(pids: LongArray, update: Boolean): Float {
        if (pids.isEmpty()) return 0f
        val cpu = b.snapshot().cpuByPid
        var sum = 0.0
        var n = 0
        for (p in pids) {
            cpu[p.toInt()]?.let { sum += it; n++ }
        }
        return if (n > 0) (sum / n).toFloat() else 0f
    }

    override fun getRunningAppPackages(): MutableList<Pkg> =
        b.snapshot().processes.map {
            Pkg.from(it.pkgList?.firstOrNull() ?: it.processName, it.uid)
        }.distinct().toMutableList()

    override fun isPackageRunning(pkg: Pkg?): Boolean {
        val name = pkg?.pkgName ?: return false
        return b.snapshot().processes.any { it.pkgList?.contains(name) == true }
    }

    override fun isPackageIdle(pkg: Pkg?): Boolean = false

    /**
     * 最近使用：引擎暂无独立 recent 读取 op（RecentTasks 只在 system_server 侧过滤/记录）。
     * 用当前运行进程按「已运行时长升序」近似——elapsed 越小=最近启动，故最近使用的在前。
     * 仅作占位避免列表落在 Dummy；后续如加引擎 recent op 再替换为真实 recency。
     */
    override fun getLastRecentUsedPackages(count: Int): MutableList<Pkg> {
        val s = b.snapshot()
        return s.processes
            .sortedBy { s.elapsedByPid[it.pid] ?: Long.MAX_VALUE }
            .mapNotNull {
                it.pkgList?.firstOrNull()?.takeIf { p -> p.isNotEmpty() }
                    ?.let { p -> Pkg(p, it.uid) }
            }
            .distinctBy { it.pkgName }
            .take(count.coerceAtLeast(0))
            .toMutableList()
    }

    override fun forceStopPackage(pkg: Pkg?, reason: String?) {
        val name = pkg?.pkgName ?: return
        try {
            XposedClient.request("forcestop", name)
        } catch (_: Throwable) {
        }
    }

    // ------------- 文件型功能写回（后台运行限制 / 后台启动） -------------
    // 引擎 hook 仅从 /data/system/thanox_x/{bg_restrict, autostart_block, applock_block, exempt_pkgs}
    // 读取并强制（HookEntry.readPkgs）。故 bg_restrict / autostart_block 的 per-app 勾选可在此真实写回。
    // 注意：任务清理/冻结/白名单/后台保护名单在核心 app 的 SharedPreferences、由其自身服务执行，
    // port 无法直接写，需引擎新增 op 或跨进程 prefs（后续）。

    @Volatile private var bgCache: Pair<Long, Set<String>>? = null
    @Volatile private var startCache: Pair<Long, Set<String>>? = null

    private fun readSetFile(name: String): Set<String> {
        val path = "/data/system/thanox_x/$name"
        val body = try {
            XposedClient.request("fileread", path)
        } catch (_: Throwable) {
            null
        } ?: return emptySet()
        return body.lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("(") }.toSet()
    }

    private fun setMembership(name: String, pkg: String, present: Boolean) {
        val path = "/data/system/thanox_x/$name"
        try {
            if (present) {
                XposedClient.request("fileappend", "$path|$pkg")
            } else {
                val cur = readSetFile(name)
                if (cur.contains(pkg)) {
                    val next = cur.toMutableSet().apply { remove(pkg) }
                    XposedClient.request("filewrite", "$path|${next.joinToString("\n")}")
                }
            }
        } catch (_: Throwable) {
        }
    }

    /** 后台运行：true=该应用进 bg_restrict（锁屏/一键加速时不保留；不拦截后台启动）。 */
    override fun setPkgBgRestrictEnabled(pkg: Pkg?, enable: Boolean) {
        val name = pkg?.pkgName ?: return
        setMembership("bg_restrict", name, enable)
        bgCache = null
    }

    override fun isPkgBgRestricted(pkg: Pkg?): Boolean {
        val name = pkg?.pkgName ?: return false
        val now = System.currentTimeMillis()
        val c = bgCache
        val s = if (c != null && now - c.first < 3000L) c.second
        else readSetFile("bg_restrict").also { bgCache = now to it }
        return s.contains(name)
    }

    /** 后台启动：true=该应用进 autostart_block（禁止自启/关联启动）。 */
    override fun setPkgStartBlockEnabled(pkg: Pkg?, enable: Boolean) {
        val name = pkg?.pkgName ?: return
        setMembership("autostart_block", name, enable)
        startCache = null
    }

    override fun isPkgStartBlocking(pkg: Pkg?): Boolean {
        val name = pkg?.pkgName ?: return false
        val now = System.currentTimeMillis()
        val c = startCache
        val s = if (c != null && now - c.first < 3000L) c.second
        else readSetFile("autostart_block").also { startCache = now to it }
        return s.contains(name)
    }

    // ------------- 全局主开关（后台运行限制 / 后台启动） -------------
    // 引擎 HookEntry 新增全局门控：存在哨兵文件 /data/system/thanox_x/<name>（内容 "1"）即整体停用
    // 该功能（即便 per-app 名单仍列着该应用也不强制）；哨兵不存在=默认启用（向后兼容）。
    // 因此全局开关与逐应用名单解耦：关全局=整体放行（官方语义），名单保留、重开即恢复强制。
    private fun globalOff(name: String): Boolean = try {
        XposedClient.request("fileread", "/data/system/thanox_x/$name").orEmpty().trim() == "1"
    } catch (_: Throwable) {
        false
    }

    private fun setGlobalOff(name: String, off: Boolean) {
        val path = "/data/system/thanox_x/$name"
        try {
            if (off) XposedClient.request("filewrite", "$path|1")
            else XposedClient.request("filedel", path)
        } catch (_: Throwable) {
        }
    }

    override fun isBgRestrictEnabled(): Boolean = !globalOff("bg_restrict_off")

    override fun setBgRestrictEnabled(enable: Boolean) {
        setGlobalOff("bg_restrict_off", !enable)
    }

    override fun isStartBlockEnabled(): Boolean = !globalOff("autostart_block_off")

    override fun setStartBlockEnabled(enable: Boolean) {
        setGlobalOff("autostart_block_off", !enable)
    }

    // ------------- prefs 名单（同进程直连引擎 Prefs） -------------
    // 这些名单存引擎 Prefs（SharedPreferences `thanox_prefs`）、由 CleanupService 消费；
    // Phase 4.4 去掉 PrefsProvider 后面板同进程直接调用 EnginePrefs → Prefs。映射：
    // resident ↔ allow；cleanTask ↔ taskClean 名单 + swipe_kill_enabled（划卡清理总开关）。
    // 读均带 3s 缓存，减少列表逐应用调用 isPkg* 时的反复读取。
    @Volatile private var residentCache: Pair<Long, Set<String>>? = null
    @Volatile private var taskCleanCache: Pair<Long, Set<String>>? = null

    override fun isPkgResident(pkg: Pkg?): Boolean {
        val name = pkg?.pkgName ?: return false
        val now = System.currentTimeMillis()
        val c = residentCache
        val s = if (c != null && now - c.first < 3000L) c.second
        else EnginePrefs.getList(b.context(), "allow").also { residentCache = now to it }
        return s.contains(name)
    }

    override fun setPkgResident(pkg: Pkg?, resident: Boolean) {
        val name = pkg?.pkgName ?: return
        EnginePrefs.setMembership(b.context(), "allow", name, resident)
        residentCache = null
    }

    // ------------- 后台运行设置（BgRestrictSettingsFragment 消费的 AIDL 方法） -------------
    // 官方 UI 设置页经 AIDL 读写引擎 Prefs；此前未接线（Default 桩），开关点了不保存。
    // 与 CleanupService/Rules 判定同源：直接读写引擎 Prefs 键。

    override fun isBgTaskCleanUpSkipForegroundEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_RUN_KEEP_FG, true)

    override fun setBgTaskCleanUpSkipForegroundEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_RUN_KEEP_FG, enable)
    }

    override fun isBgTaskCleanUpSkipAudioFocusedAppEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_RUN_KEEP_AUDIO, false)

    override fun setBgTaskCleanUpSkipAudioFocusedAppEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_RUN_KEEP_AUDIO, enable)
    }

    override fun isBgTaskCleanUpSkipWhichHasNotificationEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_RUN_KEEP_NOTIF, false)

    override fun setBgTaskCleanUpSkipWhichHasNotificationEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_RUN_KEEP_NOTIF, enable)
    }

    override fun isBgTaskCleanUpSkipWhenHasRecentTaskEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_RUN_KEEP_RECENT, false)

    override fun setBgTaskCleanUpSkipWhenHasRecentTaskEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_RUN_KEEP_RECENT, enable)
    }

    override fun isBgRestrictNotificationEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_RUN_SHOW_NOTIF, false)

    override fun setBgRestrictNotificationEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_RUN_SHOW_NOTIF, enable)
    }

    override fun getBgTaskCleanUpDelayTimeMills(): Long =
        EnginePrefs.getInt(b.context(), Prefs.KEY_LOCK_DELAY, 5) * 60000L

    override fun setBgTaskCleanUpDelayTimeMills(delayMills: Long) {
        val minutes = (delayMills / 60000L).toInt().coerceIn(1, 120)
        EnginePrefs.putInt(b.context(), Prefs.KEY_LOCK_DELAY, minutes)
    }

    // ------------- 乖巧模式（SmartStandbySettingsFragment 消费） -------------
    // 设置 + 按应用名单全部经引擎 Prefs 持久化；引擎侧后续消费（stop service / standby restricted）。

    @Volatile private var smartStandbyCache: Pair<Long, Set<String>>? = null

    override fun isSmartStandByEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_SMART_STANDBY_ENABLED, false)

    override fun setSmartStandByEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_SMART_STANDBY_ENABLED, enable)
    }

    override fun isPkgSmartStandByEnabled(pkg: Pkg?): Boolean {
        val name = pkg?.pkgName ?: return false
        val now = System.currentTimeMillis()
        val c = smartStandbyCache
        val s = if (c != null && now - c.first < 3000L) c.second
        else EnginePrefs.getList(b.context(), "smartStandby").also { smartStandbyCache = now to it }
        return s.contains(name)
    }

    override fun setPkgSmartStandByEnabled(pkg: Pkg?, enable: Boolean) {
        val name = pkg?.pkgName ?: return
        EnginePrefs.setMembership(b.context(), "smartStandby", name, enable)
        smartStandbyCache = null
    }

    override fun isSmartStandByStopServiceEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_SMART_STANDBY_STOP_SERVICE, true)

    override fun setSmartStandByStopServiceEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_SMART_STANDBY_STOP_SERVICE, enable)
    }

    override fun isSmartStandByUnbindServiceEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_SMART_STANDBY_UNBIND_SERVICE, false)

    override fun setSmartStandByUnbindServiceEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_SMART_STANDBY_UNBIND_SERVICE, enable)
    }

    override fun isSmartStandByInactiveEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_SMART_STANDBY_INACTIVE, true)

    override fun setSmartStandByInactiveEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_SMART_STANDBY_INACTIVE, enable)
    }

    override fun isSmartStandByBlockBgServiceStartEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_SMART_STANDBY_BLOCK_BG_START, false)

    override fun setSmartStandByBlockBgServiceStartEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_SMART_STANDBY_BLOCK_BG_START, enable)
    }

    override fun isSmartStandByByPassIfHasNotificationEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_SMART_STANDBY_BYPASS_NOTIF, true)

    override fun setSmartStandByByPassIfHasNotificationEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_SMART_STANDBY_BYPASS_NOTIF, enable)
    }

    override fun isSmartStandByByPassIfHasVisibleWindows(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_SMART_STANDBY_BYPASS_WINDOW, true)

    override fun setSmartStandByByPassIfHasVisibleWindowsEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_SMART_STANDBY_BYPASS_WINDOW, enable)
    }

    // ------------- 任务模糊（RecentTaskBlurSettingsFragment + AioAppListActivity 消费） -------------

    @Volatile private var recentBlurCache: Pair<Long, Set<String>>? = null

    override fun isRecentTaskBlurEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_RECENT_BLUR_ENABLED, false)

    override fun setRecentTaskBlurEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_RECENT_BLUR_ENABLED, enable)
    }

    override fun isPkgRecentTaskBlurEnabled(pkg: Pkg?): Boolean {
        val name = pkg?.pkgName ?: return false
        val now = System.currentTimeMillis()
        val c = recentBlurCache
        val s = if (c != null && now - c.first < 3000L) c.second
        else EnginePrefs.getList(b.context(), "recentBlur").also { recentBlurCache = now to it }
        return s.contains(name)
    }

    override fun setPkgRecentTaskBlurEnabled(pkg: Pkg?, enable: Boolean) {
        val name = pkg?.pkgName ?: return
        EnginePrefs.setMembership(b.context(), "recentBlur", name, enable)
        recentBlurCache = null
    }

    override fun getPkgRecentTaskBlurMode(pkg: Pkg?): Int =
        EnginePrefs.getInt(b.context(), Prefs.KEY_RECENT_BLUR_MODE, 1)

    override fun setPkgRecentTaskBlurMode(pkg: Pkg?, mode: Int) {
        EnginePrefs.putInt(b.context(), Prefs.KEY_RECENT_BLUR_MODE, mode)
    }

    override fun isCleanUpOnTaskRemovalEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), "swipe_kill_enabled", false)

    override fun setCleanUpOnTaskRemovalEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), "swipe_kill_enabled", enable)
    }

    override fun isPkgCleanUpOnTaskRemovalEnabled(pkg: Pkg?): Boolean {
        val name = pkg?.pkgName ?: return false
        val now = System.currentTimeMillis()
        val c = taskCleanCache
        val s = if (c != null && now - c.first < 3000L) c.second
        else EnginePrefs.getList(b.context(), "taskClean").also { taskCleanCache = now to it }
        return s.contains(name)
    }

    override fun setPkgCleanUpOnTaskRemovalEnabled(pkg: Pkg?, enable: Boolean) {
        val name = pkg?.pkgName ?: return
        EnginePrefs.setMembership(b.context(), "taskClean", name, enable)
        taskCleanCache = null
    }

    // ------------- 首页状态头：运行应用数 / 内存 / Swap / 总 CPU -------------
    // 数据源均为 app 侧可读（/proc/meminfo、/proc/stat、ActivityManager.getMemoryInfo），
    // 无需新增引擎 op；getStatusHeaderInfo 在 Dispatchers.IO 调用，~120ms 采样可接受。

    override fun getRunningAppsCount(): Int =
        b.snapshot().processes.mapNotNull { it.pkgList?.firstOrNull() }
            .filter { it.isNotEmpty() }.distinct().size

    override fun getMemoryInfo(): ActivityManager.MemoryInfo {
        val mi = ActivityManager.MemoryInfo()
        try {
            val am = b.context().getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.getMemoryInfo(mi)
        } catch (_: Throwable) {
        }
        return mi
    }

    override fun getSwapInfo(): SwapInfo =
        SwapInfo(meminfoKb("SwapTotal") * 1024L, meminfoKb("SwapFree") * 1024L)

    override fun getTotalCpuPercent(update: Boolean): Float {
        val a = statCpu()
        try {
            Thread.sleep(120L)
        } catch (_: Throwable) {
        }
        val c = statCpu()
        val dTotal = c[0] - a[0]
        val dIdle = c[1] - a[1]
        if (dTotal <= 0L) return 0f
        return ((dTotal - dIdle).toFloat() / dTotal.toFloat() * 100f).coerceIn(0f, 100f)
    }

    /** 读 /proc/meminfo 的某字段（单位 kB）；读不到返回 0。 */
    private fun meminfoKb(name: String): Long = try {
        java.io.File("/proc/meminfo").readLines().asSequence()
            .firstOrNull { it.trim().startsWith("$name:") }
            ?.let {
                it.trim().substringAfter(':').trim().split(Regex("\\s+")).firstOrNull()
                    ?.toLongOrNull()
            } ?: 0L
    } catch (_: Throwable) {
        0L
    }

    /** 返回 /proc/stat 第一行 cpu 的 [总 jiffies, 空闲 jiffies]。 */
    private fun statCpu(): LongArray = try {
        val line = java.io.File("/proc/stat").readLines().asSequence()
            .firstOrNull { it.startsWith("cpu ") } ?: ""
        if (line.isEmpty()) {
            longArrayOf(0L, 0L)
        } else {
            val v = line.trim().split(Regex("\\s+"))
            var total = 0L
            val n = minOf(v.size - 1, 8)
            for (i in 1..n) total += v[i].toLongOrNull() ?: 0L
            val idle =
                (v.getOrNull(4)?.toLongOrNull() ?: 0L) + (v.getOrNull(5)?.toLongOrNull() ?: 0L)
            longArrayOf(total, idle)
        }
    } catch (_: Throwable) {
        longArrayOf(0L, 0L)
    }
}

/** IPkgManager 适配：应用集下拉 + 应用信息。 */
class OurPkgManager(private val b: P1IThanosBridge) : IPkgManager.Default() {

    // ------------- 全局白名单开关（危险设置项，默认开） -------------
    // 2026-12-25 真机（OnePlus Ace 3 Pro）发现：设置页「全局白名单」实际是开的
    // （thanox_prefs.global_whitelist_enabled=true，AppOps.canDisable 据此默认保护系统应用），
    // 但设置页读的是这条 AIDL 通道，后端未接线 → Default 桩恒返回 false，页面显示「关闭」，
    // 且开关点了无效（setter 也是空桩）。这里直接读写同进程引擎 Prefs，与判定同源。
    override fun isProtectedWhitelistEnabled(): Boolean =
        EnginePrefs.getBool(b.context(), Prefs.KEY_GLOBAL_WHITELIST, true)

    override fun setProtectedWhitelistEnabled(enable: Boolean) {
        EnginePrefs.putBool(b.context(), Prefs.KEY_GLOBAL_WHITELIST, enable)
    }

    override fun getAllPackageSets(withPackages: Boolean): MutableList<PackageSet> {
        val list = ArrayList<PackageSet>()
        list.add(pkgSet(PREBUILT_PACKAGE_SET_ID_ALL, "全部", withPackages, "all"))
        list.add(pkgSet(PREBUILT_PACKAGE_SET_ID_3RD, "三方", withPackages, "third"))
        list.add(pkgSet(PREBUILT_PACKAGE_SET_ID_SYSTEM, "系统", withPackages, "system"))
        list.add(whitelistSet(PREBUILT_PACKAGE_SET_ID_WHITELISTED, "白名单", withPackages))
        list.add(simpleSet(PREBUILT_PACKAGE_SET_ID_DISABLED, "已停用"))
        list.add(simpleSet(PREBUILT_PACKAGE_SET_ID_SHORTCUT, "快捷代理"))
        // 自定义应用集：读取引擎 AppSets（appsets_json，v0.12.0 官方导入共用同一存储）
        for (g in AppSets.load()) {
            list.add(appSetToPackageSet(g, withPackages))
        }
        return list
    }

    override fun getPackageSetById(
        id: String?,
        withPackages: Boolean,
        shouldFilterUserWhiteList: Boolean
    ): PackageSet {
        val key = id ?: ""
        return when (key) {
            PREBUILT_PACKAGE_SET_ID_3RD -> pkgSet(key, "三方", true, "third")
            PREBUILT_PACKAGE_SET_ID_SYSTEM -> pkgSet(key, "系统", true, "system")
            PREBUILT_PACKAGE_SET_ID_ALL -> pkgSet(key, "全部", true, "all")
            PREBUILT_PACKAGE_SET_ID_WHITELISTED -> whitelistSet(key, "白名单", true)
            PREBUILT_PACKAGE_SET_ID_DISABLED -> simpleSet(key, "已停用")
            PREBUILT_PACKAGE_SET_ID_SHORTCUT -> simpleSet(key, "快捷代理")
            else -> {
                // 自定义应用集按 label 索引（AppSets 的 id 即 name）
                AppSets.load().firstOrNull { it.name == key }?.let { appSetToPackageSet(it, true) }
                    ?: simpleSet(key, "自定义")
            }
        }
    }

    // ------------- 自定义应用集 CRUD（引擎 AppSets → appsets_json） -------------
    // 2026-12-24 回归发现：Default 桩 createPackageSet 返回 null 导致「创建应用集」只弹错误 Toast；
    // 这里对接引擎 AppSets（与 v0.12.0 官方导入同一存储），使应用集 CRUD 真实落库。
    // id 语义：沿用引擎 AppSet.name 作为 PackageSet.id（引擎侧无 UUID）。

    private fun appSetToPackageSet(g: AppSet, withPackages: Boolean): PackageSet {
        val names = if (withPackages) g.pkgs.toList() else emptyList()
        val pkgs = names.map { Pkg(it, CURRENT_USER_ID) }
        return PackageSet(g.name, g.name, System.currentTimeMillis(), pkgs, names, false, "")
    }

    override fun createPackageSet(label: String?): PackageSet? {
        val name = label?.trim() ?: return null
        if (!AppSets.create(name)) return null
        return PackageSet(name, name, System.currentTimeMillis(), ArrayList(), ArrayList(), false, "")
    }

    override fun removePackageSet(id: String?): Boolean {
        val name = id ?: return false
        if (AppSets.load().none { it.name == name }) return false
        AppSets.remove(name)
        return true
    }

    override fun addToPackageSet(pkg: Pkg?, id: String?) {
        val name = id ?: return
        val p = pkg?.pkgName ?: return
        if (AppSets.load().none { it.name == name }) return
        AppSets.addMember(name, p)
    }

    override fun removeFromPackageSet(pkg: Pkg?, id: String?) {
        val name = id ?: return
        val p = pkg?.pkgName ?: return
        if (AppSets.load().none { it.name == name }) return
        AppSets.removeMember(name, p)
    }

    override fun updatePackageSetLabel(newLabel: String?, id: String?) {
        val old = id ?: return
        val name = newLabel?.trim() ?: return
        val list = AppSets.load()
        if (list.none { it.name == old }) return
        if (list.any { it.name == name }) return
        // AppSet.name 为 val：整体重建（保留成员）
        val rebuilt = list.map { if (it.name == old) com.tomcat927.thanox.pro.core.AppSet(name, it.pkgs) else it }
        AppSets.save(rebuilt)
    }

    override fun getAppInfo(pkgName: String?): AppInfo? =
        if (pkgName == null) null else b.appInfoOf(pkgName, CURRENT_USER_ID)

    override fun getAppInfoForUser(pkgName: String?, userId: Int): AppInfo? =
        if (pkgName == null) null else b.appInfoOf(pkgName, userId)

    // ------------- 白名单（引擎文件 /data/system/thanox_x/exempt_pkgs） -------------
    // 引擎 HookEntry.exemptSet 即从该文件读取：名单内应用免「后台运行限制/清理/强停」等强制。
    // 核心 app 由 CleanupService 从 Prefs.allow() 落盘到该文件；同包内读同一文件即得真实白名单。
    @Volatile private var wlCache: Pair<Long, List<String>>? = null

    private fun whitelistPkgs(): List<String> {
        val now = System.currentTimeMillis()
        val c = wlCache
        if (c != null && now - c.first < 2000L) return c.second
        val body = try {
            XposedClient.request("fileread", "/data/system/thanox_x/exempt_pkgs")
        } catch (_: Throwable) {
            null
        }
        val list = body?.lineSequence()?.map { it.trim() }
            ?.filter { it.isNotEmpty() && !it.startsWith("(") }?.distinct()?.toList()
            ?: emptyList()
        wlCache = now to list
        return list
    }

    override fun getWhiteListPkgs(): Array<String> = whitelistPkgs().toTypedArray()

    override fun isPkgInWhiteList(pkg: String?): Boolean =
        pkg != null && whitelistPkgs().contains(pkg)

    override fun getInstalledPkgs(flags: Int): MutableList<AppInfo> {
        val kind = when {
            flags and AppInfo.FLAGS_USER != 0 && flags and AppInfo.FLAGS_SYSTEM == 0 -> "third"
            else -> "all"
        }
        return b.pkgNames(kind).mapNotNull { b.appInfoOf(it, CURRENT_USER_ID) }.toMutableList()
    }

    /**
     * AioAppList 系列页（查看全部应用/后台运行/后台启动/任务清理/智能冻结…）统一经此取列表。
     * 复用 getPackageSetById 的桶逻辑（全部/三方/系统/白名单/已停用/快捷代理）。
     */
    override fun getInstalledPkgsByPackageSetId(pkgSetId: String?): MutableList<AppInfo> {
        val set = getPackageSetById(pkgSetId, true, true)
        return set.pkgList.mapNotNull { b.appInfoOf(it.pkgName, CURRENT_USER_ID) }.toMutableList()
    }

    private fun pkgSet(id: String, label: String, withPackages: Boolean, kind: String): PackageSet {
        val names: List<String> = when {
            !withPackages -> emptyList()
            kind == "third" -> b.pkgNames("third")
            kind == "system" -> {
                val third = b.pkgNames("third").toHashSet()
                b.pkgNames("all").filter { it !in third }
            }
            else -> b.pkgNames("all")
        }
        val pkgs = names.map { Pkg(it, CURRENT_USER_ID) }
        return PackageSet(label, id, 0L, pkgs, names, true, "")
    }

    private fun simpleSet(id: String, label: String): PackageSet =
        PackageSet(label, id, 0L, ArrayList(), ArrayList(), true, "")

    private fun whitelistSet(id: String, label: String, withPackages: Boolean): PackageSet {
        val names = if (withPackages) whitelistPkgs() else emptyList()
        val pkgs = names.map { Pkg(it, CURRENT_USER_ID) }
        return PackageSet(label, id, 0L, pkgs, names, true, "")
    }

    // ------------- 智能冻结名单（同进程直连引擎 Prefs → freeze 名单） -------------
    // 引擎 freeze 名单由 CleanupService/场景执行「锁屏后整理、划卡冻结、智能冻结」，
    // 官方 UI 的智能冻结页读写经此映射；读带 3s 缓存。
    @Volatile private var freezeCache: Pair<Long, Set<String>>? = null

    private fun freezeList(): Set<String> {
        val now = System.currentTimeMillis()
        val c = freezeCache
        if (c != null && now - c.first < 3000L) return c.second
        return EnginePrefs.getList(b.context(), "freeze").also { freezeCache = now to it }
    }

    override fun isPkgSmartFreezeEnabled(pkg: Pkg?): Boolean =
        pkg?.pkgName?.let { freezeList().contains(it) } ?: false

    override fun setPkgSmartFreezeEnabled(pkg: Pkg?, enable: Boolean) {
        val name = pkg?.pkgName ?: return
        EnginePrefs.setMembership(b.context(), "freeze", name, enable)
        freezeCache = null
    }

    override fun getSmartFreezePkgs(): MutableList<Pkg> =
        freezeList().map { Pkg(it, CURRENT_USER_ID) }.toMutableList()
}

/** IAudioManager 适配：进程页仅用于「是否正在播放」标记，P1 暂返回 false。 */
class OurAudioManager : IAudioManager.Default() {
    override fun hasAudioFocus(pkg: Pkg?): Boolean = false
}

/**
 * INotificationManager 适配：官方记录器页读写 `/data/system/thanox_x/notif_record_*`；
 * hook 侧由 NotifWakeHook 落盘，本类负责 List 的空值兼容和开关映射。
 */
class OurNotificationManager : INotificationManager.Default() {
    override fun getShowingNotificationRecordsForPackage(pkg: Pkg?): MutableList<NotificationRecord> =
        ArrayList()
    override fun getAllNotificationRecordsByPageAndKeyword(
        start: Int, limit: Int, keyword: String?
    ): MutableList<NotificationRecord> = NotificationRecords.entries(
        start, limit, keyword.orEmpty()
    ).mapTo(ArrayList<NotificationRecord>()) { it.toNotificationRecord() }
    override fun getAllNotificationRecordsByPageAndKeywordInDateRange(
        start: Int, limit: Int, startTimeMills: Long, endTimeMills: Long, keyword: String?
    ): MutableList<NotificationRecord> = NotificationRecords.entries(
        start, limit, keyword.orEmpty(), startTimeMills, endTimeMills
    ).mapTo(ArrayList<NotificationRecord>()) { it.toNotificationRecord() }

    override fun setPersistOnNewNotificationEnabled(enable: Boolean) {
        NotificationRecords.setEnabled(enable)
    }

    override fun isPersistOnNewNotificationEnabled(): Boolean =
        NotificationRecords.isEnabled()

    override fun cleanUpPersistNotificationRecords() {
        NotificationRecords.clear()
    }

    override fun getAllNotificationRecordsByPage(start: Int, limit: Int): MutableList<NotificationRecord> =
        NotificationRecords.entries(start, limit)
            .mapTo(ArrayList<NotificationRecord>()) { it.toNotificationRecord() }

    override fun getNotificationRecordsForPackage(packageName: String?): MutableList<NotificationRecord> =
        NotificationRecords.entries(0, Int.MAX_VALUE, pkgName = packageName)
            .mapTo(ArrayList<NotificationRecord>()) { it.toNotificationRecord() }

    override fun isNREnabled(type: Int): Boolean =
        type == NotificationRecord.Types.TYPE_GENERAL_NOTIFICATION && NotificationRecords.isEnabled()

    override fun setNREnabled(type: Int, enabled: Boolean) {
        if (type == NotificationRecord.Types.TYPE_GENERAL_NOTIFICATION) {
            NotificationRecords.setEnabled(enabled)
        }
    }

    override fun setPersistAllPkgEnabled(enable: Boolean) {
        NotificationRecords.setAllPkgsEnabled(enable)
    }

    override fun isPersistAllPkgEnabled(): Boolean =
        NotificationRecords.isAllPkgsEnabled()

    override fun setPkgNREnabled(pkg: Pkg?, enable: Boolean) {
        val name = pkg?.pkgName ?: return
        NotificationRecords.setPkgEnabled(name, enable)
    }

    override fun isPkgNREnabled(pkg: Pkg?): Boolean =
        pkg?.pkgName?.let { NotificationRecords.selectedPkgs().contains(it) } ?: false

    private fun NotificationRecords.LogEntry.toNotificationRecord(): NotificationRecord =
        NotificationRecord.builder()
            .id(notificationId)
            .pkgName(pkgName)
            .userId(userId)
            .`when`(whenMills)
            .creationTime(creationTime)
            .title(title)
            .content(content)
            .tickerText(tickerText)
            .channelId(channelId)
            .notificationId(notificationIdText)
            .visibility(visibility)
            .type(NotificationRecord.Types.TYPE_GENERAL_NOTIFICATION)
            .isForegroundService(foreground)
            .isAutoCancel(autoCancel)
            .build()
}

/**
 * IPowerManager 适配（2026-12-25 设置页接线）：「尽力省电」开关此前走 Default 桩
 * 恒返回 false、点了无效。引擎侧 Stats 按 Prefs.KEY_ECO_SAVER 决定是否暂停运行/启动/
 * 权限记录（默认关），这里直接映射同进程引擎 Prefs。
 */
class OurPowerManager : IPowerManager.Default() {

    override fun isPowerSaveModeEnabled(): Boolean =
        Prefs.getBool(Prefs.KEY_ECO_SAVER, false)

    override fun setPowerSaveModeEnabled(enable: Boolean) {
        Prefs.putBool(Prefs.KEY_ECO_SAVER, enable)
    }

    // 唤醒锁拦截尚未实现引擎侧 hook；AIDL Default 桩对 List 返回 null，
    // ViewModel 侧声明为非空会 NPE 闪退。此处返回空列表让页面正常打开（显示无数据），
    // 不做假开关：isWakeLockBlockerEnabled 保持 Default=false、set 为 no-op。
    override fun getSeenWakeLocksStats(includeHistory: Boolean, heldOnly: Boolean): MutableList<WakeLockStats> =
        mutableListOf()

    override fun getSeenWakeLocksForPkg(pkg: Pkg?, includeHistory: Boolean): MutableList<SeenWakeLock> =
        mutableListOf()

    override fun getSeenWakeLocks(includeHistory: Boolean): MutableList<SeenWakeLock> =
        mutableListOf()
}

/**
 * IProfileManager 适配：情景规则列表/开关/编辑器和全局变量映射到 ProfileRules；
 * 执行只支持 SceneJson 的官方 JSON 方言子集，不支持项会在 check/add 阶段诚实失败。
 */
class OurProfileManager : IProfileManager.Default() {

    private fun com.tomcat927.thanox.pro.core.ProfileRule.toRuleInfo(): RuleInfo = RuleInfo(
        id = id,
        name = name,
        description = description,
        ruleString = ruleString,
        author = author,
        updateTimeMills = updateTimeMills,
        enabled = enabled,
        format = format,
        versionCode = versionCode,
        priority = priority,
    )

    // 策略：启用自动配置（新装 App 套用模板）↔ KEY_AUTO_CONFIG（BootReceiver 消费，默认关）
    override fun isAutoApplyForNewInstalledAppsEnabled(): Boolean =
        Prefs.getBool(Prefs.KEY_AUTO_CONFIG, false)

    override fun setAutoApplyForNewInstalledAppsEnabled(enable: Boolean) {
        Prefs.putBool(Prefs.KEY_AUTO_CONFIG, enable)
    }

    // 策略：自动配置模板后显示通知 ↔ KEY_TEMPLATE_NOTIFY（默认开，与 BootReceiver 判定一致）
    override fun isAutoConfigTemplateNotificationEnabled(): Boolean =
        Prefs.getBool(Prefs.KEY_TEMPLATE_NOTIFY, true)

    override fun setAutoConfigTemplateNotificationEnabled(enable: Boolean) {
        Prefs.putBool(Prefs.KEY_TEMPLATE_NOTIFY, enable)
    }

    override fun getAllRules(): Array<RuleInfo> = EngineProfileRules.load()
        .map { it.toRuleInfo() }
        .sortedWith(compareByDescending<RuleInfo> { it.enabled }.thenBy { it.name })
        .toTypedArray()

    override fun getEnabledRules(): Array<RuleInfo> =
        EngineProfileRules.load().filter { it.enabled }.map { it.toRuleInfo() }.toTypedArray()

    override fun isProfileEnabled(): Boolean =
        com.tomcat927.thanox.pro.core.Prefs.getBool(
            com.tomcat927.thanox.pro.core.Prefs.KEY_SCENES_MASTER, true
        )

    override fun setProfileEnabled(enable: Boolean) {
        com.tomcat927.thanox.pro.core.Prefs.putBool(
            com.tomcat927.thanox.pro.core.Prefs.KEY_SCENES_MASTER, enable
        )
    }

    override fun addRule(
        author: String?,
        versionCode: Int,
        ruleJson: String?,
        callback: IRuleAddCallback?,
        format: Int
    ) {
        addRuleInternal(author, versionCode, ruleJson, callback, format, null)
    }

    override fun addRuleIfNotExists(
        author: String?,
        versionCode: Int,
        ruleJson: String?,
        callback: IRuleAddCallback?,
        format: Int
    ) {
        val name = EngineProfileRules.parseRuleOrNull(ruleJson)?.name
        if (name != null && EngineProfileRules.getRuleByName(name) != null) {
            callback?.onRuleAddSuccess()
        } else {
            addRuleInternal(author, versionCode, ruleJson, callback, format, null)
        }
    }

    override fun updateRule(
        ruleId: Int,
        ruleJson: String?,
        callback: IRuleAddCallback?,
        format: Int
    ) {
        addRuleInternal(null, 1, ruleJson, callback, format, ruleId)
    }

    override fun deleteRule(ruleId: Int) {
        EngineProfileRules.remove(ruleId)
    }

    override fun enableRule(ruleId: Int): Boolean = EngineProfileRules.setEnabled(ruleId, true)
    override fun disableRule(ruleId: Int): Boolean = EngineProfileRules.setEnabled(ruleId, false)
    override fun isRuleEnabled(ruleId: Int): Boolean =
        EngineProfileRules.getRuleById(ruleId)?.enabled ?: false
    override fun isRuleExists(ruleId: Int): Boolean = EngineProfileRules.getRuleById(ruleId) != null

    override fun getRuleById(ruleId: Int): RuleInfo? = EngineProfileRules.getRuleById(ruleId)?.toRuleInfo()
    override fun getRuleByName(ruleName: String?): RuleInfo? = EngineProfileRules.getRuleByName(ruleName)?.toRuleInfo()
    override fun enableRuleByName(ruleName: String?): Boolean {
        val r = EngineProfileRules.getRuleByName(ruleName) ?: return false
        return EngineProfileRules.setEnabled(r.id, true)
    }
    override fun disableRuleByName(ruleName: String?): Boolean {
        val r = EngineProfileRules.getRuleByName(ruleName) ?: return false
        return EngineProfileRules.setEnabled(r.id, false)
    }

    override fun parseRuleOrNull(ruleString: String?, format: Int): RuleInfo? {
        if (format != 0) return null
        return EngineProfileRules.parseRuleOrNull(ruleString)?.toRuleInfo()
    }

    override fun checkRule(ruleJson: String?, callback: IRuleCheckCallback?, format: Int) {
        val json = ruleJson ?: ""
        if (format == 0) { // RULE_FORMAT_JSON
            try {
                val rule = EngineProfileRules.parseRuleOrNull(json)
                if (rule == null) {
                    callback?.onInvalid(4, "rawJson 缺少规则对象")
                    return
                }
                val reason = EngineProfileRules.unsupportedReason(json, EngineProfileRules.varNames())
                if (reason != null) {
                    callback?.onInvalid(5, "此版本未支持该规则子集：$reason")
                    return
                }
                val probe = RuleInfo(0, "", "", json, "", 0L, false, format, 1, 1)
                callback?.onValid(probe)
            } catch (e: Throwable) {
                callback?.onInvalid(2, "JSON 语法错误: ${e.message}")
            }
        } else {
            callback?.onInvalid(3, "此版本仅支持 JSON 格式")
        }
    }

    private fun addRuleInternal(
        author: String?,
        versionCode: Int,
        ruleJson: String?,
        callback: IRuleAddCallback?,
        format: Int,
        ruleId: Int?,
    ) {
        if (format != 0) {
            callback?.onRuleAddFail(3, "此版本仅支持 JSON 格式")
            return
        }
        val rule = EngineProfileRules.parseRuleOrNull(ruleJson)
        if (rule == null) {
            callback?.onRuleAddFail(4, "rawJson 语法错误")
            return
        }
        val reason = EngineProfileRules.unsupportedRuleReason(ruleJson, rule)
        if (reason != null) {
            callback?.onRuleAddFail(5, "此版本未支持该规则子集：$reason")
            return
        }
        val result = if (ruleId == null) {
            EngineProfileRules.addRule(author ?: "Thanox", versionCode, ruleJson, rule)
        } else {
            EngineProfileRules.updateRule(ruleId, ruleJson, rule)
        }
        if (result) callback?.onRuleAddSuccess() else callback?.onRuleAddFail(6, "保存规则失败")
    }

    override fun addGlobalRuleVar(varName: String?, varArray: Array<out String>?): Boolean {
        val name = varName?.trim().takeUnless { it.isNullOrEmpty() } ?: return false
        EngineProfileRules.setVar(name, varArray?.mapNotNull { it } ?: emptyList())
        return true
    }

    override fun appendGlobalRuleVar(varName: String?, varArray: Array<out String>?): Boolean {
        val name = varName?.trim().takeUnless { it.isNullOrEmpty() } ?: return false
        EngineProfileRules.appendVar(name, varArray?.mapNotNull { it } ?: emptyList())
        return true
    }

    override fun removeGlobalRuleVar(varName: String?): Boolean {
        val name = varName?.trim().takeUnless { it.isNullOrEmpty() } ?: return false
        EngineProfileRules.removeVar(name)
        return true
    }

    override fun getAllGlobalRuleVarNames(): Array<String> =
        EngineProfileRules.vars().map { it.name }.toTypedArray()

    override fun getGlobalRuleVarByName(varName: String?): Array<String> =
        EngineProfileRules.vars().firstOrNull { it.name == varName }?.values?.toTypedArray() ?: arrayOf()

    override fun getAllGlobalRuleVar(): Array<GlobalVar> =
        EngineProfileRules.vars().map { GlobalVar(it.name, it.values) }.toTypedArray()

    override fun isGlobalRuleVarByNameExists(varName: String?): Boolean =
        EngineProfileRules.varNames().contains(varName)

    override fun publishStringFact(source: Int, factValue: String?, delayMills: Long, args: Array<out String>?) {
        // 当前导入子集不消费 custom fact；蓝牙延时关闭这类规则已在导入阶段跳过。
    }
}


/** INetworkManager 适配：返回零流量对象，满足 TrafficStatsState 取值不 NPE。 */
class OurNetworkManager : INetworkManager.Default() {
    override fun getUidTrafficStats(uid: Int): TrafficStats = TrafficStats(0L, 0L)
}

/**
 * IActivityStackSupervisor 适配：仅实现「关联启动/打开其他应用」所需的 4 个方法，
 * 忠实映射引擎文件（与 HookEntry.OpenAppAskHook 完全一致）：
 *  - openapp_enabled：全局门控文件（存在即启用；引擎 `if (!enabled) return`）。
 *  - openapp_modes：每行 `caller|mode`，mode 取 ALLOW=0 / ASK=1 / IGNORE=-1 / ALLOW_LISTED=2
 *    （与 ActivityStackSupervisor.LaunchOtherAppPkgSetting 常量一致）。
 * 其它（应用锁/组件替换/规则等）沿用 Default，暂不接线。
 */
class OurActivityStackSupervisor : IActivityStackSupervisor.Default() {

    private companion object {
        const val MODE_ALLOW = 0
        const val MODE_ASK = 1
        const val MODE_IGNORE = -1
        const val MODE_ALLOW_LISTED = 2
        const val P_ENABLED = "/data/system/thanox_x/openapp_enabled"
        const val P_MODES = "/data/system/thanox_x/openapp_modes"
    }

    private fun readText(path: String): String =
        try {
            XposedClient.request("fileread", path)
        } catch (_: Throwable) {
            null
        } ?: ""

    @Volatile private var modesCache: Pair<Long, Map<String, Int>>? = null

    private fun modesMap(): Map<String, Int> {
        val now = System.currentTimeMillis()
        val c = modesCache
        if (c != null && now - c.first < 2000L) return c.second
        val body = readText(P_MODES)
        val out = HashMap<String, Int>()
        body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
            .forEach { line ->
                val p = line.split("|")
                if (p.size >= 2 && p[0].isNotBlank()) {
                    p[1].toIntOrNull()?.let { out[p[0]] = it }
                }
            }
        modesCache = now to out
        return out
    }

    override fun getLaunchOtherAppSetting(pkg: Pkg?): Int {
        val name = pkg?.pkgName ?: return MODE_ALLOW
        return modesMap()[name] ?: MODE_ALLOW
    }

    override fun setLaunchOtherAppSetting(pkg: Pkg?, setting: Int) {
        val name = pkg?.pkgName ?: return
        // 先读后写：保留其它应用的行，替换/追加本应用行。
        val cur = readText(P_MODES)
        val kept = cur.lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { it.substringBefore("|").trim() == name }
            .toMutableList()
        kept.add("$name|$setting")
        val content = kept.joinToString("\n") + "\n"
        try {
            XposedClient.request("filewrite", "$P_MODES|$content")
        } catch (_: Throwable) {
        }
        modesCache = null
    }

    override fun isLaunchOtherAppBlockerEnabled(): Boolean =
        readText(P_ENABLED).trim() == "1"

    override fun setLaunchOtherAppBlockerEnabled(enable: Boolean) {
        try {
            if (enable) {
                XposedClient.request("filewrite", "$P_ENABLED|1")
            } else {
                XposedClient.request("filedel", P_ENABLED)
            }
        } catch (_: Throwable) {
        }
    }

    // 移花接木（Activity Trampoline）尚未实现引擎侧 hook；Default 桩对 List 返回 null，
    // TrampolineViewModel 里 Objects.requireNonNull() NPE → Rx onError 只打日志，
    // isDataLoading 永远 true → 页面一直转圈。返回空列表让页面正常打开（显示无数据）。
    override fun getComponentReplacements(): MutableList<ComponentReplacement> =
        mutableListOf()
}

/**
 * IAppOpsService 适配：仅实现官方「Watching apps（受监视的应用）」页所需的两个方法，
 * 忠实映射引擎文件 `/data/system/thanox_x/watch_apps`（与引擎自身 AppConfigScreen 的
 * 「受监视的应用」→ `XposedFiles.setMembership("watch_apps", pkg, v)` 完全一致）：
 *  - PermNotifyHook 对 watch_apps 名单内的应用，在其使用敏感权限（相机/定位/通讯录等）时
 *    弹出提醒通知（另写 perm_log）。
 *  - perm_notify 是「记录」集合（默认记录到 perm_log），与「受监视/提醒」区分，本适配不动它。
 * 其它 AppOps 方法（读写 op 等）沿用 Default，暂不接线。
 */
class OurAppOpsService : IAppOpsService.Default() {

    private companion object {
        const val P_WATCH = "/data/system/thanox_x/watch_apps"
    }

    private fun readText(path: String): String =
        try {
            XposedClient.request("fileread", path)
        } catch (_: Throwable) {
            null
        } ?: ""

    @Volatile private var cache: Pair<Long, Set<String>>? = null

    private fun watchSet(): Set<String> {
        val now = System.currentTimeMillis()
        val c = cache
        if (c != null && now - c.first < 2000L) return c.second
        val s = readText(P_WATCH).lineSequence().map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()
        cache = now to s
        return s
    }

    override fun isPkgOpRemindEnable(pkg: String?): Boolean {
        val name = pkg ?: return false
        return watchSet().contains(name)
    }

    override fun setPkgOpRemindEnable(pkg: String?, enable: Boolean) {
        val name = pkg ?: return
        val cur = watchSet().toMutableSet()
        if (enable) cur.add(name) else cur.remove(name)
        val content = if (cur.isEmpty()) "" else cur.joinToString("\n") + "\n"
        try {
            XposedClient.request("filewrite", "$P_WATCH|$content")
        } catch (_: Throwable) {
        }
        cache = null
    }
}
