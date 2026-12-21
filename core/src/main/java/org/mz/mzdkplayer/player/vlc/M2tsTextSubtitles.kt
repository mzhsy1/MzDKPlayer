package org.mz.mzdkplayer.player.vlc

import androidx.core.net.toUri
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.text.SubtitleParser
import androidx.media3.extractor.text.ssa.SsaParser
import androidx.media3.extractor.text.subrip.SubripParser
import androidx.media3.extractor.text.webvtt.WebvttParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.data.datasource.LimitedInputStream
import org.mz.mzdkplayer.data.datasource.SmbUtils
import org.mz.mzdkplayer.player.core.MzBasicTrack
import org.mz.mzdkplayer.tool.logic.StreamSizePolicy

/**
 * VLC 的 TS 节目和 addSlave 创建的字幕可能分属不同节目。对 M2TS 单文件，
 * 由应用的字幕层显示外挂文本，音视频、内嵌字幕和播放时钟仍由 VLC 管理。
 */
internal object M2tsTextSubtitles {
    private val textExtensions = setOf("srt", "ass", "ssa", "vtt")
    private val languageTag = Regex("[a-zA-Z]{2,3}(?:-[a-zA-Z]{2,4})*")

    fun track(videoName: String, uri: String, name: String): MzBasicTrack? {
        val extension = name.substringAfterLast('.', "").lowercase()
        if (extension !in textExtensions) return null
        val suffix = name.removePrefix(videoName.substringBeforeLast('.') + ".")
        val language = suffix.substringBefore('.', "").takeIf { languageTag.matches(it) }.orEmpty()
        return MzBasicTrack(
            id = "external:$name",
            index = -1,
            name = "[外部加载] $suffix",
            language = language,
            mimeType = extension.uppercase(),
            isSelected = false,
            rawData = uri,
        )
    }

    fun merge(native: List<MzBasicTrack>, external: Collection<MzBasicTrack>, selected: String?): List<MzBasicTrack> {
        if (external.isEmpty()) return native
        val tracks = native.toMutableList()
        if (tracks.none { it.id == "-1" }) {
            tracks.add(0, MzBasicTrack("-1", 0, "", native.none { it.isSelected }, rawData = -1))
        }
        tracks.addAll(external)
        return tracks.mapIndexed { index, track ->
            track.copy(index = index, isSelected = selected?.let { it == track.id } ?: track.isSelected)
        }
    }

    @UnstableApi
    suspend fun display(
        track: MzBasicTrack,
        dataSourceType: String,
        positionMs: () -> Long,
        emit: (CueGroup) -> Unit,
    ) {
        // 仅按需读取当前选择的字幕，切轨时取消上一条的同步任务。
        val subtitle = withContext(Dispatchers.IO) {
            val uri = (track.rawData as String).toUri()
            val stream = when (uri.scheme?.lowercase()) {
                "smb" -> SmbUtils.openSmbFileInputStream(uri, "text")
                "ftp" -> SmbUtils.openFtpFileInputStream(uri, "text")
                "nfs" -> SmbUtils.openNfsFileInputStream(uri, "text")
                "http", "https" -> if (dataSourceType == "WEBDAV") {
                    SmbUtils.openWebDavFileInputStream(uri, "text")
                } else {
                    SmbUtils.openHTTPLinkXmlInputStream(uri.toString(), "text")
                }
                else -> LimitedInputStream(SmbUtils.openLocalFileInputStream(uri), StreamSizePolicy.MAX_BYTES)
            }
            val bytes = stream.use { it.readBytes() }
            val parser: SubtitleParser = when (track.mimeType) {
                "SRT" -> SubripParser()
                "ASS", "SSA" -> SsaParser()
                "VTT" -> WebvttParser()
                else -> error("Unsupported subtitle format")
            }
            parser.parseToLegacySubtitle(bytes, 0, bytes.size).also { require(it.eventTimeCount > 0) }
        }

        // 每次按实际播放时间查询，暂停、快进、倍速和调整字幕延迟都不需要重置计时器。
        var lastEvent = Int.MIN_VALUE
        while (currentCoroutineContext().isActive) {
            val timeUs = positionMs() * 1000L
            val nextEvent = subtitle.getNextEventTimeIndex(timeUs)
            if (nextEvent != lastEvent) {
                emit(CueGroup(subtitle.getCues(timeUs), timeUs))
                lastEvent = nextEvent
            }
            delay(80)
        }
    }
}
