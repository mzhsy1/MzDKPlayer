/*
 * Copyright 2023 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.annotation.IntRange
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.Channel.Factory.CONFLATED
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.debounce
import org.mz.mzdkplayer.tool.logic.DpadActionPolicy

internal enum class VideoPanel(val shortcut: String? = null) {
    Settings,
    Video(DpadActionPolicy.VIDEO),
    IsoTitle,
    Audio(DpadActionPolicy.AUDIO),
    Subtitle(DpadActionPolicy.SUBTITLE),
    SubtitleTiming,
    Speed(DpadActionPolicy.SPEED),
    AspectRatio(DpadActionPolicy.ASPECT_RATIO),
    Danmaku(DpadActionPolicy.DANMAKU),
    Playlist(DpadActionPolicy.PLAYLIST),
    FinishAction
}

// 每次进入都是新的焦点范围，即便上一次关闭的动画尚未结束。
internal class PanelEntry(val page: VideoPanel, val returnTo: VideoPanel = VideoPanel.Video)

class VideoPlayerState internal constructor(
    @param:IntRange(from = 0)
    private val hideSeconds: Int,
    initiallyVisible: Boolean
) {
    private enum class Layer { Playback, Controls, Panel }
    private var layer by mutableStateOf(if (initiallyVisible) Layer.Controls else Layer.Playback)
    val controlsVisible get() = layer == Layer.Controls
    internal val panelVisible get() = layer == Layer.Panel
    // 当前面板只在 Layer.Panel 时接收按键，退场动画由 Compose 绘制最后一帧。
    internal var panel by mutableStateOf(PanelEntry(VideoPanel.Settings))
        private set
    internal var historyTipVisible by mutableStateOf(false)
        private set
    internal var exitPending by mutableStateOf(false)
        private set

    private val channel = Channel<Int>(CONFLATED)

    init {
        // 首次打开即开始倒计时，不依赖进度条能否拿到焦点。
        if (initiallyVisible) channel.trySend(hideSeconds)
    }

    fun showControls(seconds: Int = hideSeconds) {
        if (panelVisible) return
        exitPending = false
        layer = Layer.Controls
        channel.trySend(seconds)
    }

    fun hideControls() {
        if (controlsVisible) layer = Layer.Playback
    }

    internal fun showHistoryTip() {
        if (!panelVisible && !exitPending) historyTipVisible = true
    }

    internal fun hideHistoryTip() {
        historyTipVisible = false
    }

    internal fun openPanel(page: VideoPanel) {
        val returnTo = if (panelVisible) panel.page else VideoPanel.Video
        panel = PanelEntry(page, returnTo)
        historyTipVisible = false
        exitPending = false
        layer = Layer.Panel
    }

    internal fun onMenu() {
        if (panelVisible && panel.page == VideoPanel.Settings) {
            dismissOverlays()
        } else {
            openPanel(VideoPanel.Settings)
        }
    }

    internal fun activateShortcut(action: String) {
        if (panelVisible || controlsVisible) return
        if (DpadActionPolicy.isControls(action)) {
            showControls()
        } else {
            openPanel(VideoPanel.entries.firstOrNull { it.shortcut == action } ?: VideoPanel.Settings)
        }
    }

    internal fun dismissOverlays() {
        layer = Layer.Playback
        historyTipVisible = false
        exitPending = false
    }

    // 确认退出只在没有任何浮层时开始。第二次返回交给 NavHost。
    internal fun onBack() {
        if (panelVisible || controlsVisible || historyTipVisible) {
            dismissOverlays()
        } else {
            exitPending = true
        }
    }

    internal fun cancelExit() {
        exitPending = false
    }

    @OptIn(FlowPreview::class)
    suspend fun observe() {
        channel.consumeAsFlow()
            .debounce { it.toLong() * 1000 }
            .collect { hideControls() }
    }
}

@Composable
fun rememberVideoPlayerState(
    @IntRange(from = 0) hideSeconds: Int = 2,
    initiallyVisible: Boolean = true
): VideoPlayerState {
    val state = remember(hideSeconds, initiallyVisible) {
        VideoPlayerState(hideSeconds, initiallyVisible)
    }
    LaunchedEffect(state) { state.observe() }
    return state
}
