package org.mz.mzdkplayer.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.player.core.SameNameSubtitleLoader

@Composable
internal fun rememberSubtitleLoader(
    player: IMzPlayer,
    mediaUri: String,
    dataSourceType: String,
): SameNameSubtitleLoader = remember(player, mediaUri, dataSourceType) {
    SameNameSubtitleLoader(mediaUri, dataSourceType, player::addExternalSubtitles)
}

/** 切集、切换播放器或退出播放时取消尚未完成的手动扫描。 */
@Composable
internal fun SameNameSubtitleLoader.manualLoadAction(showMessage: (String) -> Unit): () -> Unit = key(this) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val action: () -> Unit = {
        scope.launch {
            if (isScanning) return@launch
            val count = load(automatic = false)
            val message = when {
                count == 0 -> context.getString(R.string.ui_label_no_new_subtitles)
                lastScanUsedFallback -> context.getString(R.string.ui_label_try_subtitle_links)
                else -> context.getString(R.string.ui_label_new_subtitles_found, count)
            }
            showMessage(message)
        }
    }
    action
}
