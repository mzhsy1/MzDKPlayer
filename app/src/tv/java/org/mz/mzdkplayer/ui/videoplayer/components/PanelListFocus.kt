package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import org.mz.mzdkplayer.common.focusOnInitialVisibility

/** 首次打开或空列表收到数据时定位一次。之后切轨和刷新元数据都不干扰遥控器导航。 */
@Composable
internal fun rememberPanelListFocus(
    itemCount: Int,
    selectedIndex: Int,
    headerItems: Int = 0
): PanelListFocus = remember(itemCount == 0) {
    val initialIndex = selectedIndex.takeIf { it in 0 until itemCount } ?: 0
    PanelListFocus(initialIndex, headerItems)
}

internal class PanelListFocus(private val initialIndex: Int, headerItems: Int) {
    // 让屏幕外的目标项在首帧参与布局，等该项就位后再请求焦点。
    val listState = LazyListState(firstVisibleItemIndex = initialIndex + headerItems)
    private val focusedOnce = mutableStateOf(false)

    @Composable
    fun item(index: Int): Modifier =
        if (index == initialIndex) Modifier.focusOnInitialVisibility(focusedOnce) else Modifier
}
