package org.mz.mzdkplayer.ui.audioplayer.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import org.mz.mzdkplayer.R

@Composable
internal fun AudioPlayerControls(
    player: Player,
    isPlaying: Boolean,
    currentPositionProvider: () -> Long,
    durationMs: Long,
    playFocus: FocusRequester,
    onShowQueue: () -> Unit
) {
    val togglePlayback = {
        if (isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
            player.play()
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AudioPlayerProgressBar(
            currentPositionProvider = currentPositionProvider,
            durationMs = durationMs,
            onStep = { direction ->
                if (durationMs > 0 && player.isCurrentMediaItemSeekable) {
                    val target = player.currentPosition + direction * (durationMs / 10)
                    player.seekTo(target.coerceIn(0L, durationMs))
                }
            },
            onTogglePlayback = togglePlayback
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaybackModeButton(player)
            AudioPlayerControlsIcon(
                icon = R.drawable.skipprevious,
                contentDescription = stringResource(R.string.phone_audio_previous),
                onClick = { player.seekToPreviousMediaItem() }
            )
            AudioPlayerControlsIcon(
                icon = if (isPlaying) R.drawable.baseline_pause_24 else R.drawable.baseline_play_arrow_24,
                contentDescription = stringResource(if (isPlaying) R.string.ui_label_pause else R.string.ui_label_play),
                modifier = Modifier.focusRequester(playFocus),
                primary = true,
                onClick = togglePlayback
            )
            AudioPlayerControlsIcon(
                icon = R.drawable.skipnext,
                contentDescription = stringResource(R.string.phone_audio_next),
                onClick = { player.seekToNextMediaItem() }
            )
            AudioPlayerControlsIcon(
                icon = R.drawable.queuemusic,
                contentDescription = stringResource(R.string.ui_label_playlist),
                secondary = true,
                onClick = onShowQueue
            )
        }
    }
}

@Composable
private fun PlaybackModeButton(player: Player) {
    var shuffle by remember(player) { mutableStateOf(player.shuffleModeEnabled) }
    var repeat by remember(player) { mutableIntStateOf(player.repeatMode) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                shuffle = shuffleModeEnabled
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                repeat = repeatMode
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    val (icon, description) = when {
        shuffle -> R.drawable.shufflepaly to R.string.audio_mode_shuffle
        repeat == Player.REPEAT_MODE_ONE -> R.drawable.repeatone to R.string.audio_mode_repeat_one
        repeat == Player.REPEAT_MODE_ALL -> R.drawable.repeatlist to R.string.audio_mode_repeat_all
        else -> R.drawable.listsx to R.string.audio_mode_order
    }
    AudioPlayerControlsIcon(
        icon = icon,
        contentDescription = stringResource(description),
        secondary = true,
        onClick = {
            when {
                shuffle -> player.shuffleModeEnabled = false
                repeat == Player.REPEAT_MODE_OFF -> player.repeatMode = Player.REPEAT_MODE_ONE
                repeat == Player.REPEAT_MODE_ONE -> player.repeatMode = Player.REPEAT_MODE_ALL
                else -> {
                    player.repeatMode = Player.REPEAT_MODE_OFF
                    player.shuffleModeEnabled = true
                }
            }
        }
    )
}
