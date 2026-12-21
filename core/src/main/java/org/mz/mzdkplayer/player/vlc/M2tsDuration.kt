package org.mz.mzdkplayer.player.vlc

import android.net.Uri
import com.hierynomus.smbj.SmbConfig
import org.mz.mzdkplayer.data.datasource.SmbResources
import java.util.concurrent.TimeUnit

/** 单个蓝光片段的时长。只读文件两端，不依赖整碟的播放列表。 */
internal object M2tsDuration {
    private const val PACKET = 192 // 4 字节到达时间戳 + 188 字节 TS 包
    private const val BLOCK = 1024 * PACKET
    private const val MAX_BLOCKS = 8
    private const val PCR_PERIOD = 1L shl 33
    private const val TICKS_PER_SECOND = 90_000L

    fun readSmb(uri: Uri): Long? = SmbResources().use { resources ->
        val config = SmbConfig.builder()
            .withTimeout(6, TimeUnit.SECONDS)
            .withSoTimeout(6, TimeUnit.SECONDS)
            .build()
        val file = resources.openFile(uri, config)
        read(file.fileInformation.standardInformation.endOfFile) { buffer, position, offset, count ->
            file.read(buffer, position, offset, count)
        }
    }

    fun read(size: Long, readAt: (ByteArray, Long, Int, Int) -> Int): Long? {
        if (size < 3 * PACKET || size % PACKET != 0L) return null
        val buffer = ByteArray(minOf(size, BLOCK.toLong()).toInt())

        // 由两端向内查找，通常各读 192 KiB 即可。即使找不到 PCR，每端也最多读 1.5 MiB。
        fun scan(fromEnd: Boolean, pid: Int? = null): Pcr? {
            repeat(MAX_BLOCKS) { block ->
                val distance = block * buffer.size.toLong()
                if (distance + buffer.size > size) return null
                val position = if (fromEnd) size - distance - buffer.size else distance
                var offset = 0
                while (offset < buffer.size) {
                    if (Thread.currentThread().isInterrupted) return null
                    val count = readAt(buffer, position + offset, offset, buffer.size - offset)
                    if (count <= 0) return null
                    offset += count
                }
                if ((0..2).any { buffer[it * PACKET + 4] != 0x47.toByte() }) return null
                val packets = if (fromEnd) buffer.size - PACKET downTo 0 else 0 until buffer.size
                buffer.findPcr(packets step PACKET, pid)?.let { return it }
            }
            return null
        }

        val start = scan(fromEnd = false) ?: return null
        val end = scan(fromEnd = true, pid = start.pid) ?: return null

        // 同一时钟的 33 位 PCR_base 会回绕。排除时钟回退被误判成接近 27 小时的影片。
        val ticks = (end.base - start.base) and (PCR_PERIOD - 1)
        if (ticks == 0L || ticks >= PCR_PERIOD / 2) return null
        // 首尾 PCR 与首尾帧有少量间隔，按进度条的秒精度取整。
        return ((ticks + TICKS_PER_SECOND / 2) / TICKS_PER_SECOND * 1000).takeIf { it > 0 }
    }

    private data class Pcr(val pid: Int, val base: Long)

    private fun ByteArray.findPcr(packets: IntProgression, requiredPid: Int? = null): Pcr? {
        fun byte(index: Int) = this[index].toInt() and 0xff
        for (packet in packets) {
            val ts = packet + 4
            if (byte(ts) != 0x47 || byte(ts + 1) and 0x80 != 0) continue
            val pid = ((byte(ts + 1) and 0x1f) shl 8) or byte(ts + 2)
            if (pid !in 0x10..0x1ffe || (requiredPid != null && pid != requiredPid)) continue
            // adaptation_field 存在，长度至少容纳标志及 6 字节 PCR，且 PCR_flag 置位。
            if (byte(ts + 3) and 0x20 == 0 || byte(ts + 4) !in 7..183 ||
                byte(ts + 5) and 0x10 == 0 || byte(ts + 10) and 0x7e != 0x7e
            ) continue
            var base = 0L
            for (i in 6..9) base = (base shl 8) or byte(ts + i).toLong()
            return Pcr(pid, (base shl 1) or (byte(ts + 10) ushr 7).toLong())
        }
        return null
    }
}
