/*
 * P0 移植桩（本移植新增，非上游代码）。
 * 原类型位于私有子模块 :modules:module_sub（Thanox-Internal），公开仓不含。
 * 个人版：不做等级/订阅校验，恒为“已订阅”。
 */
package github.tornaco.android.thanos.support.subscribe

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object LVLStateHolder {
    data class State(val isSubscribed: Boolean = true)

    class Container {
        val stateFlow: StateFlow<State> = MutableStateFlow(State())
    }

    val container = Container()

    @Composable
    fun collectAsState(): androidx.compose.runtime.State<State> =
        container.stateFlow.collectAsState()

    // 订阅横幅/悬浮按钮：个人版 no-op。
    fun lna() {}
    fun fab() {}
}

@Composable
fun LVLStateEffects() {
    // No-op.
}

@Composable
fun ThanosApp(content: @Composable () -> Unit) {
    content()
}

/** 订阅校验页：个人版不会被启动（isSubscribed 恒 true），仅保留类以满足编译。 */
class LVLCheckActivity : Activity() {
    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, LVLCheckActivity::class.java))
        }
    }
}

/** 订阅页（prc flavor 使用）：个人版不会被启动，仅保留类以满足编译。 */
class SubscribeActivity : Activity() {
    companion object {
        @JvmStatic
        fun start(context: Context) {
            context.startActivity(Intent(context, SubscribeActivity::class.java))
        }
    }
}
