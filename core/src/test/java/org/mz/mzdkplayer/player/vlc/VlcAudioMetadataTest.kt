package org.mz.mzdkplayer.player.vlc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VlcAudioMetadataTest {
    private val pids = listOf(-1, 4352, 4353)
    private val streams = mapOf(0 to "video", 1 to "audio1", 2 to "audio2")

    private fun match(
        ids: List<Int> = pids,
        tracks: Map<Int, String> = streams,
        uri: String = "00000.m2ts",
    ) = vlcAudioMetadataByTrackId(uri, ids, tracks) { it.startsWith("audio") }

    @Test
    fun `M2TS 的 PID 与流序号完全错位时使用音频顺序并保留选轨 PID`() {
        val expected = mapOf(4352 to "audio1", 4353 to "audio2")
        assertEquals(expected, match())
        assertEquals(
            expected,
            match(
                tracks = mapOf(0 to "video", 1 to "audio1", 2 to "subtitle", 3 to "audio2"),
                uri = "https://example.org/00000.M2TS?token=video#section",
            ),
        )
    }

    @Test
    fun `ID 可匹配时不受轨道顺序影响，部分匹配时保留已知音轨`() {
        assertEquals("audio2", match(ids = listOf(-1, 2, 1))[2])
        val partial = match(ids = listOf(-1, 2, 4353))
        assertEquals("audio2", partial[2])
        assertNull(partial[4353])
    }

    @Test
    fun `非 M2TS 或轨道数不一致或流 ID 并非序号时不推测元数据`() {
        assertNull(match(uri = "00000.mkv?file=00000.m2ts")[4352])
        assertNull(match(ids = listOf(-1, 4352))[4352])
        assertNull(match(ids = listOf(-1, 4352, 4352))[4352])
        assertNull(match(tracks = mapOf(0 to "video", 5 to "audio1", 6 to "audio2"))[4352])
    }
}
