package org.mz.mzdkplayer.data

import androidx.paging.PagingSource
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.platform.app.InstrumentationRegistry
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
import org.junit.Assert.assertNull
import org.junit.Test
import org.mz.mzdkplayer.data.local.AppDatabase
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.data.local.MediaCacheEntity.Companion.SOURCE_DOUBAN
import org.mz.mzdkplayer.data.local.MediaCacheEntity.Companion.SOURCE_TMDB
import org.mz.mzdkplayer.data.repository.Resource
import org.mz.mzdkplayer.data.repository.TmdbRepository
import org.mz.mzdkplayer.tool.metadata.NfoTool
import org.mz.mzdkplayer.viewmodel.MediaMetaViewModel
import org.mz.mzdkplayer.viewmodel.MovieViewModel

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

    private fun media(uri: String, type: String = "movie", id: Int = 7) = MediaCacheEntity(
        videoUri = uri, dataSourceType = "LOCAL", fileName = uri, connectionName = "测试",
        tmdbId = id, mediaType = type, title = uri, overview = "", posterPath = null,
        backdropPath = null, releaseDate = null, voteAverage = 0.0, groupKey = "${type}_$id",
        source = SOURCE_TMDB,
    )
}
