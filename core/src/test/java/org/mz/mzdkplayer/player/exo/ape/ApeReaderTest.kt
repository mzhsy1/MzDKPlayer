package org.mz.mzdkplayer.player.exo.ape

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InterruptedIOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ApeReaderTest {
    // 用 Monkey's Audio SDK 13.73 Normal 压缩的合成测试信号。每 1024 个采样点
    // 产生一次左右声道极性相反、幅值递增的脉冲。check16 包含两个压缩帧。
    private fun fixture(name: String) =
        checkNotNull(javaClass.getResourceAsStream("/ape/$name.ape")).use { it.readBytes() }

    private fun expected(blocks: Int, width: Int): ByteArray {
        val bytes = ByteArray(blocks * 2 * width)
        for (i in 0 until blocks step 1024) {
            val value = i / 1024 + 1
            for (byte in 0 until width) {
                bytes[2 * width * i + byte] = (value shr (8 * byte)).toByte()
                bytes[2 * width * i + width + byte] = (-value shr (8 * byte)).toByte()
            }
        }
        return bytes
    }

    private fun decode(reader: ApeReader): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096 * reader.info.apeInfoBlockAlign)
        while (true) {
            val size = reader.read(buffer)
            if (size == 0) return output.toByteArray()
            output.write(buffer, 0, size)
        }
    }

    @Test fun decodes16And24BitStereoExactly() {
        val reader = ApeReader(fixture("check16").inputStream())
        assertEquals(44100, reader.info.apeInfoSampleRate)
        assertEquals(80000 * 1_000_000L / 44100, reader.durationUs)
        assertArrayEquals(expected(80000, 2), decode(reader))
        assertEquals(reader.durationUs, reader.timeUs)
        assertArrayEquals(expected(4096, 3), decode(ApeReader(fixture("tiny24").inputStream())))
    }

    @Test fun seekAcrossFramesAndBackUsesNewSourceAndExactSamples() {
        val data = fixture("check16")
        val reader = ApeReader(data.inputStream())
        val expected = expected(80000, 2)
        val buffer = ByteArray(4096 * 4)
        reader.read(buffer)
        for (us in listOf(1_720_000L, 1_730_000L, 100_000L, 0L, 1_790_000L)) {
            val pos = reader.positionAt(us).toInt()
            reader.seek(ByteArrayInputStream(data, pos, data.size - pos), pos.toLong(), us)
            val offset = (us * 44100 / 1_000_000L).toInt() * 4
            val read = reader.read(buffer)
            assertEquals(minOf(buffer.size, expected.size - offset), read)
            assertArrayEquals(expected.copyOfRange(offset, offset + read), buffer.copyOf(read))
        }
    }

    @Test fun resumeAfterFirstFrameReadIsCancelled() {
        val data = fixture("check16")
        val firstConnection = object : ByteArrayInputStream(data) {
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (pos >= 8192) throw InterruptedIOException()
                return super.read(b, off, minOf(len, 8192 - pos))
            }
        }
        val reader = ApeReader(firstConnection)
        assertThrows(InterruptedIOException::class.java) { reader.read(ByteArray(4096 * 4)) }
        val timeUs = 1_700_000L
        val offset = reader.positionAt(timeUs).toInt()
        reader.seek(ByteArrayInputStream(data, offset, data.size - offset), offset.toLong(), timeUs)
        val samples = expected(80000, 2)
        assertArrayEquals(samples.copyOfRange(74970 * 4, samples.size), decode(reader))
    }

    @Test fun leadingId3TagIsIncludedInSeekOffsets() {
        val prefix = "ID3".toByteArray() + byteArrayOf(3, 0, 0, 0, 0, 0, 32) + ByteArray(32)
        val data = prefix + fixture("check16")
        val reader = ApeReader(data.inputStream())
        reader.read(ByteArray(4096 * 4))
        val timeUs = 1_750_001L
        val offset = reader.positionAt(timeUs).toInt()
        reader.seek(ByteArrayInputStream(data, offset, data.size - offset), offset.toLong(), timeUs)
        val samples = expected(80000, 2)
        assertEquals(77176 * 1_000_000L / 44100, reader.timeUs)
        assertArrayEquals(samples.copyOfRange(77176 * 4, samples.size), decode(reader))
    }

    @Test fun rejectsOversizedHeaderBeforeDecoderAllocation() {
        val data = fixture("tiny24")
        ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).putInt(16, Int.MAX_VALUE)
        assertThrows(IllegalArgumentException::class.java) { ApeReader(data.inputStream()) }
    }
}
