package org.mz.mzdkplayer.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.data.local.MediaDao
import org.mz.mzdkplayer.data.model.MediaItem
import org.mz.mzdkplayer.data.model.MovieDetails
import org.mz.mzdkplayer.data.model.TVEpisode
import org.mz.mzdkplayer.data.model.TVSeriesDetails
import org.mz.mzdkplayer.data.repository.Resource
import org.mz.mzdkplayer.data.repository.SettingsRepository
import org.mz.mzdkplayer.data.repository.TmdbRepository
import org.mz.mzdkplayer.data.scrape.MediaScraper
import org.mz.mzdkplayer.data.scrape.ScrapeOptions
import org.mz.mzdkplayer.data.scrape.ScrapeRepository
import org.mz.mzdkplayer.data.scrape.ScrapeTarget
import org.mz.mzdkplayer.data.scrape.episodeDetails
import org.mz.mzdkplayer.data.scrape.movieDetails
import org.mz.mzdkplayer.data.scrape.seriesDetails
import org.mz.mzdkplayer.tool.logic.ScrapeSourcePolicy

class MovieViewModel(repository: TmdbRepository, private val mediaDao: MediaDao) : ViewModel() {
    private val scraper = MediaScraper(repository)
    private val library = ScrapeRepository(mediaDao, scraper)

    data class FocusedMoviePreview(val uri: String, val result: Resource<MediaItem?>)

    private val _focusedMovie = MutableStateFlow<FocusedMoviePreview?>(null)
    val focusedMovie = _focusedMovie.asStateFlow()

    fun focusedMediaFor(uri: String): MediaItem? {
        val preview = focusedMovie.value?.takeIf { it.uri == uri }
        return (preview?.result as? Resource.Success)?.data
    }

    fun clearFocusedMovie() {
        _focusedMovie.value = null
    }

