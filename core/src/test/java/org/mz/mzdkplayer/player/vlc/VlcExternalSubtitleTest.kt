package org.mz.mzdkplayer.player.vlc

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mz.mzdkplayer.player.core.MzBasicTrack
import org.mz.mzdkplayer.player.core.SameNameSubtitleLoader
import org.mz.mzdkplayer.tool.logic.SubtitleMatchLogic

class VlcExternalSubtitleTest {
    private val base = "天注定 (2013) - 1080p"
    private val video = "$base.m2ts"
    private val dir = "smb://guest:@nas:1445/media/BDMV/STREAM/"
    private val files = listOf(
        "$base.zh.srt", "$base.zh-Hant.srt", "$base.en.srt", "$base.zh.srt",
        "${base}2.zh.srt", "$base.srt.bak", video,
    )

    @Test
    fun `关闭自动加载也能手动找到带语言后缀的同名字幕并排除相似片名`() = runBlocking {
        val submitted = mutableListOf<Pair<String, String>>()
        val loader = SameNameSubtitleLoader(dir + video, "SMB", { submitted.addAll(it) }) { uri, type ->
            assertEquals("SMB", type)
            SubtitleMatchLogic.buildSubtitlePairs(uri, video, files)
        }
        assertEquals(3, loader.load(automatic = false))
        assertEquals(0, loader.load(automatic = false))
        assertEquals(listOf("en", "zh-Hant", "zh").map { (dir + "$base.$it.srt") to "$base.$it.srt" }, submitted)
        assertFalse(loader.lastScanUsedFallback)
    }

    @Test
    fun `自动加载一次后手动扫描只补充新文件`() = runBlocking {
        val submitted = mutableListOf<String>()
        var scans = 0
        val loader = SameNameSubtitleLoader(dir + video, "SMB", { batch -> submitted.addAll(batch.map { it.second }) }) { uri, _ ->
            val names = if (++scans == 1) files else files + "$base.zh-Hans.ass"
            SubtitleMatchLogic.buildSubtitlePairs(uri, video, names)
        }
        assertEquals(3, loader.load(automatic = true))
        assertEquals(0, loader.load(automatic = true))
        assertEquals(1, loader.load(automatic = false))
        assertEquals(2, scans)
        assertEquals("$base.zh-Hans.ass", submitted.last())
    }

    @Test
    fun `SMB 空目录不添加虚构字幕，HTTP 无索引时仅手动尝试同名直链`() = runBlocking {
        val submitted = mutableListOf<Pair<String, String>>()
        fun loader(uri: String, type: String) = SameNameSubtitleLoader(uri, type, { submitted.addAll(it) }) { _, _ ->
            emptyList()
        }
        assertEquals(0, loader(dir + video, "SMB").load(automatic = false))
        val http = loader("https://example.org/film.m2ts?token=a.b#part", "HTTP")
        assertEquals(0, http.load(automatic = true))
        assertTrue(submitted.isEmpty())
        assertEquals(4, http.load(automatic = false))
        assertTrue(http.lastScanUsedFallback)
        assertTrue(("https://example.org/film.srt?token=a.b#part" to "film.srt") in submitted)
        assertEquals(0, http.load(automatic = false))
    }

    @Test
    fun `缓冲取消未完成的扫描后仍可在下次就绪时加载`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val started = CompletableDeferred<Unit>()
        var added = 0
        val loader = SameNameSubtitleLoader(dir + video, "SMB", { added += it.size }) { uri, _ ->
            started.complete(Unit)
            gate.await()
            SubtitleMatchLogic.buildSubtitlePairs(uri, video, files)
        }
        val first = launch { loader.load(automatic = true) }
        started.await()
        assertTrue(loader.isScanning)
        assertEquals(0, loader.load(automatic = false))
        first.cancelAndJoin()
        assertFalse(loader.isScanning)
        assertEquals(0, added)
        gate.complete(Unit)
        assertEquals(3, loader.load(automatic = true))
        assertEquals(3, added)
    }

    @Test
    fun `M2TS 选择外挂时保留原生字幕并且只有一条被选中`() {
        val native = MzBasicTrack("4608", 0, "PGS", true, rawData = 4608)
        val names = listOf("zh.srt", "zh-Hant.srt", "zh-Hans.ASS", "en.vtt", "srt")
        val tracks = names.map { M2tsTextSubtitles.track(video, dir + "$base.$it", "$base.$it")!! }
        assertEquals(listOf("zh", "zh-Hant", "zh-Hans", "en", ""), tracks.map { it.language })
        assertEquals(listOf("SRT", "SRT", "ASS", "VTT", "SRT"), tracks.map { it.mimeType })
        val merged = M2tsTextSubtitles.merge(listOf(native), tracks, tracks[1].id)
        assertEquals("-1", merged.first().id)
        assertEquals(4608, merged[1].rawData)
        assertEquals((0..6).toList(), merged.map { it.index })
        assertEquals("[外部加载] zh-Hant.srt", merged.single { it.isSelected }.name)
        assertEquals("-1", M2tsTextSubtitles.merge(emptyList(), tracks, null).single { it.isSelected }.id)
        assertNull(M2tsTextSubtitles.track(video, dir + "$base.sup", "$base.sup"))
    }
}
