package org.mz.mzdkplayer.player.vlc

/**
 * 部分 M2TS 文件的播放器使用 PID 选轨，但媒体元数据以全部流的序号为 ID。
 * 仅在两套 ID 完全不相交且音轨能一一对应时，才按音频流顺序关联。
 */
internal fun <T> vlcAudioMetadataByTrackId(
    mediaUri: String,
    descriptionIds: List<Int>,
    mediaTracks: Map<Int, T>,
    isAudio: (T) -> Boolean,
): Map<Int, T> {
    val audio = mediaTracks.filterValues(isAudio)
    val path = mediaUri.substringBefore('?').substringBefore('#')
    if (!path.endsWith(".m2ts", ignoreCase = true)) return audio

    val selectable = descriptionIds.filter { it != -1 }
    if (selectable.size != audio.size || selectable.distinct().size != selectable.size ||
        selectable.any { it in mediaTracks } ||
        mediaTracks.keys.withIndex().any { (index, id) -> id != index }
    ) return audio

    return selectable.zip(audio.values).toMap()
}
