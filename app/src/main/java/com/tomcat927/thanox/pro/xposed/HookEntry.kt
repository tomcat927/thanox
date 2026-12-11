package com.tomcat927.thanox.pro.xposed

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Thanox 个人版 Xposed 模块入口（经典 Xposed API 82，LSPosed 加载）。
 *
 * 参考官方 Thanox（Apache-2.0）的 patchx-lib 思路：
 *  - 这里只做“加载确认 + 分派”，具体功能按「ISystemServerLoaded / IPackageLoaded」分文件实现，
 *    后续把自启拦截、后台运行、唤醒锁、通知亮屏、应用锁等功能逐个接入。
 *  - 当前骨架先只打日志，验证 LSPosed 能加载本模块；作用域默认仅本应用，避免影响系统稳定性。
 */
class HookEntry : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        try {
            XposedBridge.log("[Thanox] hook loaded in ${lpparam.packageName} (pid=${android.os.Process.myPid()})")
            // 例：后续若 lpparam.packageName == "android" 则注册 system_server 钩子(ISystemServerLoaded)
            //     否则按目标包注册 IPackageLoaded 钩子
        } catch (t: Throwable) {
            XposedBridge.log(t)
        }
    }
}
