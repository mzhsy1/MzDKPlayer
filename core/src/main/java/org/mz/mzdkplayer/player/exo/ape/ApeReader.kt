package org.mz.mzdkplayer.player.exo.ape

import davaguine.jmac.decoder.APEDecompress
import davaguine.jmac.info.APEHeader
import davaguine.jmac.info.APEInfo
import davaguine.jmac.tools.InputStreamFile
import org.mz.mzdkplayer.tool.metadata.Id3TagReader
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 从当前数据源按块解码，不需要把整首歌下载到本地或转成 WAV。 */
internal class ApeReader(input: InputStream) {
    private val file = ApeFile(input)
    val info = file.readHeader()
    private val decoder = APEDecompress(info)

    val durationUs get() = info.apeInfoTotalBlocks * 1_000_000L / info.apeInfoSampleRate
    val timeUs get() = decoder.apeInfoDecompressCurrentBlock * 1_000_000L / info.apeInfoSampleRate

    private fun blockAt(timeUs: Long): Int =
        ((timeUs.coerceIn(0, durationUs) * info.apeInfoSampleRate + 999_999L) / 1_000_000L)
            .coerceAtMost(info.apeInfoTotalBlocks - 1L).toInt()

    fun positionAt(timeUs: Long): Long {
        val frame = blockAt(timeUs) / info.apeInfoBlocksPerFrame
        val offset = info.getApeInfoSeekByte(frame)
        // APE 按小端 32 位字存储位流，字边界相对于第一个音频帧。
        return (offset - (offset - info.getApeInfoSeekByte(0)) % 4).toLong()
    }

    /** Media3 已按 seek 表重新打开数据源。JMAC 在帧内解码并丢弃目标采样点之前的部分。 */
    fun seek(input: InputStream, position: Long, timeUs: Long) {
        file.reposition(input, position)
        decoder.Seek(blockAt(timeUs))
    }

    fun read(pcm: ByteArray): Int =
        decoder.GetData(pcm, pcm.size / info.apeInfoBlockAlign) * info.apeInfoBlockAlign
}

/**
 * JMAC 的流式接口可以顺序解码，但不支持 seek。定位后，位流读取必须改用新输入，
 * 不能继续使用 InputStreamFile 内部对上一次连接的预读缓冲。
 */
private class ApeFile(input: InputStream) : InputStreamFile(input) {
    private var frameInput: DataInputStream? = null
    private var framePosition = -1L

    fun reposition(input: InputStream, position: Long) {
        frameInput = DataInputStream(input)
        framePosition = position
    }

    override fun seek(pos: Long) {
        if (pos != framePosition) throw IOException("Unexpected APE frame offset $pos")
    }

    override fun readFully(bytes: ByteArray, offset: Int, length: Int) {
        val frames = frameInput
        if (frames == null) super.readFully(bytes, offset, length)
        else frames.readFully(bytes, offset, length)
    }

    fun readHeader(): APEInfo {
        // JMAC 按文件头声明的长度分配 seek 表、原始 WAV 头和解码缓冲，先限制这些值。
        val prefix = ByteArray(40)
        mark(prefix.size)
        readFully(prefix)
        reset()
        val leadingBytes = Id3TagReader.id3TagTotalSize(prefix) ?: 0
        if (leadingBytes > 0) {
            require(skipBytes(leadingBytes) == leadingBytes)
            mark(prefix.size)
            readFully(prefix)
            reset()
        }
        val header = ByteBuffer.wrap(prefix).order(ByteOrder.LITTLE_ENDIAN)
        require(header.getInt(0) == 0x2043414d) { "Missing MAC signature" }
        val version = header.getShort(4).toInt()
        require(version in 3930..3990) { "Unsupported APE version $version" }
        if (version >= 3980) {
            require(header.getInt(8) in 52..65536 && header.getInt(12) in 24..65536)
            require(header.getInt(16) in 4..4 * MAX_FRAMES && header.getInt(20) in 0..MAX_WAV_HEADER)
        } else {
            val flags = header.getShort(8).toInt()
            val tableOffset = if (flags and APEHeader.MAC_FORMAT_FLAG_HAS_PEAK_LEVEL != 0) 36 else 32
            val entries = if (flags and APEHeader.MAC_FORMAT_FLAG_HAS_SEEK_ELEMENTS != 0) header.getInt(tableOffset) else header.getInt(24)
            require(entries in 1..MAX_FRAMES && header.getInt(16) in 0..MAX_WAV_HEADER)
        }
        return APEInfo(this).apply {
            // 流模式下 JMAC 只看到 MAC 头之后的数据，seek 表需加回前置标签长度。
            apeInfoInternalInfo.nJunkHeaderBytes = leadingBytes
            require(apeInfoChannels in 1..2 && apeInfoBitsPerSample in setOf(8, 16, 24))
            require(apeInfoSampleRate in 1..768000 && apeInfoBlocksPerFrame in 1..1_048_576)
            require(apeInfoTotalFrames in 1..apeInfoInternalInfo.nSeekTableElements)
            require(apeInfoFinalFrameBlocks in 1..apeInfoBlocksPerFrame)
            require((apeInfoTotalFrames - 1L) * apeInfoBlocksPerFrame + apeInfoFinalFrameBlocks <= Int.MAX_VALUE)
            var previous = 0
            for (frame in 0 until apeInfoTotalFrames) {
                val offset = getApeInfoSeekByte(frame)
                require(offset > previous) { "Invalid APE seek table" }
                previous = offset
            }
        }
    }

    companion object {
        private const val MAX_FRAMES = 1_048_576
        private const val MAX_WAV_HEADER = 16 * 1024 * 1024
    }
}
