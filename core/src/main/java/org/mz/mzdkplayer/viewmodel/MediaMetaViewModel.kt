package org.mz.mzdkplayer.viewmodel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.data.local.MediaDao

/** 按页面订阅 Room，播放、详情和目录各自取消订阅，不共用可被上一页覆盖的结果。 */
class MediaMetaViewModel(private val mediaDao: MediaDao) : ViewModel() {
    fun observe(videoUri: String): Flow<MediaCacheEntity?> =
        if (videoUri.isBlank()) flowOf(null)
        else mediaDao.observeMedia(videoUri).distinctUntilChanged().catch { emit(null) }

    fun observeMany(videoUris: List<String>): Flow<Map<String, MediaCacheEntity>> {
        // 老版本系统 SQLite 单条语句最多绑定 999 个参数。
        val groups = videoUris.filter { it.isNotBlank() }.distinct().chunked(900)
        if (groups.isEmpty()) return flowOf(emptyMap())
        return combine(groups.map(mediaDao::observeMediaByUris)) { batches ->
            buildMap { batches.forEach { batch -> batch.associateByTo(this) { it.videoUri } } }
        }.distinctUntilChanged().catch { emit(emptyMap()) }.flowOn(Dispatchers.Default)
    }
}
