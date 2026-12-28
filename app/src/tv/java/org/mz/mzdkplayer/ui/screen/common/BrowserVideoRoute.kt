package org.mz.mzdkplayer.ui.screen.common

import org.mz.mzdkplayer.data.model.MediaItem

/**
 * [playbackPath] 与播放器共用，包含已编码的地址、协议、文件名和连接名。
 * 详情页按同一地址读取来源，类型和季集以保存的匹配结果为准。本地 NFO 可以没有外部 ID。
 */
internal fun browserVideoRoute(playbackPath: String, media: MediaItem?, hideDetails: Boolean): String =
    when {
        hideDetails || media == null -> "VideoPlayer/$playbackPath"
        media.isMovie -> "MovieDetails/$playbackPath/${media.id}"
        else -> "TVSeriesDetails/$playbackPath/${media.id}/${media.seasonNumber}/${media.episodeNumber}"
    }
