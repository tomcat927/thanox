/*
 * P0 移植新增（非上游代码；原文件位于私有子模块 :modules:module_sub）。
 *
 * 提供 Context.withThanos { } 便捷入口：仅当后端服务已安装时才执行 block，
 * 否则返回 null，避免 UI 在后端缺失时崩溃。
 *
 * 注意两种调用形态：
 *  - Kotlin：context.withThanos { /* this: ThanoxAppContext */ ... }  -> 泛型扩展，返回 T?
 *  - Java ：ContextExtKt.withThanos(ctx, thanos -> { ... })         -> Consumer 重载，返回 void
 * 二者参数类型不同（Function1 vs java.util.function.Consumer），JVM 签名不冲突；
 * Kotlin 走扩展（.withThanos），Java 走静态双参重载，互不歧义。
 */
package github.tornaco.android.thanos.support

import android.content.Context
import java.util.function.Consumer

fun <T> Context.withThanos(block: ThanoxAppContext.() -> T): T? {
    val ctx = if (this is ThanoxAppContext) this else ThanoxAppContext(this)
    if (!ctx.thanosManager.isServiceInstalled) {
        return null
    }
    return try {
        ctx.block()
    } catch (t: Throwable) {
        null
    }
}

/** Java 友好重载：ContextExtKt.withThanos(context, thanos -> {...})。 */
fun withThanos(context: Context, block: Consumer<ThanoxAppContext>) {
    val ctx = if (context is ThanoxAppContext) context else ThanoxAppContext(context)
    if (ctx.thanosManager.isServiceInstalled) {
        block.accept(ctx)
    }
}
