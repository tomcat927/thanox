/*
 * P0 移植新增（非上游代码；原类位于私有子模块 :modules:module_sub 的
 * github.tornaco.android.thanos.support 包，公开仓不含）。
 *
 * ThanoxAppContext 是官方 UI 依赖的“客户端 support 框架”入口：
 *  - 继承 ContextWrapper，使 Activity 可用它覆盖 getApplicationContext()，
 *    进而在任意 Context 上拿到各子管理器（activityManager/pkgManager/...）。
 *  - 所有 getter 直接委托给公开的 ThanoxManager（android_framework:base）。
 *  - feature 相关方法同样委托 ThanoxManager（其内部再转 IThanos）。
 *
 * 运行时：ThanosManager.from() 通过 ThanosManagerNative.getDefault() 取到
 * 我们注入的本地 IThanos（适配层），从而把官方 UI 与后端打通。
 */
package github.tornaco.android.thanos.support

import android.content.Context
import android.content.ContextWrapper
import github.tornaco.android.thanos.core.app.ActivityManager
import github.tornaco.android.thanos.core.app.ThanosManager
import github.tornaco.android.thanos.core.app.activity.ActivityStackSupervisor
import github.tornaco.android.thanos.core.audio.AudioManager
import github.tornaco.android.thanos.core.backup.BackupAgent
import github.tornaco.android.thanos.core.n.NotificationManager
import github.tornaco.android.thanos.core.pm.PackageManager
import github.tornaco.android.thanos.core.power.PowerManager
import github.tornaco.android.thanos.core.pref.PrefManager
import github.tornaco.android.thanos.core.profile.ProfileManager
import github.tornaco.android.thanos.core.secure.PrivacyManager
import github.tornaco.android.thanos.core.wm.WindowManager

class ThanoxAppContext(context: Context) : ContextWrapper(context.applicationContext) {

    val thanosManager: ThanosManager by lazy { ThanosManager.from(baseContext) }

    val activityManager: ActivityManager get() = thanosManager.activityManager
    val pkgManager: PackageManager get() = thanosManager.pkgManager
    val audioManager: AudioManager get() = thanosManager.audioManager
    val powerManager: PowerManager get() = thanosManager.powerManager
    val activityStackSupervisor: ActivityStackSupervisor get() = thanosManager.activityStackSupervisor
    val backupAgent: BackupAgent get() = thanosManager.backupAgent
    val notificationManager: NotificationManager get() = thanosManager.notificationManager
    val privacyManager: PrivacyManager get() = thanosManager.privacyManager
    val profileManager: ProfileManager get() = thanosManager.profileManager
    val windowManager: WindowManager get() = thanosManager.windowManager
    val prefManager: PrefManager get() = thanosManager.prefManager

    fun hasFeature(feature: String): Boolean = thanosManager.hasFeature(feature)
    fun fingerPrint(): String = thanosManager.fingerPrint()
    fun hasFrameworkInitializeError(): Boolean = thanosManager.hasFrameworkInitializeError()
    val patchingSource: List<String> get() = thanosManager.patchingSource
}
