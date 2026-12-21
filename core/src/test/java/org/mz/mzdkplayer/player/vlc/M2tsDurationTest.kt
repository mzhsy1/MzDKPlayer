package org.mz.mzdkplayer.player.vlc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M2tsDurationTest {
    private fun packet(pcr: Long? = null, pid: Int = 0x1001) = ByteArray(192).apply {
        this[4] = 0x47
        this[5] = (pid shr 8).toByte()
        this[6] = pid.toByte()
        this[7] = 0x10
        if (pcr != null) {
            this[7] = 0x30
            this[8] = 7
            this[9] = 0x10
            this[10] = (pcr shr 25).toByte()
            this[11] = (pcr shr 17).toByte()
            this[12] = (pcr shr 9).toByte()
            this[13] = (pcr shr 1).toByte()
            this[14] = ((pcr shl 7) or 0x7e).toByte()
        }
    }

    // 模拟 SMB 返回短于请求的分块，边界可以落在 PCR 字段内部。
    private fun duration(data: ByteArray) = M2tsDuration.read(data.size.toLong()) { buffer, pos, offset, count ->
        val n = minOf(13, count)
        data.copyInto(buffer, offset, pos.toInt(), pos.toInt() + n)
        n
    }

    @Test
    fun `蓝光时间戳跨越 33 位回绕且仅使用相同 PID`() {
        val wrapped = packet((1L shl 33) - 90_000) + packet() + packet(180_000) + packet(900_000, 0x1011)
        assertEquals(3_000L, duration(wrapped))
    }

    @Test
    fun `支持 36 GiB 文件并且只读取首尾小块`() {
        val size = 36L shl 30
        val offsets = mutableListOf<Long>()
        val start = 63_480L
        val end = start + 7785 * 90_000L - 7_500L
        val empty = packet()
        val result = M2tsDuration.read(size) { buffer, position, offset, count ->
            offsets.add(position)
            for (i in offset until offset + count step 192) empty.copyInto(buffer, i)
            if (position == 0L) packet(start).copyInto(buffer, 192)
            if (position + count == size) packet(end).copyInto(buffer, count - 192)
            count
        }
        assertEquals(7_785_000L, result)
        assertEquals(listOf(0L, size - 192 * 1024), offsets)
    }

    @Test
    fun `不把无效 PCR 或其他节目时钟当作时长`() {
        val start = packet(90_000)
        val end = packet(900_000)
        val valid = start + packet() + end
        assertEquals(9_000L, duration(valid))
        assertNull(duration(end + packet() + start))
        assertNull(duration(start + packet() + packet(900_000, 0x1011)))
        assertNull(duration(valid.copyOf(valid.size - 1)))
        assertNull(duration(valid.clone().apply { this[4] = 0 }))
        assertNull(duration(valid.clone().apply { this[8] = 6 }))
        assertNull(duration(valid.clone().apply { this[9] = 0 }))
        assertNull(duration(valid.clone().apply { this[5] = 0x90.toByte() }))
        assertNull(duration(ByteArray(188 * 192)))
    }

    @Test
    fun `无 PCR 时限制读取量，意外 EOF 立即退出`() {
        val empty = packet()
        var bytes = 0L
        val size = 36L shl 30
        val result = M2tsDuration.read(size) { buffer, _, _, count ->
            bytes += count
            for (i in 0 until count step 192) empty.copyInto(buffer, i)
            count
        }
        assertNull(result)
        assertTrue(bytes in 1..(1536L * 1024))
        assertNull(M2tsDuration.read(size) { _, _, _, _ -> -1 })
        assertNull(M2tsDuration.read(size) { _, _, _, _ -> 0 })
    }
}
