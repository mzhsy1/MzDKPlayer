package org.mz.mzdkplayer.ui.screen.common

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mz.mzdkplayer.data.model.MediaItem

class BrowserVideoRouteTest {
    private val path = "https%3A%2F%2Fnas%2FA%2520B.S01E02.mkv/WEBDAV/A%20B.S01E02.mkv/Home"
    private val movie = MediaItem(42, "A B", "", null, null)

    @Test
    fun `手动改配为电影后不再从文件名猜测类型`() {
        assertEquals("MovieDetails/$path/42", browserVideoRoute(path, movie, hideDetails = false))
    }

    @Test
    fun `以已保存的季集打开特别篇并保留编码后的路径`() {
        val special = movie.copy(isMovie = false, seasonNumber = 0, episodeNumber = 5)
        assertEquals("TVSeriesDetails/$path/42/0/5", browserVideoRoute(path, special, hideDetails = false))
    }

    @Test
    fun `无外部编号的本地 NFO 也能显示详情`() {
        val local = movie.copy(id = 0)
        assertEquals("MovieDetails/$path/0", browserVideoRoute(path, local, hideDetails = false))
    }

    @Test
    fun `关闭详情或者没有匹配时直接播放`() {
        assertEquals("VideoPlayer/$path", browserVideoRoute(path, movie, hideDetails = true))
        assertEquals("VideoPlayer/$path", browserVideoRoute(path, null, hideDetails = false))
    }
}
