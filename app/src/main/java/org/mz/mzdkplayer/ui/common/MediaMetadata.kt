package org.mz.mzdkplayer.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.viewmodel.MediaMetaViewModel

/** URI 改变时立即丢弃旧值，查询结果只属于当前页面。 */
@Composable
internal fun MediaMetaViewModel.rememberMedia(videoUri: String): MediaCacheEntity? = key(videoUri) {
    remember(this, videoUri) { observe(videoUri) }.collectAsState(initial = null).value
}
