package org.mz.mzdkplayer.ui.audioplayer.components

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.AudioInfo
import org.mz.mzdkplayer.tool.metadata.AudioNameParser
import org.mz.mzdkplayer.tool.metadata.parseLrc
import java.util.Locale

internal val VinylAccent = Color(0xFFFFD69A)
internal val VinylWhite = Color(0xFFFFFAF3)

@Composable
internal fun AudioPlayerMainContent(
    audioInfo: AudioInfo?,
    isAudioInfoLoading: Boolean,
    currentFileName: String,
    coverBitmap: Bitmap?,
    isPlaying: Boolean,
    currentPositionProvider: () -> Long,
    player: Player,
    durationMs: Long,
    playFocus: FocusRequester,
    queueVisible: Boolean,
    onShowQueue: () -> Unit
) {
    val lyrics = audioInfo?.lyrics.orEmpty().trim()
    val entries = remember(lyrics) { parseLrc(lyrics) }
    // 读标签时保留上一首的布局，避免每次换歌都先把控制区移到右边。
    val loading = isAudioInfoLoading && audioInfo == null
    var lastHadLyrics by remember { mutableStateOf(true) }
    if (!loading) SideEffect { lastHadLyrics = lyrics.isNotBlank() }
    val compact = queueVisible || (if (loading) lastHadLyrics else lyrics.isNotBlank())

    // 无歌词时打开队列会改变唱片所在的列，移动时保留旋转角度和唱臂状态。
    val record = remember {
        movableContentOf { cover: Bitmap?, playing: Boolean, modifier: Modifier ->
            AlbumCoverDisplay(cover, playing, modifier)
        }
    }

    // 控制区始终在同一个组合位置，异步读取歌词或切歌重排时保留遥控器焦点。
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(54.dp)
    ) {
        if (!compact) {
            record(coverBitmap, isPlaying, Modifier.weight(1f))
        }
        Column(
            modifier = Modifier
                .weight(if (compact) 0.43f else 1f)
                .fillMaxHeight()
                .padding(vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (compact) {
                record(coverBitmap, isPlaying, Modifier.weight(1f).fillMaxWidth())
                Spacer(Modifier.height(18.dp))
            }
            TrackDetails(audioInfo, currentFileName, loading, compact)
            Spacer(Modifier.height(if (compact) 12.dp else 28.dp))
            AudioPlayerControls(
                player = player,
                isPlaying = isPlaying,
                currentPositionProvider = currentPositionProvider,
                durationMs = durationMs,
                playFocus = playFocus,
                onShowQueue = onShowQueue
            )
            if (!compact && !loading) {
                Row(
                    Modifier.padding(top = 26.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painterResource(R.drawable.lyrics24dp),
                        contentDescription = null,
                        tint = VinylWhite.copy(alpha = 0.55f),
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = stringResource(R.string.ui_label_no_lyrics_yet),
                        fontSize = 14.sp,
                        color = VinylWhite.copy(alpha = 0.6f)
                    )
                }
            }
        }
        if (lyrics.isNotBlank()) {
            ScrollableLyricsView(
                currentPositionProvider = currentPositionProvider,
                parsedLyrics = entries,
                lyrics = lyrics,
                modifier = Modifier.weight(0.57f).fillMaxHeight()
            )
        } else if (compact) {
            Spacer(Modifier.weight(0.57f))
        }
    }
}

@Composable
private fun TrackDetails(
    info: AudioInfo?,
    fileName: String,
    loading: Boolean,
    compact: Boolean
) {
    val fallback = remember(fileName) { AudioNameParser.parse(fileName) }
    // 元数据解析器和旧缓存都可能返回固定的占位值。
    val title = info?.title?.takeUnless { it.isBlank() || it == "未知标题" } ?: fallback.title
    val artist = (info?.artist ?: fallback.artist).takeUnless { it.isBlank() || it == "未知艺术家" }
    val album = (info?.album ?: fallback.album).takeUnless { it.isBlank() || it == "未知专辑" }
    Text(
        text = title,
        color = VinylWhite,
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.Bold,
        fontSize = if (compact) 23.sp else 30.sp,
        lineHeight = if (compact) 29.sp else 38.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
    Text(
        text = if (loading) stringResource(R.string.ui_label_loading) else
            listOfNotNull(artist, album).joinToString("  ·  ").ifEmpty {
                stringResource(R.string.ui_label_unknown_singer)
            },
        modifier = Modifier.padding(top = 4.dp),
        color = VinylWhite.copy(alpha = 0.72f),
        fontSize = if (compact) 15.sp else 18.sp,
        lineHeight = 22.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    val quality = remember(info, fileName) {
        buildList {
            fileName.substringAfterLast('.', "").uppercase(Locale.ROOT)
                .takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }
                ?.let { add(it) }
            info?.bitsPerSample?.takeIf { it > 0 }?.let { add("$it bit") }
            info?.sampleRate?.toIntOrNull()?.takeIf { it > 0 }?.let {
                add("${(it / 1000.0).toString().removeSuffix(".0")} kHz")
            }
            info?.bit?.takeIf { it > 0 }?.let { add("$it kbps") }
        }.joinToString("   ·   ")
    }
    if (quality.isNotEmpty()) {
        Text(
            text = quality,
            modifier = Modifier.padding(top = 7.dp),
            color = VinylAccent,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.35.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
