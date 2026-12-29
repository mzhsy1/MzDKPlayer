package org.mz.mzdkplayer.data

import android.net.Uri
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingSource
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mz.mzdkplayer.data.local.AppDatabase
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.data.local.MediaCacheEntity.Companion.SOURCE_DOUBAN
import org.mz.mzdkplayer.data.local.MediaCacheEntity.Companion.SOURCE_TMDB
import org.mz.mzdkplayer.data.repository.Resource
import org.mz.mzdkplayer.data.repository.SettingsRepository
import org.mz.mzdkplayer.data.repository.TmdbRepository
import org.mz.mzdkplayer.tool.logic.ScrapeSourcePolicy
import org.mz.mzdkplayer.tool.metadata.NfoTool
import org.mz.mzdkplayer.viewmodel.MediaMetaViewModel
import org.mz.mzdkplayer.viewmodel.MovieViewModel
import org.mz.mzdkplayer.viewmodel.SettingsViewModel
import java.io.File

class MediaScrapeDatabaseTest {
    private val db = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext, AppDatabase::class.java,
    ).setDriver(AndroidSQLiteDriver()).build()
    private val dao = db.mediaDao()

    @After
    fun close() = db.close()

    @Test
    fun lateResultsCannotUndoRematchOrRestoreDeletedRecord() = runBlocking {
        val initial = media("a")
        val details = initial.copy(isDetailsLoaded = true)
        val corrected = initial.copy(tmdbId = 42, title = "手动匹配")
        dao.saveScrapeIfUnchanged(null, initial)
        assertEquals(initial, dao.getMediaByUri("a"))
        dao.insertMedia(corrected)
        assertEquals(corrected, dao.saveScrapeIfUnchanged(initial, details))
        assertEquals(corrected, dao.saveScrapeIfUnchanged(null, initial))
        assertEquals(corrected, dao.getMediaByUri("a"))

        dao.clearAllMediaCache()
        assertNull(dao.saveScrapeIfUnchanged(corrected, details))
        assertNull(dao.getMediaByUri("a"))
    }

    @Test
    fun libraryAndVersionListsSeparateMissingIdsAndDifferentSources() = runBlocking {
        for (type in listOf("movie", "tv")) {
            val local = media("$type-a", type, id = 0)
            val online = media("$type-b", type)
            val rows = listOf(
                local, local.copy(videoUri = "$type-c"),
                online, online.copy(videoUri = "$type-d", source = SOURCE_DOUBAN),
            )
            dao.insertAll(rows)
            val library = if (type == "movie") dao.getMoviesPaged() else dao.getTVSeriesPaged()
            val page = library.load(PagingSource.LoadParams.Refresh(null, 20, false))
            check(page is PagingSource.LoadResult.Page)
            assertEquals(rows.toSet(), page.data.toSet())
            for (row in rows) {
                val versions = if (type == "movie") {
                    dao.getMovieVersions(row.tmdbId, row.source, row.videoUri)
                } else {
                    dao.getEpisodesForSeries(row.tmdbId, row.source, row.videoUri)
                }
                assertEquals(listOf(row), versions)
            }
        }
    }

    @Test
    fun largeDirectoryObservesWritesInTheLastBatch() = runBlocking {
        val uris = (1..1_100).map { "file:///$it.mkv" }
        val first = media(uris.first())
        val last = media(uris.last())
        dao.insertMedia(first)
        val snapshots = withTimeout(10_000) {
            MediaMetaViewModel(dao).observeMany(uris)
                .onEach { if (it.size == 1) dao.insertMedia(last) }
                .take(2).toList()
        }
        assertEquals(mapOf(first.videoUri to first), snapshots.first())
        assertEquals(mapOf(first.videoUri to first, last.videoUri to last), snapshots.last())
    }

    @Test
    fun readOnlyPreviewFollowsCorrectionsAndOpensOfflineSpecials() = runBlocking {
        val uri = "file:///demo.mkv"
        val partial = media(uri)
        dao.insertMedia(partial)
        val model = MovieViewModel(TmdbRepository(service = { throw AssertionError("Unexpected TMDB request") }), dao)
        val special = checkNotNull(NfoTool.parseNfo(
            """<episodedetails><title>花絮</title><showtitle>剧集</showtitle>
               <season>0</season><episode>3</episode></episodedetails>""".byteInputStream(),
            uri, "LOCAL", "demo.mkv", "本地",
        ))
        withTimeout(10_000) {
            val preview = launch { model.observeFocusedMovie("demo.mkv", uri, "LOCAL", "本地", autoScrape = false) }
            model.focusedMovie.first { model.focusedMediaFor(uri)?.id == partial.tmdbId }
            dao.insertMedia(special)
            model.focusedMovie.first { model.focusedMediaFor(uri)?.id == 0 }
            assertEquals(special.toMediaItem(), model.focusedMediaFor(uri))
            preview.cancelAndJoin()
        }
        model.getTVDetailsWithCache(0, uri)
        assertEquals("剧集", (model.tvSeriesResults.value as Resource.Success).data.name)
        assertEquals("花絮", (model.tvEpisodeResults.value as Resource.Success).data.name)
        assertEquals(special, dao.getMediaByUri(uri))
    }

    @Test
    fun masterSwitchKeepsPartialCacheAndBlocksAllScrapeEntries() = runBlocking {
        val settings = SettingsViewModel()
        val initial = settings.uiState.value
        val movie = media("cached.mkv")
        val series = media("series.mkv", "tv").copy(seasonNumber = 1, episodeNumber = 2)
        dao.insertAll(listOf(movie, series))
        val model = MovieViewModel(TmdbRepository(service = { throw AssertionError("Unexpected TMDB request") }), dao)
        try {
            settings.toggleScrapingEnabled(false)
            assertFalse(settings.uiState.value.scrapingEnabled)
            assertFalse(SettingsRepository.scrapingEnabledFlow.value)
            assertFalse(model.batchScrapeVideoInfo(listOf("new.mkv" to "new"), "WEBDAV", "test"))
            model.launchVideoScan(this) { throw AssertionError("Unexpected folder scan") }
            model.searchMediaManual("cached", true, ScrapeSourcePolicy.TMDB)
            assertTrue((model.manualSearchResults.value as Resource.Success).data.isEmpty())
            assertFalse(model.updateMediaMapping(movie.videoUri, series.toMediaItem(), 1, 2, movie.fileName))
            model.getMovieDetailsWithCache(movie.tmdbId, movie.videoUri)
            model.getTVDetailsWithCache(series.tmdbId, series.videoUri)
            assertEquals(movie.title, (model.movieDeResults.value as Resource.Success).data.title)
            assertEquals(series.title, (model.tvSeriesResults.value as Resource.Success).data.name)
            withTimeout(5_000) {
                val preview = launch {
                    model.observeFocusedMovie(movie.fileName, movie.videoUri, "LOCAL", "test", autoScrape = true)
                }
                model.focusedMovie.first { model.focusedMediaFor(movie.videoUri) == movie.toMediaItem() }
                preview.cancelAndJoin()
            }
            assertEquals(movie, dao.getMediaByUri(movie.videoUri))
            assertEquals(series, dao.getMediaByUri(series.videoUri))
            assertNull(dao.getMediaByUri("new"))
            settings.toggleScrapingEnabled(true)
            assertEquals(initial.copy(scrapingEnabled = true), settings.uiState.value)
        } finally {
            settings.toggleScrapingEnabled(initial.scrapingEnabled)
            settings.viewModelScope.cancel()
        }
    }

    @Test
    fun stoppingBatchPreservesCompletedNfoAndSkipsTheRest() = runBlocking {
        val initial = SettingsRepository.scrapingEnabled
        val originalNfo = SettingsRepository.prioritizeLocalNfo
        val originalSource = SettingsRepository.scrapeSourcePriority
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val files = List(2) { File.createTempFile("scrape", ".nfo", cache) }
        val model = MovieViewModel(TmdbRepository(service = { throw AssertionError("Unexpected TMDB request") }), dao)
        try {
            val videos = files.mapIndexed { index, nfo ->
                nfo.writeText("<movie><title>Movie $index</title></movie>")
                val video = File(cache, nfo.nameWithoutExtension + ".mkv")
                video.name to Uri.fromFile(video).toString()
            }
            SettingsRepository.scrapingEnabled = true
            SettingsRepository.prioritizeLocalNfo = true
            SettingsRepository.scrapeSourcePriority = ScrapeSourcePolicy.TMDB
            withTimeout(5_000) {
                assertTrue(model.batchScrapeVideoInfo(videos, "LOCAL", "test"))
                model.scan.first { it.completed == 1 }
                SettingsRepository.scrapingEnabled = false
                SettingsRepository.scrapingEnabled = true
                model.scan.first { !it.scanning }
                assertEquals("Movie 0", dao.getMediaByUri(videos[0].second)?.title)
                assertNull(dao.getMediaByUri(videos[1].second))
            }
        } finally {
            model.viewModelScope.cancel()
            SettingsRepository.prioritizeLocalNfo = originalNfo
            SettingsRepository.scrapeSourcePriority = originalSource
            SettingsRepository.scrapingEnabled = initial
            files.forEach { it.delete() }
        }
    }

    @Test
    fun rapidOffOnCancelsScansFromDifferentPages() = runBlocking {
        val initial = SettingsRepository.scrapingEnabled
        try {
            SettingsRepository.scrapingEnabled = true
            withTimeout(5_000) {
                val starts = List(2) { CompletableDeferred<Unit>() }
                val stops = List(2) { CompletableDeferred<Unit>() }
                starts.forEachIndexed { index, started ->
                    MovieViewModel(TmdbRepository(), dao).launchVideoScan(this) {
                        started.complete(Unit)
                        try {
                            awaitCancellation()
                        } finally {
                            stops[index].complete(Unit)
                        }
                    }
                }
                starts.forEach { it.await() }
                SettingsRepository.scrapingEnabled = false
                SettingsRepository.scrapingEnabled = true
                stops.forEach { it.await() }
            }
        } finally {
            SettingsRepository.scrapingEnabled = initial
        }
    }

    private fun media(uri: String, type: String = "movie", id: Int = 7) = MediaCacheEntity(
        videoUri = uri, dataSourceType = "LOCAL", fileName = uri, connectionName = "测试",
        tmdbId = id, mediaType = type, title = uri, overview = "", posterPath = null,
        backdropPath = null, releaseDate = null, voteAverage = 0.0, groupKey = "${type}_$id",
        source = SOURCE_TMDB,
    )
}
