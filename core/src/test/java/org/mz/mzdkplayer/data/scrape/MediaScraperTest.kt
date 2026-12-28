package org.mz.mzdkplayer.data.scrape

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mz.mzdkplayer.data.api.TmdbApiService
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.data.model.MediaItem
import org.mz.mzdkplayer.data.model.Movie
import org.mz.mzdkplayer.data.model.MovieDetails
import org.mz.mzdkplayer.data.model.MovieListResponse
import org.mz.mzdkplayer.data.model.TVEpisode
import org.mz.mzdkplayer.data.model.TVSeriesDetails
import org.mz.mzdkplayer.data.repository.TmdbRepository
import org.mz.mzdkplayer.tool.logic.ScrapeSourcePolicy.TMDB
import retrofit2.Response

class MediaScraperTest {
    private val file = ScrapeTarget("file:///流浪地球.2019.mkv", "流浪地球.2019.mkv", "LOCAL", "本地")
    private val selected = MediaItem(42, "手动匹配", "简介", "/poster.jpg", null, isMovie = false)
    private val api = FakeTmdb()
    private val repository = TmdbRepository(service = { api }, language = { "zh-CN" })
    private val scraper = MediaScraper(repository) { null }

    @Test
    fun `NFO 命中时不访问在线源`() = runBlocking {
        val local = selected.toEntity(file, 1, 3).copy(tmdbId = 0, isDetailsLoaded = true)
        val result = MediaScraper(repository) { local }.identify(file, TMDB, prioritizeNfo = true)
        assertEquals(local, result)
        assertTrue(api.requests.isEmpty())
    }

    @Test
    fun `NFO 缺失且带年份搜不到时放宽年份并保留候选海报`() = runBlocking {
        val result = checkNotNull(scraper.identify(file, TMDB, prioritizeNfo = true))
        assertEquals(listOf("流浪地球:2019", "流浪地球:", "movie/7"), api.requests)
        assertEquals("电影详情", result.title)
        assertEquals("/cover.jpg", result.movieDetails().posterPath)
        assertTrue(result.isDetailsLoaded)
    }

    @Test
    fun `读取 NFO 失败仍可使用所选在线源`() = runBlocking {
        val withBrokenFile = MediaScraper(repository) { throw IOException() }
        val result = withBrokenFile.identify(file, TMDB, prioritizeNfo = true)
        assertEquals(7, result?.tmdbId)
    }

    @Test
    fun `自动刮削只补同源未完成的在线记录`() {
        val tmdb = ScrapeOptions(TMDB, prioritizeNfo = false)
        val douban = ScrapeOptions(MediaCacheEntity.SOURCE_DOUBAN, prioritizeNfo = true)
        val partial = selected.toEntity(file, 1, 2)
        assertTrue(tmdb.needsScrape(null))
        assertTrue(douban.needsScrape(null))
        assertTrue(tmdb.needsScrape(partial))
        assertFalse(douban.needsScrape(partial))
        assertFalse(tmdb.needsScrape(partial.copy(isDetailsLoaded = true)))
        assertFalse(tmdb.needsScrape(partial.copy(tmdbId = 0)))
        assertFalse(tmdb.needsScrape(partial.copy(source = MediaCacheEntity.SOURCE_DOUBAN)))
    }

    @Test
    fun `搜索网络故障不放宽年份重试`() = runBlocking {
        api.beforeResponse = { throw IOException() }
        assertNull(scraper.identify(file, TMDB, prioritizeNfo = false))
        assertEquals(listOf("流浪地球:2019"), api.requests)
    }

    @Test
    fun `手动匹配整剧失败后按选中的编号补全且保留特别篇`() = runBlocking {
        api.beforeResponse = { if (it == "tv/42") throw IOException() }
        val partial = checkNotNull(scraper.match(file, selected, 0, 3))
        assertFalse(partial.isDetailsLoaded)
        assertEquals("手动匹配", partial.title)
        assertEquals("特别篇", partial.episodeName)

        api.requests.clear()
        api.beforeResponse = {}
        val full = scraper.complete(partial)
        assertEquals(listOf("tv/42"), api.requests)
        assertEquals("整剧详情", full.seriesDetails().name)
        assertEquals("特别篇", full.episodeDetails()?.name)
        assertEquals(0, full.seasonNumber)
        assertEquals(3, full.episodeNumber)
        assertEquals(partial.dateAdded, full.dateAdded)
    }

