/*
 * P0 移植新增（非上游代码；原组件位于私有子模块 :modules:module_sub 的
 * github.tornaco.android.thanos.support 包，公开仓不含）。
 *
 * FeatureGrid：首页/“全部功能”使用的图标网格。原实现基于 LazyVerticalGrid，
 * 调用点通过 heightIn(max=...) 限制高度以适配外层 verticalScroll，故此处直接
 * 包装 LazyVerticalGrid（固定/自适应列数），content 为 LazyGridScope（支持
 * item/items/maxLineSpan 等 DSL）。
 *
 * FeatureAccessDialog：订阅/功能访问弹窗，个人版不弹，占位空实现。
 *
 * clickableWithRippleBorderless：带水波纹、无边框的点击修饰符，支持长按。
 */
package github.tornaco.android.thanos.support

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.unit.dp
import github.tornaco.android.thanos.module.compose.common.widget.ThanoxBottomSheetState

@Composable
fun FeatureGrid(
    modifier: Modifier = Modifier,
    columns: GridCells = GridCells.Adaptive(72.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = columns,
        modifier = modifier,
        horizontalArrangement = horizontalArrangement,
        verticalArrangement = verticalArrangement,
        content = content,
    )
}

@Composable
fun FeatureAccessDialog(state: ThanoxBottomSheetState) {
    // P0 占位：个人版默认全功能解锁，不弹订阅/功能访问弹窗。
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.clickableWithRippleBorderless(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    this.combinedClickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        enabled = enabled,
        onLongClick = onLongClick,
        onClick = onClick,
    )
}
