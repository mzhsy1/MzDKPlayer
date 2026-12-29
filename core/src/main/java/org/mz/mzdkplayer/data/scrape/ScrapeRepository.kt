package org.mz.mzdkplayer.data.scrape

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.data.local.MediaDao
import org.mz.mzdkplayer.data.model.MediaItem
import org.mz.mzdkplayer.data.repository.SettingsRepository
import org.mz.mzdkplayer.tool.logic.ScrapeSourcePolicy

/** 同一批扫描使用相同的来源。关闭自动刮削时预览只订阅 Room，不创建扫描任务。 */
internal data class ScrapeOptions(
    val source: String = ScrapeSourcePolicy.resolve(SettingsRepository.scrapeSourcePriority),
    val prioritizeNfo: Boolean = SettingsRepository.prioritizeLocalNfo,
) {
    fun needsScrape(cached: MediaCacheEntity?): Boolean =
        cached == null || (!cached.isDetailsLoaded && cached.tmdbId > 0 &&
            cached.source == MediaCacheEntity.SOURCE_TMDB && source == ScrapeSourcePolicy.TMDB)
}

internal class ScrapeRepository(
    private val dao: MediaDao,
    private val scraper: MediaScraper,
) {
    /** 已有匹配只按原 id 补详情，不能重新按文件名选第一条覆盖手动修正。 */
    suspend fun scrape(
        file: ScrapeTarget,
        cached: MediaCacheEntity?,
        options: ScrapeOptions,
    ): MediaCacheEntity? {
        if (!options.needsScrape(cached)) return cached
        if (cached != null) return complete(cached)
        val result = scraper.identify(file, options.source, options.prioritizeNfo) ?: return null
        currentCoroutineContext().ensureActive()
        return dao.saveScrapeIfUnchanged(null, result)
    }

    private suspend fun complete(cached: MediaCacheEntity): MediaCacheEntity? {
        val updated = scraper.complete(cached)
        if (updated == cached) return cached
        currentCoroutineContext().ensureActive()
        return dao.saveScrapeIfUnchanged(cached, updated)
    }

    /** 路由里的数字没有来源，缓存被删除或改配后不能把它当作 TMDB 编号。 */
    suspend fun details(uri: String, id: Int, type: String, session: ScrapeSession?): MediaCacheEntity? {
        val cached = dao.getMediaByUri(uri)?.takeIf { it.tmdbId == id && it.mediaType == type }
            ?: return null
        if (session == null) return cached
        // 关闭时即使只存了基本信息也可以打开。若期间被删除或改配，以最新记录为准。
        val result = session.runIfActive { complete(cached) } ?: dao.getMediaByUri(uri)
        return result?.takeIf { it.tmdbId == id && it.mediaType == type }
    }

    /** 只有明确的手动选择才可以替换已有匹配。TV 编辑页只携带 URI，连接信息从旧记录恢复。 */
    suspend fun rematch(
        uri: String,
        selected: MediaItem,
        season: Int,
        episode: Int,
        fileName: String,
        dataSourceType: String?,
        connectionName: String?,
    ): Boolean {
        val old = dao.getMediaByUri(uri)
        val file = ScrapeTarget(
            videoUri = uri,
            fileName = old?.fileName?.takeIf { it.isNotBlank() } ?: fileName,
            dataSourceType = old?.dataSourceType ?: dataSourceType ?: return false,
            connectionName = old?.connectionName ?: connectionName ?: return false,
        )
        val result = scraper.match(file, selected, season, episode) ?: return false
        currentCoroutineContext().ensureActive()
        dao.insertMedia(result)
        return true
    }
}
