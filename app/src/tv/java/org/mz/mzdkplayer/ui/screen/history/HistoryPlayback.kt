package org.mz.mzdkplayer.ui.screen.history

import androidx.navigation.NavController
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.local.MediaHistoryEntity
import org.mz.mzdkplayer.tool.Tools.toBase64

internal fun MediaHistoryEntity.audioResumeMs(): Long =
    if (playbackPosition > 0 && playbackPosition < mediaDuration * 0.95) playbackPosition else 0L

internal fun NavController.openHistory(record: MediaHistoryEntity) {
    val protocol = when (record.protocolName.uppercase()) {
        "本地文件", "FILE", "LOCAL" -> "LOCAL"
        else -> record.protocolName
    }
    val name = record.fileName.ifBlank {
        record.mediaUri.substringBefore('?').substringAfterLast('/').ifBlank {
            context.getString(R.string.ui_label_unknown_filename)
        }
    }
    val connection = record.connectionName.ifBlank {
        if (protocol == "LOCAL") context.getString(R.string.ui_label_local_files) else protocol
    }
    val path = "${record.mediaUri.toBase64()}/$protocol/${name.toBase64()}/${connection.toBase64()}"
    if (record.isAudioHistory()) {
        // 历史项按 URI 在队列中定位，不能沿用上一次播放的下标。
        navigate("AudioPlayer/$path/history?startMs=${record.audioResumeMs()}")
    } else {
        navigate("VideoPlayer/$path")
    }
}
