package org.mz.mzdkplayer.tool.metadata

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApeAudioInfoTest {
    @Test fun detectsApeByNameOrPathButNotQueryString() {
        assertTrue(isApeAudio("歌名.ApE", "https://example.org/play?id=1"))
        assertTrue(isApeAudio("", "https://example.org/file.ape?token=123"))
        assertFalse(isApeAudio("", "https://example.org/a.wav?token=.ape"))
    }

    @Test fun readsUtf8LyricsAndBinaryCoverWithOptionalTrailingId3() {
        val lyrics = "[00:01.00]测试信号".toByteArray()
        val cover = "front.jpg\u0000".toByteArray() + byteArrayOf(-1, -40, -1)
        for (withId3 in listOf(false, true)) {
            val buf = ByteBuffer.allocate(512).order(ByteOrder.LITTLE_ENDIAN)
            buf.position(200)
            buf.putInt(lyrics.size).putInt(0).put("Lyrics\u0000".toByteArray()).put(lyrics)
            buf.putInt(cover.size).putInt(2).put("Cover Art (Front)\u0000".toByteArray()).put(cover)
            val size = buf.position() - 200 + 32
            buf.put("APETAGEX".toByteArray()).putInt(2000).putInt(size).putInt(2).put(ByteArray(12))
            if (withId3) buf.put("TAG".toByteArray()).put(ByteArray(125))
            val tags = readApeTags(buf.position().toLong()) { start, len ->
                buf.array().copyOfRange(start.toInt(), start.toInt() + len)
            }
            assertArrayEquals(lyrics, tags["lyrics"])
            assertArrayEquals(cover, tags["cover art (front)"])
        }
    }

    @Test fun invalidFooterDoesNotTriggerLargeRead() {
        val tail = ByteBuffer.allocate(160).order(ByteOrder.LITTLE_ENDIAN)
        tail.position(128)
        tail.put("APETAGEX".toByteArray()).putInt(2000).putInt(Int.MAX_VALUE).putInt(5)
        val tags = readApeTags(3000L) { position, size ->
            assertEquals(2840L, position)
            assertEquals(160, size)
            tail.array()
        }
        assertTrue(tags.isEmpty())
    }
}
