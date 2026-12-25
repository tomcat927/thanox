/*
 * P0 移植新增（非上游代码；原文件位于私有子模块 :modules:module_sub）。
 *
 * 提供 Context.withThanos { } 便捷入口：仅当后端服务已安装时才执行 block，
 * 否则返回 null，避免 UI 在后端缺失时崩溃。
 *
 * 关键契约（由 app 内全部调用点反推，见 docs/upstream-ui-transplant.md 第 8 节）：
 *  - block 的接收者是 **ThanosManager**（块内直接 activityManager/pkgManager/
 *    audioManager… 以及 ThanosManager.(Pkg)->X 扩展函数参数、trafficStats.update(uid, this)
 *    都要求 this == ThanosManager）。
 *  - 必须 **inline**：多个调用点在 block 内调用挂起函数（withContext/delay/私有
 *    suspend fun），只有 inline 才能让挂起调用合法。
 *
 * 两种调用形态：
 *  - Kotlin：context.withThanos { /* this: ThanosManager */ ... }  -> 泛型扩展，返回 T?
 *  - Java ：ContextExtKt.withThanos(ctx, thanos -> { ... })         -> Consumer 重载，返回 void
 */
package github.tornaco.android.thanos.support

import android.content.Context
import github.tornaco.android.thanos.core.app.ThanosManager
import java.util.function.Consumer

inline fun <T> Context.withThanos(block: ThanosManager.() -> T): T? {
    val thanosManager = ThanosManager.from(this)
    if (!thanosManager.isServiceInstalled) {
        return null
    }
    return try {
        thanosManager.block()
    } catch (t: Throwable) {
        null
    }
}

/** Java 友好重载：ContextExtKt.withThanos(context, thanos -> {...})。 */
fun withThanos(context: Context, block: Consumer<ThanosManager>) {
    val thanosManager = ThanosManager.from(context)
    if (thanosManager.isServiceInstalled) {
        block.accept(thanosManager)
    }
}
