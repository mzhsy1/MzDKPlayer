package org.mz.mzdkplayer.tool.metadata

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.io.InputStream

class NfoToolTest {
    private fun parse(xml: String, file: String = "无名.S03E02.mkv") =
        NfoTool.parseNfo(xml.byteInputStream(), "file:///$file", "LOCAL", file, "本地")

    @Test
    fun movieReadsOnlyTopLevelFieldsAndExplicitTmdbId() {
        val movie = checkNotNull(parse("""
            <movie>
                <actor><title>演员</title><thumb>头像</thumb><tmdbid>2</tmdbid></actor>
                <title>  电影  </title>
                <tmdbid> 3 </tmdbid><uniqueid type="tmdb">4</uniqueid>
                <genre>喜剧</genre><genre> 剧情 </genre>
                <ratings><rating><value>8.5</value><votes>372</votes></rating></ratings>
                <fanart><thumb>背景图</thumb></fanart><thumb aspect="poster">海报</thumb>
            </movie>
        """))
        assertEquals("movie", movie.mediaType)
        assertEquals("电影", movie.title)
        assertEquals(3, movie.tmdbId)
        assertEquals("movie_${movie.videoUri}", movie.groupKey)
        assertEquals(8.5, movie.voteAverage, 0.0)
        assertEquals(listOf("喜剧", "剧情"), movie.genres.map { it.name })
        assertEquals("海报", movie.posterPath)
        assertEquals("背景图", movie.backdropPath)
        assertEquals(0, movie.seasonNumber)
        assertEquals(0, movie.episodeNumber)
    }

    @Test
    fun tvShowUsesTypedUniqueIdAndFileEpisodeAsFallback() {
        val series = checkNotNull(parse("""
            <tvshow><title> 剧名 </title><id>1</id>
                <uniqueid type="tvdb">2</uniqueid><uniqueid type="Tmdb"> 3 </uniqueid>
            </tvshow>
        """))
        assertEquals("tv", series.mediaType)
        assertEquals("剧名", series.title)
        assertEquals(3, series.tmdbId)
        assertEquals("tv_3", series.groupKey)
        assertEquals(3, series.seasonNumber)
        assertEquals(2, series.episodeNumber)
        assertNull(series.episodeName)
    }

    @Test
    fun specialUsesShowTitleAndSeasonZeroAndNeverUsesEpisodeIdForSeries() {
        val special = checkNotNull(parse("""
            <episodedetails><showtitle>剧名</showtitle><title>幕后</title>
                <season>0</season><episode>4</episode><plot>简介</plot>
                <aired>2024-02-03</aired><runtime>27</runtime><thumb>剧照</thumb>
                <tmdbid>20</tmdbid><uniqueid type="tmdb">21</uniqueid>
            </episodedetails>
        """))
        assertEquals("剧名", special.title)
        assertEquals(0, special.seasonNumber)
        assertEquals(4, special.episodeNumber)
        assertEquals("幕后", special.episodeName)
        assertEquals("简介", special.episodeOverview)
        assertEquals("剧照", special.episodeStillPath)
        assertEquals("2024-02-03", special.episodeAirDate)
        assertEquals(27, special.episodeRuntime)
        assertEquals(0, special.tmdbId)
        assertEquals("nfo_tv_${special.videoUri}", special.groupKey)
    }

    @Test
    fun episodeWithExplicitSeriesIdCanJoinThatSeries() {
        val episode = checkNotNull(parse("""
            <episodedetails><title>第三集</title><tvshowtmdbid>42</tvshowtmdbid>
                <tmdbid>578</tmdbid><episode>3</episode>
            </episodedetails>
        """))
        assertEquals(42, episode.tmdbId)
        assertEquals("tv_42", episode.groupKey)
        assertEquals("无名", episode.title)
        assertEquals(3, episode.episodeNumber)
    }

    @Test
    fun noReliableIdKeepsUnrelatedFilesSeparate() {
        val xml = """<tvshow><title>剧名</title><id>123</id><uniqueid type="tvdb">34</uniqueid></tvshow>"""
        val first = checkNotNull(parse(xml, "甲.mkv"))
        val second = checkNotNull(parse(xml, "乙.mkv"))
        assertEquals(0, first.tmdbId)
        assertNotEquals(first.groupKey, second.groupKey)
    }

    @Test
    fun invalidDocumentsLeaveRoomForOnlineScraping() {
        assertNull(parse("<html><title>404</title></html>"))
        assertNull(parse("<movie><title> </title></movie>"))
        assertNull(parse("<movie><title>不完整"))
        assertNull(parse("""<!DOCTYPE movie [<!ENTITY label "占位">]><movie><title>&label;</title></movie>"""))
        assertNull(parse("""<!DOCTYPE movie SYSTEM "file:///not-an-nfo"><movie><title>名字</title></movie>"""))
        assertNull(readFailure(IOException()))
    }

    @Test(expected = CancellationException::class)
    fun cancellationDoesNotBecomeAMiss() {
        readFailure(CancellationException("cancelled"))
    }

    private fun readFailure(failure: Exception) = NfoTool.parseNfo(
        object : InputStream() { override fun read(): Int = throw failure },
        "file:///a.mkv", "LOCAL", "a.mkv", "本地"
    )
}
