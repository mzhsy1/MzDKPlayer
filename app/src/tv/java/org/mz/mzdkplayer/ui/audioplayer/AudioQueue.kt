package org.mz.mzdkplayer.ui.audioplayer

import org.mz.mzdkplayer.data.model.AudioItem

internal data class AudioQueue(val tracks: List<AudioItem>, val index: Int)

/** 文件列表提供下标，历史入口只知道曲目。未命中时临时单曲播放，不覆盖已保存的队列。 */
internal fun resolveAudioQueue(track: AudioItem, index: Int?, playlist: List<AudioItem>): AudioQueue {
    val selected = index?.takeIf { it in playlist.indices }
        ?: playlist.indexOfFirst { it.uri == track.uri && it.dataSourceType == track.dataSourceType }
    return if (selected >= 0) AudioQueue(playlist, selected) else AudioQueue(listOf(track), 0)
}