    @Test
    fun `分集失败仅补分集且完整缓存不再联网`() = runBlocking {
        api.beforeResponse = { if (it.startsWith("episode/")) throw IOException() }
        val partial = checkNotNull(scraper.match(file, selected, 2, 8))
        assertTrue(partial.isDetailsLoaded)
        assertNull(partial.episodeName)

        api.requests.clear()
        api.beforeResponse = {}
        val full = scraper.complete(partial)
        assertEquals("特别篇", full.episodeName)
        assertEquals(full, scraper.complete(full))
        assertEquals(listOf("episode/42/2/8"), api.requests)
    }

    @Test
    fun `豆瓣编号和无编号的本地记录都不用于查询 TMDB`() = runBlocking {
        val tv = selected.toEntity(file, 1, 3)
        val douban = tv.copy(source = MediaCacheEntity.SOURCE_DOUBAN)
        val local = tv.copy(tmdbId = 0)
        assertEquals(douban, scraper.complete(douban))
        assertEquals(local, scraper.complete(local))
        assertTrue(api.requests.isEmpty())
    }

    @Test
    fun `取消匹配同时取消进行中的整剧和分集请求`() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val stopped = mutableSetOf<String>()
        api.beforeResponse = { path ->
            if (api.requests.size == 2) started.complete(Unit)
            try {
                awaitCancellation()
            } finally {
                stopped += path
            }
        }
        withTimeout(5_000) {
            val job = launch { scraper.match(file, selected, 1, 3) }
            started.await()
            job.cancelAndJoin()
        }
        assertEquals(setOf("tv/42", "episode/42/1/3"), stopped)
    }

    private class FakeTmdb : TmdbApiService {
        val requests = mutableListOf<String>()
        var beforeResponse: suspend (String) -> Unit = {}

        private suspend fun <T> reply(path: String, data: T): Response<T> {
            requests += path
            beforeResponse(path)
            return Response.success(data)
        }

        override suspend fun searchMovies(query: String, language: String, year: String, page: Int): Response<MovieListResponse> {
            val movie = Movie(7, query, overview = "", posterPath = "/cover.jpg", backdropPath = null,
                voteAverage = 7.0, releaseDate = null)
            val results = if (year.isBlank()) listOf(movie) else emptyList()
            return reply("$query:$year", MovieListResponse(results, page, 1, results.size))
        }

        override suspend fun getMovieDetails(movieId: Int, language: String) = reply(
            "movie/$movieId",
            MovieDetails(movieId, "电影详情", "Released", overview = "", posterPath = null, backdropPath = null,
                voteAverage = 7.0, releaseDate = null, originCountry = emptyList(), genreList = emptyList()),
        )

        override suspend fun getTVSeriesDetails(seriesId: Int, language: String) = reply(
            "tv/$seriesId",
            TVSeriesDetails(seriesId, "整剧详情", posterPath = null, backdropPath = null, voteAverage = 7.0,
                firstAirDate = null, lastAirDate = null, originCountry = emptyList(), genreList = emptyList(), status = "Ended"),
        )

        override suspend fun getTVEpisodeDetails(seriesId: Int, seasonNumber: Int, episodeNumber: Int, language: String) =
            reply("episode/$seriesId/$seasonNumber/$episodeNumber",
                TVEpisode("", episodeNumber, "standard", "特别篇", "", 93, "", 30, seasonNumber, null, 7.0, 1))

        override suspend fun getPopularMovies(language: String, page: Int) = error("unexpected popular movies")
        override suspend fun getTopRatedMovies(language: String, page: Int) = error("unexpected top rated movies")
        override suspend fun searchTV(query: String, language: String, year: String, page: Int) = error("unexpected TV search")
    }
}
