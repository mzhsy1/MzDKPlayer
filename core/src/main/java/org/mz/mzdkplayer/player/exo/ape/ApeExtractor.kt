package org.mz.mzdkplayer.player.exo.ape

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.ParserException
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint
import androidx.media3.extractor.TrackOutput
import org.mz.mzdkplayer.tool.metadata.Id3TagReader
import java.io.IOException
import java.io.InputStream

/** 保留 Media3 按 URI 和响应头选择默认提取器的顺序，APE 则按文件签名识别。 */
@OptIn(UnstableApi::class)
class MusicExtractorsFactory : ExtractorsFactory {
    private val defaults = DefaultExtractorsFactory()

    override fun createExtractors(): Array<Extractor> =
        arrayOf(ApeExtractor(), *defaults.createExtractors())

    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        arrayOf(
            ApeExtractor(checkId3 = uri.lastPathSegment?.endsWith(".ape", ignoreCase = true) == true),
            *defaults.createExtractors(uri, responseHeaders)
        )
}

@OptIn(UnstableApi::class)
private class ApeExtractor(private val checkId3: Boolean = false) : Extractor {
    private lateinit var output: ExtractorOutput
    private lateinit var track: TrackOutput
    private val pcm = ParsableByteArray()
    private var reader: ApeReader? = null
    private var seekTimeUs: Long? = null

    // Media3 在重试和定位后会替换 ExtractorInput，连接的打开与关闭仍由原协议数据源负责。
    private val stream = AudioInputStream()

    override fun sniff(input: ExtractorInput): Boolean {
        val signature = ByteArray(4)
        if (!input.peekFully(signature, 0, 4, true)) return false
        if (signature.contentEquals(MAC)) return true
        // 仅对 .ape 文件检查前置 ID3v2，避免普通 MP3 预读整个封面。
        if (!checkId3) return false
        val header = ByteArray(10)
        input.resetPeekPosition()
        input.peekFully(header, 0, header.size)
        val tagSize = Id3TagReader.id3TagTotalSize(header) ?: return false
        input.advancePeekPosition(tagSize - header.size)
        return input.peekFully(signature, 0, 4, true) && signature.contentEquals(MAC)
    }

    override fun init(output: ExtractorOutput) {
        this.output = output
        track = output.track(0, C.TRACK_TYPE_AUDIO)
        output.endTracks()
    }

    override fun seek(position: Long, timeUs: Long) {
        if (position == 0L) reader = null
        seekTimeUs = if (reader == null) null else timeUs
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        stream.source = input
        val resumeUs = seekTimeUs ?: reader?.timeUs ?: 0L
        try {
            val audio = reader ?: ApeReader(stream).also {
                reader = it
                publishFormat(it)
            }
            // 首块使用请求的时间戳，避免采样点取整后被 Media3 当成定位前的数据丢弃。
            val timeUs = seekTimeUs?.also {
                audio.seek(stream, input.position, it)
                seekTimeUs = null
            } ?: audio.timeUs
            val size = audio.read(pcm.data)
            if (size == 0) return Extractor.RESULT_END_OF_INPUT
            pcm.setPosition(0)
            track.sampleData(pcm, size)
            track.sampleMetadata(timeUs, C.BUFFER_FLAG_KEY_FRAME, size, 0, null)
            return Extractor.RESULT_CONTINUE
        } catch (e: IOException) {
            // 断线时可能只读到半个压缩帧。重试从帧首重新解码，不能接着半帧读取。
            val audio = reader
            // 发布 seek 表后，断点续播可能立即取消首块读取。必须保留已解析的文件头。
            if (audio == null) {
                input.setRetryPosition(0, e)
            } else {
                seekTimeUs = resumeUs
                input.setRetryPosition(audio.positionAt(resumeUs), e)
            }
            throw e
        } catch (e: RuntimeException) {
            throw ParserException.createForMalformedContainer("Invalid or unsupported APE stream", e)
        }
    }

    private fun publishFormat(audio: ApeReader) {
        val info = audio.info
        pcm.reset(4096 * info.apeInfoBlockAlign)
        track.format(
            Format.Builder()
                .setContainerMimeType("audio/x-ape")
                .setSampleMimeType(MimeTypes.AUDIO_RAW)
                .setChannelCount(info.apeInfoChannels)
                .setSampleRate(info.apeInfoSampleRate)
                .setPcmEncoding(Util.getPcmEncoding(info.apeInfoBitsPerSample))
                .setMaxInputSize(pcm.limit())
                .build()
        )
        output.seekMap(object : SeekMap {
            override fun isSeekable() = true
            override fun getDurationUs() = audio.durationUs
            override fun getSeekPoints(timeUs: Long) =
                SeekMap.SeekPoints(SeekPoint(timeUs, audio.positionAt(timeUs)))
        })
    }

    override fun release() {
        reader = null
    }

    private companion object {
        val MAC = "MAC ".toByteArray(Charsets.US_ASCII)
    }
}

@OptIn(UnstableApi::class)
internal class AudioInputStream : InputStream() {
    lateinit var source: DataReader
    private val single = ByteArray(1)
    override fun read(): Int = if (read(single) == -1) -1 else single[0].toInt() and 0xff
    override fun read(bytes: ByteArray, offset: Int, length: Int) =
        source.read(bytes, offset, length)
}
