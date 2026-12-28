package org.mz.mzdkplayer.data.local


import androidx.room3.Entity
import androidx.room3.PrimaryKey

private val audioExtensions = setOf("mp3", "flac", "wav", "aac", "m4a", "ape")

@Entity(tableName = "media_history")
data class MediaHistoryEntity(
    @PrimaryKey
    val mediaUri: String, // 作为主键，与 MediaCacheEntity 的 videoUri 对应
    val fileName: String,
    val playbackPosition: Long,
    val mediaDuration: Long,
    val protocolName: String,
    val connectionName: String,
    val serverAddress: String,
    val timestamp: Long,
    val mediaType: String // "VIDEO" or "AUDIO"
) {
    // 旧版“最近访问”可能把音频回写成 VIDEO。只检查实际路径，以免误判 URL 参数。
    fun isAudioHistory(): Boolean {
        fun audioPath(path: String) = path.substringBefore('?').substringBefore('#')
            .substringAfterLast('.', "").lowercase() in audioExtensions
        return mediaType.equals("AUDIO", ignoreCase = true) || audioPath(fileName) || audioPath(mediaUri)
    }

    fun getPlaybackPercentage(): Int {
        if (mediaDuration <= 0) return 0
        return ((playbackPosition.toDouble() / mediaDuration) * 100).toInt().coerceIn(0, 100)
    }
}
