package org.mz.mzdkplayer.tool.metadata

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import org.mz.mzdkplayer.data.model.AudioInfo
import org.mz.mzdkplayer.player.exo.ape.ApeReader
import org.mz.mzdkplayer.player.exo.ape.AudioInputStream
import org.mz.mzdkplayer.player.exo.selectedDataSourceFactory
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

fun isApeAudio(fileName: String, uri: String): Boolean =
    fileName.endsWith(".ape", ignoreCase = true) ||
        uri.substringBefore('?').substringBefore('#').endsWith(".ape", ignoreCase = true)

/** 在 IO 线程读取 APE 文件头和末尾的 APEv2 标签。即使远程服务器不支持范围请求也能显示基本信息。 */
@OptIn(UnstableApi::class)
fun readApeAudioInfo(context: Context, uri: String, dataSourceType: String, fileName: String): AudioInfo {
    val factory = selectedDataSourceFactory(uri, dataSourceType, context)
    val spec = DataSpec(uri.toUri())
    val headerSource = factory.createDataSource()
    val length: Long
    val reader = try {
        length = headerSource.open(spec)
        ApeReader(AudioInputStream().apply { source = headerSource })
    } finally {
        headerSource.close()
    }
    val tags = try {
        readApeTags(length) { position, size ->
            val range = factory.createDataSource()
            try {
                range.open(spec.subrange(position, size.toLong()))
                DataSourceUtil.readExactly(range, size)
            } finally {
                range.close()
            }
        }
    } catch (_: IOException) {
        emptyMap()
    }
    val fallback = AudioNameParser.parse(fileName)
    fun text(key: String) = tags[key]?.toString(Charsets.UTF_8)?.trimEnd('\u0000')
        ?.replace("\u0000", " / ")?.trim()?.takeIf { it.isNotEmpty() }

    // APEv2 封面是以零结尾的文件名，紧接图片字节。
    val cover = tags["cover art (front)"]?.let { data ->
        val start = data.indexOf(0) + 1
        if (start in 1 until data.size) data.copyOfRange(start, data.size) else null
    }
    return AudioInfo(
        title = text("title") ?: fallback.title,
        artist = text("artist") ?: fallback.artist,
        album = text("album") ?: fallback.album,
        year = text("year"),
        track = text("track"),
        genre = text("genre"),
        lyrics = text("lyrics") ?: text("unsyncedlyrics"),
        artworkData = cover,
        localCoverPath = "",
        durationSeconds = reader.durationUs / 1_000_000,
        bit = if (length > 0 && reader.durationUs > 0) length * 8000 / reader.durationUs else null,
        sampleRate = reader.info.apeInfoSampleRate.toString(),
        bitsPerSample = reader.info.apeInfoBitsPerSample
    )
}

/** 标签长度包含 32 字节 footer，不包含可选的 header。兼容尾部另有 ID3v1 的文件。 */
internal fun readApeTags(length: Long, read: (Long, Int) -> ByteArray): Map<String, ByteArray> {
    if (length < 160) return emptyMap()
    val tail = read(length - 160, 160)
    val footer = if (String(tail, 32, 3, Charsets.US_ASCII) == "TAG") 0 else 128
    if (String(tail, footer, 8, Charsets.US_ASCII) != "APETAGEX") return emptyMap()
    val header = ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN)
    val size = header.getInt(footer + 12)
    val count = header.getInt(footer + 16)
    val start = length - 160 + footer + 32 - size
    if (size !in 33..16 * 1024 * 1024 || count !in 1..65536 || start < 0) return emptyMap()

    val bytes = read(start, size - 32)
    val fields = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    val tags = mutableMapOf<String, ByteArray>()
    repeat(count) {
        if (fields.remaining() < 10) return tags
        val valueSize = fields.int
        val type = (fields.int ushr 1) and 3
        val keyStart = fields.position()
        while (fields.hasRemaining() && fields.get().toInt() != 0) {
            if (fields.position() - keyStart > 255) return tags
        }
        if (valueSize !in 0..fields.remaining()) return tags
        val key = String(bytes, keyStart, fields.position() - keyStart - 1, Charsets.US_ASCII).lowercase()
        if (type == 0 || (type == 1 && key == "cover art (front)")) {
            tags[key] = ByteArray(valueSize).also { fields.get(it) }
        } else {
            fields.position(fields.position() + valueSize)
        }
    }
    return tags
}
