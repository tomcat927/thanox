package com.tomcat927.thanox.pro

import android.content.Context
import com.tomcat927.thanox.pro.core.Prefs

/**
 * 单 APK 合并（Phase 4.2）后的引擎初始化入口。
 *
 * 原 `ThanoxApplication` 与官方 UI 的 `ThanosApp` 只能有一个 `<application android:name>`；
 * 引擎侧不再提供 Application 子类，改由 `ThanosApp.onCreate()` 调用此方法完成初始化。
 */
object EngineInit {
    fun init(ctx: Context) {
        Prefs.init(ctx)
    }
}
