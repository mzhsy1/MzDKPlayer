package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import org.mz.mzdkplayer.ui.theme.TvListItemPalette

@Composable
fun VideoPlayerControlsIcon(
    state: VideoPlayerState,
    icon: Painter,
    label: String,
    primary: Boolean = false,
    available: Boolean = true,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val buttonSize = if (primary) 52.dp else 42.dp

    Box(Modifier.size(buttonSize), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .onFocusChanged {
                    if (it.isFocused && state.controlsVisible) state.showControls()
                }
                .moveFocusOnHorizontalKeys(LocalFocusManager.current),
            onClick = onClick,
            shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = if (primary) TvListItemPalette.selectedContainer else TvListItemPalette.container,
                contentColor = when {
                    primary -> TvListItemPalette.selectedContent
                    available -> TvListItemPalette.content
                    else -> TvListItemPalette.content.copy(alpha = 0.42f)
                },
                focusedContainerColor = if (primary) {
                    TvListItemPalette.focusedSelectedContainer
                } else {
                    TvListItemPalette.focusedContainer
                },
                focusedContentColor = TvListItemPalette.focusedContent,
                pressedContainerColor = TvListItemPalette.focusedSelectedContainer,
                pressedContentColor = TvListItemPalette.focusedSelectedContent
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.12f),
            interactionSource = interaction
        ) {
            Icon(
                painter = icon,
                contentDescription = label,
                modifier = Modifier.fillMaxSize().padding(if (primary) 10.dp else 6.dp)
            )
        }

        // 标签放在按钮下方，不遮挡时间轴，也不参与按钮的测量。
        if (focused) {
            Text(
                text = label,
                color = TvListItemPalette.content,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 1,
                modifier = Modifier.offset(y = 42.dp).wrapContentSize(unbounded = true)
            )
        }
    }
}

/**
 * 左右键在按钮之间切换焦点。
 *
 * 播放页根节点的 `onKeyEvent` 统一处理方向键做快进/快退，而它在按键冒泡路径上比 Compose 的
 * 「焦点移动」更早生效 —— 不在这里消费的话，左右键一律被当成 seek，焦点永远困在同一枚按钮上。
 *
 * 按下（KeyDown）也必须一起吞掉：播放页把「左右按下」当成长按 seek 的起点开始按节拍步进，
 * 只消费松手的话，那个协程就拿不到 UP、永远停不下来（实测表现是一路步进到片尾）。
 * 到边的按钮（最左按左 / 最右按右）没有可去的地方，这次按键就当没发生 —— 想 seek 先按「上」
 * 把焦点交回进度条，那边才是播放页处理左右键的地盘。
 */
private fun Modifier.moveFocusOnHorizontalKeys(focusManager: FocusManager): Modifier =
    this.onKeyEvent { event ->
        val direction = when (event.key) {
            Key.DirectionLeft -> FocusDirection.Left
            Key.DirectionRight -> FocusDirection.Right
            else -> return@onKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown) return@onKeyEvent true
        if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
        focusManager.moveFocus(direction)
        true
    }
