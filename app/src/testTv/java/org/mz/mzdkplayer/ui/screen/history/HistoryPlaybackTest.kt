package org.mz.mzdkplayer.ui.screen.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mz.mzdkplayer.data.local.MediaHistoryEntity
import org.mz.mzdkplayer.data.model.AudioItem
import org.mz.mzdkplayer.ui.audioplayer.resolveAudioQueue

class HistoryPlaybackTest {
    private val history = MediaHistoryEntity(
        mediaUri = "https://example.com/stream",
        fileName = "夜航",
        playbackPosition = 45_000L,
        mediaDuration = 100_000L,
        protocolName = "WEBDAV",
        connectionName = "Music",
        serverAddress = "",
        timestamp = 0L,
        mediaType = "AUDIO"
    )
    private val track = AudioItem(history.mediaUri, history.fileName, history.protocolName)

    @Test
    fun usesAudioTypeEvenForExtensionlessStreams() {
        assertTrue(history.isAudioHistory())
    }

    @Test
    fun recoversAudioPreviouslyOpenedAsVideoWithoutMatchingVideoQueryParameters() {
        val old = history.copy(mediaType = "VIDEO")
        assertTrue(old.copy(fileName = "夜航.FLAC").isAudioHistory())
        assertTrue(old.copy(fileName = "夜航.APE").isAudioHistory())
        assertTrue(old.copy(mediaUri = "https://example.com/a.ape?index=1#start").isAudioHistory())
        assertFalse(old.copy(mediaUri = "https://example.com/a.mp4#track=b.ape").isAudioHistory())
        assertTrue(old.copy(mediaUri = "https://example.com/a.wav?index=1").isAudioHistory())
        assertFalse(old.copy(mediaUri = "https://example.com/a.mp4?track=b.mp3").isAudioHistory())
        assertFalse(old.copy(fileName = "demo.mp3.mp4").isAudioHistory())
    }

    @Test
    fun resumesOnlyUnfinishedAudioWithValidDuration() {
        assertEquals(45_000L, history.audioResumeMs())
        assertEquals(0L, history.copy(playbackPosition = 95_000L).audioResumeMs())
        assertEquals(0L, history.copy(playbackPosition = -1L).audioResumeMs())
        assertEquals(0L, history.copy(mediaDuration = 0L).audioResumeMs())
    }

    @Test
    fun locatesHistoryTrackWithoutOverwritingQueue() {
        val playlist = listOf(track.copy(uri = "https://example.com/other"), track)
        val result = resolveAudioQueue(track, null, playlist)
        assertSame(playlist, result.tracks)
        assertEquals(1, result.index)
    }

    @Test
    fun missingTrackOrDifferentProtocolOpensAlone() {
        for (playlist in listOf(emptyList(), listOf(track.copy(dataSourceType = "HTTP")))) {
            val result = resolveAudioQueue(track, null, playlist)
            assertEquals(listOf(track), result.tracks)
            assertEquals(0, result.index)
        }
    }

    @Test
    fun normalFileBrowserSelectionKeepsTheExplicitIndex() {
        val playlist = listOf(track, track)
        assertEquals(1, resolveAudioQueue(track, 1, playlist).index)
    }
}
