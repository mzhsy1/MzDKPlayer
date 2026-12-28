package org.mz.mzdkplayer.ui.audioplayer.components

import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import org.mz.mzdkplayer.data.datasource.FtpDataSourceFactory
import org.mz.mzdkplayer.data.datasource.NFSDataSourceFactory
import org.mz.mzdkplayer.data.datasource.SmbDataSourceConfig
import org.mz.mzdkplayer.data.datasource.SmbDataSourceFactory
import org.mz.mzdkplayer.data.datasource.WebDavDataSourceFactory
import org.mz.mzdkplayer.data.model.AudioItem
import org.mz.mzdkplayer.player.exo.ape.MusicExtractorsFactory
import org.mz.mzdkplayer.viewmodel.AudioPlayerViewModel

@Composable
internal fun BuilderMzAudioPlayer(
    exoPlayer: ExoPlayer,
    extraList: List<AudioItem>,
    currentIndex: Int,
    startMs: Long,
    audioPlayerViewModel: AudioPlayerViewModel
) {
    LaunchedEffect(exoPlayer) {
        val mediaItems = extraList.map { track ->
            val uri = if (track.uri.startsWith("/")) "file://${track.uri}" else track.uri
            MediaItem.fromUri(uri)
        }
        // 一次指定起始曲目和断点，避免先加载第 0 首的封面和歌词。
        exoPlayer.setMediaItems(mediaItems, currentIndex, startMs)
        audioPlayerViewModel.selectedAtIndex = currentIndex
        exoPlayer.prepare()
    }
}

@OptIn(UnstableApi::class)
@Composable
fun rememberAudioPlayer(context: Context, mediaUri: String, dataSourceType: String) =
    remember(mediaUri) {

        // 配置 RenderersFactory
        val renderersFactory = DefaultRenderersFactory(context).apply {
            //setExtensionRendererMode(EXTENSION_RENDERER_MODE_PREFER)
            setEnableAudioFloatOutput(true)
            setEnableDecoderFallback(true)
        }

        // 根据 URI 协议选择合适的数据源工厂
        val dataSourceFactory = if (mediaUri.startsWith("smb://") && dataSourceType == "SMB") {
            // SMB 协议 1 * 1024 * 1024防止卡顿
            SmbDataSourceFactory(SmbDataSourceConfig(bufferSizeBytes = 1 * 1024 * 1024, socketBufferSizeBytes = 1 * 1024 * 1024))
        } else if ((mediaUri.startsWith("file://") || mediaUri.startsWith("/")) && dataSourceType == "LOCAL") {
            // 本地文件协议或绝对路径
            DefaultDataSource.Factory(context)
        } else if ((mediaUri.startsWith("http://") || mediaUri.startsWith("https://")) && dataSourceType == "WEBDAV") {
            WebDavDataSourceFactory()
        } else if ((mediaUri.startsWith("ftp://")) && dataSourceType == "FTP") {
            FtpDataSourceFactory()
        } else if ((mediaUri.startsWith("nfs://")) && dataSourceType == "NFS") {
            NFSDataSourceFactory()
        } else if ((mediaUri.startsWith("http://") || mediaUri.startsWith("https://")) && dataSourceType == "HTTP") {
            DefaultHttpDataSource.Factory()
        } else {
            // 其他情况（如 http/https），使用默认的 HTTP 数据源
            DefaultHttpDataSource.Factory()
        }

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                30000,  // minBufferMs: 最小缓冲时间
                120000, // maxBufferMs: 最大缓冲时间 (减少到 2 分钟)
                2000,   // bufferForPlaybackMs: 开始播放前缓冲时间
                5000    // bufferForPlaybackAfterRebufferMs: 重新缓冲后恢复播放前缓冲时间
            )
            .setTargetBufferBytes(C.LENGTH_UNSET)
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(5000, true) // 添加回退缓冲，允许 seek 回退 5 秒
            .build()


        ExoPlayer.Builder(context)
            .setSeekForwardIncrementMs(30000)
            .setSeekBackIncrementMs(30000)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(dataSourceFactory, MusicExtractorsFactory())
            )
            .setRenderersFactory(renderersFactory)
            .build()
            .apply {
                playWhenReady = true
                repeatMode = Player.REPEAT_MODE_OFF // 设置为循环播放整个播放列表
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA) // 媒体播放
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC) // 音乐内容
                    .build()
                setAudioAttributes(audioAttributes, true) // true 表示处理音频焦点
            }
    }



