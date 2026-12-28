package org.mz.mzdkplayer.ui.audioplayer.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.media3.exoplayer.ExoPlayer
import org.mz.mzdkplayer.data.model.AudioItem
import org.mz.mzdkplayer.viewmodel.AudioPlayerViewModel

@Composable
fun AudioPlaylistSidePanel(
    isVisible: Boolean,
    onVisibilityChange: (Boolean) -> Unit,
    audioPlayerViewModel: AudioPlayerViewModel,
    extraList: List<AudioItem>,
    exoPlayer: ExoPlayer,
    modifier: Modifier = Modifier
) {
    BackHandler(enabled = isVisible) { onVisibilityChange(false) }

    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 4 },
        exit = fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { it / 4 },
        modifier = modifier.fillMaxWidth(0.55f).fillMaxHeight()
    ) {
        val panelFocus = remember { FocusRequester() }
        val empty = extraList.isEmpty()
        LaunchedEffect(isVisible, empty) {
            if (isVisible && !audioPlayerViewModel.atpFocus) {
                panelFocus.requestFocus()
            }
        }
        Box(
            modifier = Modifier
                .onFocusChanged { audioPlayerViewModel.atpFocus = it.hasFocus }
                .focusProperties {
                    onExit = { if (isVisible) cancelFocusChange() }
                    onEnter = { if (!isVisible) cancelFocusChange() }
                }
                .focusGroup()
                .focusRequester(panelFocus)
                .focusable(enabled = empty)
        ) {
            AudioListPanel(
                selectedIndex = audioPlayerViewModel.selectedAtIndex,
                tracks = extraList,
                onSelect = { index ->
                    audioPlayerViewModel.selectedAtIndex = index
                    exoPlayer.seekTo(index, 0L)
                }
            )
        }
    }
}
