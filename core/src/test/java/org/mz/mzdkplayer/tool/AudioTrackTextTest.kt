package org.mz.mzdkplayer.tool

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mz.mzdkplayer.player.core.MzBasicTrack
import org.mz.mzdkplayer.tool.logic.AudioTrackText
import org.mz.mzdkplayer.tool.logic.audioTrackTexts
import java.util.Locale

class AudioTrackTextTest {
    private val track = MzBasicTrack("4352", index = 1, name = "", isSelected = true, rawData = 4352)

    private fun labels(vararg tracks: MzBasicTrack) = audioTrackTexts(
        tracks.toList(), Locale.CHINA,
        offLabel = "关闭音频",
        trackLabel = { "音轨 $it" },
        channelLabel = { "$it 声道" },
    )

    @Test
    fun `VLC 关闭项不计入编号，缺语言和码率的同编码音轨仍能区分`() {
        val off = MzBasicTrack("-1", 0, "Disable", false, rawData = -1)
        val first = track.copy(name = "Track 1", mimeType = "a52 ", sampleRate = 48000, channelCount = 6)
        val second = first.copy(
            id = "4353", index = 2, name = "Track 2", language = "UND",
            mimeType = "A52 Audio (aka AC3)", rawData = 4353,
        )

        assertEquals(
            listOf(
                AudioTrackText("关闭音频", ""),
                AudioTrackText("音轨 1 · AC3", "6 声道 · 48.0 kHz"),
                AudioTrackText("音轨 2 · AC3", "6 声道 · 48.0 kHz"),
            ),
            labels(off, first, second),
        )
    }

    @Test
    fun `VLC 编码全称显示为简明编码名`() {
        val tracks = listOf("A/52 B Audio (aka E-AC3)", "TrueHD Audio", "MPEG AAC Audio", "DTS Audio")
            .map { track.copy(mimeType = it) }
        assertEquals(
            listOf("音轨 1 · E-AC3", "音轨 2 · Dolby TrueHD", "音轨 3 · AAC", "音轨 4 · DTS"),
            labels(*tracks.toTypedArray()).map { it.headline },
        )
    }

    @Test
    fun `元数据为空时只显示编号，不猜测语言或声道`() {
        val missing = track.copy(language = " und ", mimeType = "null", sampleRate = -1, bitrate = -1)
        assertEquals(AudioTrackText("音轨 1", ""), labels(missing).single())
    }

    @Test
    fun `已知语言和技术参数照常显示并保留音轨说明`() {
        val known = track.copy(
            language = "zho", mimeType = "eac3", name = "导演解说",
            channelCount = 2, sampleRate = 44100, bitrate = 192000,
        )
        assertEquals(
            AudioTrackText("音轨 1 · 中文 · 192 kbps", "E-AC3 · 2 声道 · 44.1 kHz · 导演解说"),
            labels(known).single(),
        )
    }

    @Test
    fun `部分参数缺失时保留已知编码或描述`() {
        assertEquals(
            AudioTrackText("音轨 1 · DTS", "2 声道"),
            labels(track.copy(mimeType = "dts ", channelCount = 2)).single(),
        )
        assertEquals(
            AudioTrackText("音轨 1", "原声"),
            labels(track.copy(name = "原声")).single(),
        )
    }
}
