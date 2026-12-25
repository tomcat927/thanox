/*
 * P0 移植桩（本移植新增，非上游代码）。
 * 原类 github.tornaco.android.thanos.support.AppFeatureManager / initThanos
 * 位于私有子模块 :modules:module_sub（Thanox-Internal），公开仓不含。
 * 个人版默认视为“已订阅/全功能解锁”，订阅相关 UI 动作 no-op。
 */
package github.tornaco.android.thanos.support

import android.content.Context

object AppFeatureManager {
    /** 由 Application 启动时注入，用于跳转订阅页；个人版默认不注入。 */
    var launchSubscribeActivity: ((Context) -> Unit)? = null

    /**
     * 个人版：直接回调“已订阅(true)”，解锁全部功能。
     * 参数用 (Boolean) -> Unit：函数型对参数逆变，调用方写 Boolean? 的 lambda 也可传入。
     */
    fun withSubscriptionStatus(context: Context, callback: (Boolean) -> Unit) {
        callback(true)
    }

    fun showSubscribeDialog(context: Context) {
        // No-op in personal build.
    }
}

/** 原 initThanos 位于私有 module_sub；这里退化为直接执行初始化块。 */
fun initThanos(block: () -> Unit) {
    block()
}
