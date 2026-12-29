package org.mz.mzdkplayer.data.scrape

import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.mz.mzdkplayer.data.douban.DoubanScraper
import org.mz.mzdkplayer.data.douban.toMediaItem
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.data.model.MediaItem
import org.mz.mzdkplayer.data.repository.Resource
import org.mz.mzdkplayer.data.repository.TmdbRepository
import org.mz.mzdkplayer.di.AppContext
import org.mz.mzdkplayer.tool.logic.ScrapeSourcePolicy
import org.mz.mzdkplayer.tool.metadata.MediaInfoExtractorFormFileName
import org.mz.mzdkplayer.tool.metadata.NfoReader
import org.mz.mzdkplayer.tool.metadata.NfoTool

internal data class ScrapeTarget(
    val videoUri: String,
    val fileName: String,
    val dataSourceType: String,
    val connectionName: String,
)

/** 数据源只负责返回结果。自动、手动和补详情的写入策略由调用方决定。 */
internal class MediaScraper(
    private val tmdb: TmdbRepository,
    private val douban: DoubanScraper = DoubanScraper(),
    private val readNfo: suspend (ScrapeTarget) -> MediaCacheEntity? = { file ->
        NfoReader.readNfo(AppContext.require, file.videoUri, file.dataSourceType) {
            NfoTool.parseNfo(it, file.videoUri, file.dataSourceType, file.fileName, file.connectionName)
        }
    },
) {
    suspend fun search(
        query: String,
        isMovie: Boolean,
        source: String,
        year: String = "",
    ): Resource<List<MediaItem>> {
        currentCoroutineContext().ensureActive()
        val keyword = query.trim()
        if (keyword.isEmpty()) return Resource.Success(emptyList())
        val results = when {
            source == ScrapeSourcePolicy.DOUBAN ->
                Resource.Success(douban.search(keyword).mapNotNull { it.toMediaItem() })
            isMovie -> tmdb.searchMovies(keyword, year = year).mapResults { page ->
                page.results.map { it.toCandidate() }
            }
            else -> tmdb.searchTV(keyword, year = year).mapResults { page ->
                page.results.map { it.toCandidate() }
            }
        }
        // 列表以 id 作 key，过滤无效或重复的候选。
        return results.mapResults { items -> items.filter { it.id > 0 }.distinctBy { it.id } }
    }

    /** 仅在没有匹配时按文件名搜索，先读同名 NFO，再查唯一选中的在线源。 */
    suspend fun identify(file: ScrapeTarget, source: String, prioritizeNfo: Boolean): MediaCacheEntity? {
        currentCoroutineContext().ensureActive()
        if (prioritizeNfo) {
            try {
                readNfo(file)?.let { return it }
            } catch (_: IOException) {
                // 读取或关闭伴生文件失败，仍可查询选中的在线源。
            }
        }
        currentCoroutineContext().ensureActive()
        val info = MediaInfoExtractorFormFileName.extract(file.fileName)
        if (info.title.isBlank()) return null
        val tv = info.mediaType == "tv"
        val season = info.season.toIntOrNull() ?: 1
        val episode = info.episode.toIntOrNull() ?: 1
        if (source == ScrapeSourcePolicy.DOUBAN) {
            // 自动匹配沿用文件名的类型；手动点选则以豆瓣详情返回的类型为准。
            val subject = douban.scrape(info.title, info.year.toIntOrNull(), tv) ?: return null
            return subject.toEntity(file, tv, season, episode)
        }

        val results = search(info.title, !tv, source, info.year).dataOrNull() ?: return null
        val candidate = results.firstOrNull() ?: if (info.year.isNotEmpty()) {
            // 仅在带年份的搜索成功且没有候选时放宽年份，网络错误不重试。
            search(info.title, !tv, source).dataOrNull()?.firstOrNull()
        } else null
        return candidate?.let { match(file, it, season, episode) }
    }

    suspend fun match(
        file: ScrapeTarget,
        selected: MediaItem,
        season: Int,
        episode: Int,
    ): MediaCacheEntity? {
        currentCoroutineContext().ensureActive()
        if (selected.id <= 0) return null
        return when (selected.source) {
            MediaCacheEntity.SOURCE_DOUBAN -> {
                val subject = douban.fetchById(selected.id.toString(), !selected.isMovie) ?: return null
                subject.toEntity(file, subject.isTv, season, episode)
            }
            MediaCacheEntity.SOURCE_TMDB -> complete(selected.toEntity(file, season, episode))
            else -> null
        }
    }

    /** 只补缺失的字段。分集与整剧可独立失败，焦点切走时两条请求跟随父任务一起取消。 */
    suspend fun complete(media: MediaCacheEntity): MediaCacheEntity {
        currentCoroutineContext().ensureActive()
        if (media.source != MediaCacheEntity.SOURCE_TMDB || media.tmdbId <= 0) return media
        if (media.mediaType == "movie") {
            if (media.isDetailsLoaded) return media
            val details = tmdb.getMovieDetails(media.tmdbId).dataOrNull() ?: return media
            return media.withMovie(details)
        }
        return coroutineScope {
            val series = if (!media.isDetailsLoaded) {
                async { tmdb.getTVSeriesDetails(media.tmdbId).dataOrNull() }
            } else null
            val episode = if (media.episodeName == null && media.seasonNumber >= 0 && media.episodeNumber > 0) {
                async {
                    tmdb.getTVEpisodeDetails(media.tmdbId, media.seasonNumber, media.episodeNumber).dataOrNull()
                }
            } else null
            val updated = series?.await()?.let { media.withSeries(it) } ?: media
            episode?.await()?.let { updated.withEpisode(it) } ?: updated
        }
    }
}

private fun <T> Resource<T>.dataOrNull(): T? = (this as? Resource.Success)?.data

private inline fun <T, R> Resource<T>.mapResults(transform: (T) -> R): Resource<R> = when (this) {
    is Resource.Success -> Resource.Success(transform(data))
    is Resource.Error -> this
    Resource.Loading -> Resource.Loading
}
