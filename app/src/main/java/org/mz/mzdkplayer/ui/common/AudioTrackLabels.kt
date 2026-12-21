package org.mz.mzdkplayer.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.player.core.MzBasicTrack
import org.mz.mzdkplayer.tool.logic.AudioTrackText
import org.mz.mzdkplayer.tool.logic.audioTrackTexts

@Composable
internal fun audioTrackLabels(tracks: List<MzBasicTrack>): List<AudioTrackText> {
    val resources = LocalResources.current
    val locale = LocalLocale.current.platformLocale
    return remember(tracks, locale) {
        audioTrackTexts(
            tracks, locale,
            offLabel = resources.getString(R.string.ui_label_audio_off),
            trackLabel = { resources.getString(R.string.ui_label_audio_track_number, it) },
            channelLabel = { resources.getString(R.string.ui_label_audio_channels, it) },
        )
    }
}
