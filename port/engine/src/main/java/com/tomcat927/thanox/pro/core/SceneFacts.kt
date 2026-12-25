package com.tomcat927.thanox.pro.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.PowerManager
import android.app.KeyguardManager
import android.provider.Settings

/**
 * 情景 DSL 的 fact 求值（共享给 CleanupService 运行时与 SceneScreen 条件测试）。
 * 支持 `||` `&&` `!`；fact 未知名返回 false（避免误触发）。
 */
object SceneFacts {

    /** 单 fact 求值。 */
    fun fact(ctx: Context, rawName: String): Boolean {
        val name = rawName.trim()
        val app = ctx.applicationContext
        return try {
            when (name) {
                "charging", "charged", "ac" ->
                    app.getSystemService(BatteryManager::class.java)?.isCharging == true
                "screenOn", "screen", "interactive" ->
                    app.getSystemService(PowerManager::class.java)?.isInteractive == true
                "screenLocked", "locked", "lock" ->
                    app.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
                "powerSave", "batterySaver", "saver" ->
                    app.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
                "lowBattery", "batteryLow", "lowbat" -> {
                    val bi = try {
                        app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    } catch (_: Throwable) { null }
                    val lvl = bi?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                    val scale = bi?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
                    val pct = if (lvl >= 0 && scale > 0) lvl * 100 / scale else -1
                    pct in 0..20
                }
                "airplane", "airplanemode", "flight" ->
                    Settings.Global.getInt(app.contentResolver, "airplane_mode_on", 0) == 1
                "wifi", "wifiOn", "wifiEnabled" ->
                    Settings.Global.getInt(app.contentResolver, "wifi_on", 0) == 1
                "bluetooth", "bluetoothOn", "bt" ->
                    Settings.Global.getInt(app.contentResolver, "bluetooth_on", 0) == 1
                "mobileData", "mobile", "cellular", "data" -> {
                    val cm = app.getSystemService(ConnectivityManager::class.java)
                    val n = cm?.activeNetwork ?: return false
                    val caps = cm.getNetworkCapabilities(n) ?: return false
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                }
                "headset", "wiredHeadset", "headphone", "earphone" -> {
                    val am = app.getSystemService(AudioManager::class.java)
                    val devs = am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) ?: return false
                    devs.any {
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                    }
                }
                "nfc", "nfcOn" ->
                    NfcAdapter.getDefaultAdapter(app)?.isEnabled == true
                "autoRotate", "rotate", "rotation" ->
                    Settings.System.getInt(app.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0) == 1
                else -> false
            }
        } catch (_: Throwable) { false }
    }

    /** 条件表达式求值：空=true；支持 `||` `&&` `!`（优先级：! > && > ||）。 */
    fun eval(ctx: Context, c: String): Boolean = try {
        val e = c.trim()
        if (e.isEmpty()) true
        else e.split("||").any { group ->
            val terms = group.split("&&").map { it.trim() }.filter { it.isNotEmpty() }
            if (terms.isEmpty()) true
            else terms.all { t -> if (t.startsWith("!")) !fact(ctx, t.substring(1)) else fact(ctx, t) }
        }
    } catch (_: Throwable) { true }

    /** 供 UI 展示的可用 fact 列表。 */
    val FACTS = listOf(
        "charging" to "充电中",
        "screenOn" to "亮屏",
        "screenLocked" to "已锁屏",
        "lowBattery" to "低电量(≤20%)",
        "powerSave" to "省电模式",
        "airplane" to "飞行模式",
        "wifi" to "WiFi 开",
        "mobileData" to "移动数据",
        "bluetooth" to "蓝牙开",
        "headset" to "有线耳机",
        "nfc" to "NFC 开",
        "autoRotate" to "自动旋转"
    )
}