    /** 跟随浏览页的 LaunchedEffect 取消。焦点停留期间只触发一次刮削，批量入库也会刷新预览。 */
    suspend fun observeFocusedMovie(
        fileName: String,
        videoUri: String,
        dataSourceType: String,
        connectionName: String,
        autoScrape: Boolean,
    ) {
        val file = ScrapeTarget(videoUri, fileName, dataSourceType, connectionName)
        val session = if (autoScrape) SettingsRepository.scrapeSession else null
        var attempted = false
        try {
            mediaDao.observeMedia(videoUri).distinctUntilChanged().collectLatest { cached ->
                _focusedMovie.value = FocusedMoviePreview(videoUri, Resource.Success(cached?.toMediaItem()))
                if (attempted || session == null) return@collectLatest
                val options = ScrapeOptions()
                if (!options.needsScrape(cached)) return@collectLatest
                attempted = true
                val saved = session.runIfActive {
                    if (cached == null) {
                        _focusedMovie.value = FocusedMoviePreview(videoUri, Resource.Loading)
                        delay(500)
                    }
                    withContext(Dispatchers.IO) { library.scrape(file, cached, options) }
                } ?: cached
                _focusedMovie.value = FocusedMoviePreview(videoUri, Resource.Success(saved?.toMediaItem()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "读取媒体预览失败", e)
            _focusedMovie.value = FocusedMoviePreview(videoUri, Resource.Error("无法读取媒体信息", e))
        }
    }

    private val _movieDeResults = MutableStateFlow<Resource<MovieDetails>>(Resource.Loading)
    val movieDeResults = _movieDeResults.asStateFlow()
    private val _tvSeriesResults = MutableStateFlow<Resource<TVSeriesDetails>>(Resource.Loading)
    val tvSeriesResults = _tvSeriesResults.asStateFlow()
    private val _tvEpisodeResults = MutableStateFlow<Resource<TVEpisode>>(Resource.Loading)
    val tvEpisodeResults = _tvEpisodeResults.asStateFlow()

    suspend fun getMovieDetailsWithCache(movieId: Int, videoUri: String) {
        _movieDeResults.value = Resource.Loading
        val session = SettingsRepository.scrapeSession
        val movie = ioOrNull { library.details(videoUri, movieId, "movie", session) }
        _movieDeResults.value = if (movie != null) Resource.Success(movie.movieDetails())
        else Resource.Error("无法读取电影信息")
    }

    suspend fun getTVDetailsWithCache(seriesId: Int, videoUri: String) {
        _tvSeriesResults.value = Resource.Loading
        _tvEpisodeResults.value = Resource.Loading
        val session = SettingsRepository.scrapeSession
        val tv = ioOrNull { library.details(videoUri, seriesId, "tv", session) }
        _tvSeriesResults.value = if (tv != null) Resource.Success(tv.seriesDetails())
        else Resource.Error("无法读取剧集信息")
        val episode = tv?.episodeDetails()
        _tvEpisodeResults.value = if (episode != null) Resource.Success(episode)
        else Resource.Error("无单集信息")
    }

    data class ScanProgress(val scanning: Boolean = false, val completed: Int = 0, val total: Int = 0)

    private val _scan = MutableStateFlow(ScanProgress())
    val scan = _scan.asStateFlow()
    private var scanJob: Job? = null

    /** 递归枚举目录也属于扫描，在读取第一个目录前就纳入总开关。 */
    fun launchVideoScan(scope: CoroutineScope, block: suspend CoroutineScope.() -> Unit) {
        SettingsRepository.scrapeSession?.launchIn(scope, block = block)
    }

    /** 进度以处理完的文件数计，跳过缓存命中项时不额外等待。 */
    fun batchScrapeVideoInfo(
        videoList: List<Pair<String, String>>,
        dataSourceType: String,
        connectionName: String,
    ): Boolean {
        val session = SettingsRepository.scrapeSession ?: return false
        val targets = videoList.filter { it.second.isNotBlank() }.distinctBy { it.second }
        val start = ScanProgress(scanning = true, total = targets.size)
        if (targets.isEmpty() || !_scan.compareAndSet(ScanProgress(), start)) return false

        scanJob = session.launchIn(viewModelScope, Dispatchers.IO) {
            val options = ScrapeOptions()
            var attempted = false
            var failed = 0
            for ((index, target) in targets.withIndex()) {
                currentCoroutineContext().ensureActive()
                val (name, uri) = target
                try {
                    val cached = mediaDao.getMediaByUri(uri)
                    if (options.needsScrape(cached)) {
                        if (attempted) delay(1_500)
                        attempted = true
                        val file = ScrapeTarget(uri, name, dataSourceType, connectionName)
                        if (library.scrape(file, cached, options) == null) failed++
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failed++
                    Log.w(TAG, "刮削第 ${index + 1} 个文件失败", e)
                }
                _scan.value = start.copy(completed = index + 1)
            }
            Log.d(TAG, "[SCRAPE] 完成 ${targets.size} 个文件，失败 $failed，来源 ${options.source}")
        }.also { job -> job.invokeOnCompletion { _scan.value = ScanProgress() } }
        return true
    }

    private val _manualSearchResults =
        MutableStateFlow<Resource<List<MediaItem>>>(Resource.Success(emptyList()))
    val manualSearchResults = _manualSearchResults.asStateFlow()
    private var manualSearchJob: Job? = null

    fun defaultSearchSource(): String = ScrapeSourcePolicy.resolve(SettingsRepository.scrapeSourcePriority)

    fun searchMediaManual(query: String, isMovie: Boolean, source: String) {
        manualSearchJob?.cancel()
        val session = SettingsRepository.scrapeSession
        if (session == null) {
            _manualSearchResults.value = Resource.Success(emptyList())
            return
        }
        _manualSearchResults.value = Resource.Loading
        // 在主线程发布结果。切换来源后，旧请求即使晚返回也不能再更新候选列表。
        manualSearchJob = viewModelScope.launch {
            _manualSearchResults.value = session.runIfActive {
                ioOrNull { scraper.search(query, isMovie, source) } ?: Resource.Error("搜索失败")
            } ?: Resource.Success(emptyList())
        }
    }

    suspend fun updateMediaMapping(
        videoUri: String,
        selectedMedia: MediaItem,
        seasonNumber: Int,
        episodeNumber: Int,
        originalFileName: String,
        dataSourceType: String? = null,
        connectionName: String? = null,
    ): Boolean = SettingsRepository.scrapeSession?.runIfActive {
        ioOrNull {
            library.rematch(
                videoUri, selectedMedia, seasonNumber, episodeNumber,
                originalFileName, dataSourceType, connectionName,
            )
        }
    } ?: false

    fun clearMediaLibrary() {
        viewModelScope.launch {
            scanJob?.cancel()
            scanJob?.join()
            ioOrNull { mediaDao.clearAllMediaCache() }
        }
    }

    private suspend fun <T> ioOrNull(action: suspend () -> T): T? = try {
        withContext(Dispatchers.IO) { action() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        Log.w(TAG, "媒体库操作失败", e)
        null
    }

    private companion object {
        const val TAG = "MovieViewModel"
    }
}
