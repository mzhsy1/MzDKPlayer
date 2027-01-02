package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.kuaishou.akdanmaku.DanmakuConfig
import com.kuaishou.akdanmaku.data.DanmakuItemData
import com.kuaishou.akdanmaku.ext.RETAINER_AKDANMAKU
import com.kuaishou.akdanmaku.ui.DanmakuPlayer
import com.kuaishou.akdanmaku.ui.DanmakuView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.danmaku.pushDanmakuConfig
import org.mz.mzdkplayer.danmaku.toDanmakuItems
import org.mz.mzdkplayer.data.model.DanmakuScreenRatio
import org.mz.mzdkplayer.data.model.DanmakuSettings
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.ui.common.rememberDanmakuLoaded
import org.mz.mzdkplayer.ui.common.rememberDanmakuRenderer
import kotlin.math.abs

@Composable
internal fun AkDanmakuPlayer(
    mediaUri: String,
    dataSourceType: String,
    player: IMzPlayer,
    isPlaying: Boolean,
    playbackSpeed: Float,
    settings: DanmakuSettings,
) {
    val renderer = rememberDanmakuRenderer(mediaUri, dataSourceType)
    var items by remember(renderer) { mutableStateOf<List<DanmakuItemData>?>(null) }
    rememberDanmakuLoaded(
        renderer, mediaUri, dataSourceType, settings.isSwitchEnabled,
        toItems = { it.toDanmakuItems(danmakuOriginMs, legacyFixedModes = false) },
        onLoaded = { items = it },
    )
    val display = remember(renderer) { DanmakuDisplay(renderer) }
    key(renderer) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                DanmakuView(context).apply {
                    renderer.bindView(this)
                    addOnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
                        if (r - l != oldR - oldL || b - t != oldB - oldT) display.onResize()
                    }
                }
            }
        )
    }

    var ready by remember(renderer) { mutableStateOf(false) }
    LaunchedEffect(renderer, items, settings.selectedTypes, settings.blockedWords, settings.mergeDuplicates) {
        val loaded = items ?: return@LaunchedEffect
        val hidden = withContext(Dispatchers.Default) { hiddenDanmaku(loaded, settings) }
        display.updateFilter(hidden)
        ready = true
    }
    val enabled = settings.isSwitchEnabled && ready
    LaunchedEffect(display, settings, enabled) {
        display.applySettings(settings, enabled)
    }

    // 滚动速度只改变横穿屏幕的时长。时钟跟随视频倍速，快进、回退和缓冲后重新对齐。
    LaunchedEffect(renderer, player, enabled, isPlaying, playbackSpeed, settings.timeOffsetMs) {
        if (!enabled) {
            renderer.pause()
            return@LaunchedEffect
        }
        renderer.updatePlaySpeed(playbackSpeed)
        renderer.start()
        renderer.seekTo(danmakuClockMs(player.currentPosition, settings.timeOffsetMs))
        if (!isPlaying) renderer.pause()
        while (isActive) {
            delay(300)
            val target = danmakuClockMs(player.currentPosition, settings.timeOffsetMs)
            if (abs(renderer.getCurrentTimeMs() - target) > 400) {
                renderer.seekTo(target)
                // akdanmaku 的 seekTo 会重新启动时钟。
                if (!isPlaying) renderer.pause()
            }
        }
    }
}

private class DanmakuDisplay(private val renderer: DanmakuPlayer) {
    private val filter = TvDanmakuFilter()
    private var config = DanmakuConfig(visibility = false, dataFilter = listOf(filter))
        .also { renderer.updateConfig(it) }
    private var normalDurationMs = config.rollingDurationMs
    private var speedPercent = 100

    // akdanmaku 在 View 尺寸改变时会按屏宽和密度重算并覆盖滚动时长。
    fun onResize() {
        normalDurationMs = config.rollingDurationMs
        update(config.copy(rollingDurationMs = rollingDurationMs(normalDurationMs, speedPercent)))
    }

    fun updateFilter(hidden: Set<DanmakuItemData>) {
        filter.hidden = hidden
        update(config.copy(), filterChanged = true)
    }

    fun applySettings(settings: DanmakuSettings, enabled: Boolean) {
        speedPercent = settings.scrollSpeedPercent
        update(
            config.copy(
                // 当前 AAR 的 Bilibili 策略未标记底部弹幕可见。
                retainerPolicy = RETAINER_AKDANMAKU,
                visibility = enabled,
                screenPart = DanmakuScreenRatio.fromDisplayName(settings.selectedRatio).ratioValue,
                textSizeScale = settings.fontSize / 100f,
                alpha = settings.transparency / 100f,
                rollingDurationMs = rollingDurationMs(normalDurationMs, speedPercent),
                durationMs = if (settings.fixedDurationSeconds == 0) {
                    DanmakuConfig.DEFAULT_DURATION
                } else {
                    settings.fixedDurationSeconds * 1000L
                },
            )
        )
    }

    private fun update(next: DanmakuConfig, filterChanged: Boolean = false) {
        if (!filterChanged && next == config) return
        if (filterChanged || next.rollingDurationMs != config.rollingDurationMs || next.durationMs != config.durationMs) {
            next.updateLayout()
            next.updateRetainer()
        }
        renderer.pushDanmakuConfig(next, config.screenPart)
        config = next
    }
}
