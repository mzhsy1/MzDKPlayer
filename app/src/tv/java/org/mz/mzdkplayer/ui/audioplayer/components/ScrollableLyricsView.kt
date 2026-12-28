package org.mz.mzdkplayer.ui.audioplayer.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.mz.mzdkplayer.tool.metadata.LyricEntry
import org.mz.mzdkplayer.tool.metadata.lyricIndexAt
import kotlin.math.abs

@Composable
internal fun ScrollableLyricsView(
    currentPositionProvider: () -> Long,
    parsedLyrics: List<LyricEntry>,
    lyrics: String,
    modifier: Modifier = Modifier
) {
    val timed = parsedLyrics.isNotEmpty()
    val lines = remember(lyrics) {
        if (timed) parsedLyrics.map { it.text.ifBlank { "…" } }
        else lyrics.lines().filter { it.isNotBlank() }
    }
    val active by remember(parsedLyrics, currentPositionProvider) {
        derivedStateOf { lyricIndexAt(parsedLyrics, currentPositionProvider()) }
    }

    BoxWithConstraints(modifier) {
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        var focused by remember { mutableStateOf(false) }
        val padding = if (timed) maxHeight / 2 else 64.dp

        LaunchedEffect(lines, active, maxHeight, maxWidth) {
            if (!timed) {
                listState.scrollToItem(0)
                return@LaunchedEffect
            }
            // 用实际行高定位，长句换行、首尾句以及大跨度快进都能对准中线。
            val target = active.coerceAtLeast(0)
            fun targetHeight() = listState.layoutInfo.visibleItemsInfo.find { it.index == target }?.size
            if (targetHeight() == null) listState.scrollToItem(target)
            val offset = (targetHeight() ?: 0) / 2
            if (target == 0) listState.scrollToItem(target, offset)
            else listState.animateScrollToItem(target, offset)
        }

        // 无时间戳的纯文本可以用遥控器进入后上下翻阅，左键回到控制区。
        val manualScroll = if (timed) Modifier else Modifier
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                val direction = when (event.key) {
                    Key.DirectionDown -> 1
                    Key.DirectionUp -> -1
                    else -> return@onPreviewKeyEvent false
                }
                if (event.type == KeyEventType.KeyDown) {
                    scope.launch {
                        listState.animateScrollBy(direction * listState.layoutInfo.viewportSize.height * 0.35f)
                    }
                }
                true
            }
            .focusable()

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().then(manualScroll).lyricFade(),
            contentPadding = PaddingValues(vertical = padding),
            verticalArrangement = Arrangement.spacedBy(21.dp)
        ) {
            itemsIndexed(lines) { index, text ->
                val current = index == active
                val emphasis = animateFloatAsState(
                    targetValue = if (current) 1f else 0f,
                    animationSpec = tween(280),
                    label = "Lyric emphasis"
                )
                val opacity = animateFloatAsState(
                    targetValue = when {
                        !timed -> if (focused) 1f else 0.76f
                        current -> 1f
                        abs(index - active) <= 1 -> 0.65f
                        else -> 0.43f
                    },
                    animationSpec = tween(280),
                    label = "Lyric opacity"
                )
                Row(
                    modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = opacity.value },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.width(30.dp)) {
                        if (current) {
                            Canvas(Modifier.size(17.dp)) {
                                listOf(0.32f, 0.8f, 0.52f, 1f, 0.36f).forEachIndexed { i, height ->
                                    val x = size.width * (i + 0.5f) / 5
                                    val half = height * size.height * 0.42f
                                    drawLine(
                                        VinylAccent,
                                        Offset(x, center.y - half), Offset(x, center.y + half),
                                        strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                    // 在绘制阶段缩放，避免逐帧改变字号导致相邻行重新折行、上下跳动。
                    Text(
                        text = text,
                        modifier = Modifier.graphicsLayer {
                            val scale = 0.76f + emphasis.value * 0.24f
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        },
                        color = if (!timed && focused) VinylAccent else VinylWhite,
                        fontSize = 27.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private fun Modifier.lyricFade() = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithCache {
    val mask = Brush.verticalGradient(
        0f to Color.Transparent, 0.21f to Color.Black,
        0.79f to Color.Black, 1f to Color.Transparent
    )
    onDrawWithContent {
        drawContent()
        drawRect(mask, blendMode = BlendMode.DstIn)
    }
}
