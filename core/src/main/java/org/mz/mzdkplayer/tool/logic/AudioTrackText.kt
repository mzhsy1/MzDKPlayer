package org.mz.mzdkplayer.tool.logic

import org.mz.mzdkplayer.player.core.MzBasicTrack
import org.mz.mzdkplayer.tool.Tools
import java.util.Locale

data class AudioTrackText(val headline: String, val details: String)

/** 按音轨列表顺序编号。Exo 的组索引还包含视频和字幕，VLC 的关闭项不占用编号。 */
fun audioTrackTexts(
    tracks: List<MzBasicTrack>,
    locale: Locale,
    offLabel: String,
    trackLabel: (Int) -> String,
    channelLabel: (Int) -> String,
): List<AudioTrackText> {
    var number = 0
    return tracks.map { track ->
        if (track.id == "-1" && track.rawData == -1) {
            return@map AudioTrackText(offLabel, "")
        }

        val ordinal = trackLabel(++number)
        val language = when (val code = track.language.trim().lowercase()) {
            "", "und", "unknown", "null" -> null
            else -> Tools.getFullLanguageName(code)
        }
        val codec = audioCodecLabel(track.mimeType)
        val bitrate = when {
            track.bitrate >= 1000 -> "${track.bitrate / 1000} kbps"
            track.bitrate > 0 -> "${track.bitrate} bps"
            else -> null
        }
        val headline = listOfNotNull(ordinal, language ?: codec, bitrate)
        val details = listOfNotNull(
            codec.takeIf { language != null },
            track.channelCount.takeIf { it > 0 }?.let(channelLabel),
            track.sampleRate.takeIf { it > 0 }?.let { String.format(locale, "%.1f kHz", it / 1000.0) },
            track.name.trim().takeUnless {
                it.isEmpty() || it.equals(ordinal, true) || it.equals("Track $number", true) ||
                    it == "Audio ${track.index}" || it.equals(language, true) || it.equals(codec, true)
            },
        )
        AudioTrackText(headline.joinToString(" · "), details.joinToString(" · "))
    }
}

/** 兼容 Media3 的 MIME、VLC 的 FourCC 和编码全称，保留未知但有效的编码标识。 */
private fun audioCodecLabel(type: String): String? = when (val codec = type.trim().lowercase()) {
    "", "null", "unknown", "und", "audio/x-unknown", "audio/unknown" -> null
    "audio/ac3", "a52", "ac-3", "a52 audio (aka ac3)", "a/52 audio (aka ac3)" -> "AC3"
    "audio/eac3", "ec-3", "eac3", "a/52 b audio (aka e-ac3)", "a52 b audio (aka e-ac3)" -> "E-AC3"
    "audio/eac3-joc" -> "E-AC3 JOC"
    "truehd audio", "truehd" -> "Dolby TrueHD"
    "audio/mp4a-latm", "mp4a", "aac audio", "mpeg aac audio" -> "AAC"
    "dts audio" -> "DTS"
    "audio/vnd.dts.hd", "dtsh" -> "DTS-HD"
    "mpeg audio layer 3" -> "MP3"
    else -> Tools.inferAudioFormatType(codec).substringBefore(" (")
}
