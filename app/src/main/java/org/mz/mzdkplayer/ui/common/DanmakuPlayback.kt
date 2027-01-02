package org.mz.mzdkplayer.ui.common

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.kuaishou.akdanmaku.data.DanmakuItemData
import com.kuaishou.akdanmaku.render.SimpleRenderer
import com.kuaishou.akdanmaku.ui.DanmakuPlayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.danmaku.DanmakuData
import org.mz.mzdkplayer.danmaku.danmakuConfigFor
import org.mz.mzdkplayer.danmaku.loadDanmakuIfEnabled
import org.mz.mzdkplayer.danmaku.pushDanmakuConfig
import org.mz.mzdkplayer.danmaku.toDanmakuItems
import org.mz.mzdkplayer.data.datasource.SmbUtils
import org.mz.mzdkplayer.data.repository.DanmakuSettingsManager
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.viewmodel.VideoPlayerViewModel
import java.net.URL

@Composable
internal fun rememberDanmakuPlayer(
    mediaUri: String,
    dataSourceType: String,
    player: IMzPlayer,
    isPlaying: Boolean,
    viewModel: VideoPlayerViewModel,
): DanmakuPlayer {
    val context = LocalContext.current
    val danmakuPlayer = rememberDanmakuRenderer(mediaUri, dataSourceType)

    // ViewModel 可能还保留着上一个视频的开关，先恢复本地设置再允许读取 XML。
    var settingsReady by remember(danmakuPlayer) { mutableStateOf(false) }
    LaunchedEffect(danmakuPlayer) {
        val saved = DanmakuSettingsManager(context).loadSettings()
        viewModel.danmakuVisibility = saved.isSwitchEnabled
        viewModel.danmakuConfig = viewModel.danmakuConfigFor(saved)
        danmakuPlayer.pushDanmakuConfig(viewModel.danmakuConfig)
        settingsReady = true
    }

    val enabled = settingsReady && viewModel.danmakuVisibility
    val loaded = rememberDanmakuLoaded(danmakuPlayer, mediaUri, dataSourceType, enabled)

    // 首次加载完成、播放中打开弹幕或暂停后继续，都按视频的当前进度同步。
    LaunchedEffect(danmakuPlayer, player, loaded, enabled, isPlaying) {
        if (!loaded) return@LaunchedEffect
        if (enabled && isPlaying) {
            danmakuPlayer.start(viewModel.danmakuConfig)
            danmakuPlayer.seekTo(player.currentPosition)
        } else {
            danmakuPlayer.pause()
        }
    }
    return danmakuPlayer
}

@Composable
internal fun rememberDanmakuRenderer(mediaUri: String, dataSourceType: String): DanmakuPlayer {
    val danmakuPlayer = remember(mediaUri, dataSourceType) { DanmakuPlayer(SimpleRenderer()) }
    DisposableEffect(danmakuPlayer) {
        onDispose { danmakuPlayer.release() }
    }
    return danmakuPlayer
}

// updateData 会追加数据。每个渲染器只提交一次，调整过滤条件和时间轴时复用这份列表。
@Composable
internal fun rememberDanmakuLoaded(
    danmakuPlayer: DanmakuPlayer,
    mediaUri: String,
    dataSourceType: String,
    enabled: Boolean,
    toItems: (List<DanmakuData>) -> List<DanmakuItemData> = { it.toDanmakuItems() },
    onLoaded: (List<DanmakuItemData>) -> Unit = {},
): Boolean {
    val context = LocalContext.current
    var loaded by remember(danmakuPlayer) { mutableStateOf(false) }
    LaunchedEffect(danmakuPlayer, enabled) {
        if (loaded) return@LaunchedEffect
        try {
            val data = loadDanmakuIfEnabled(enabled) {
                val uri = if (dataSourceType == "NFS") {
                    SmbUtils.getDanmakuNfsUri(mediaUri.toUri())
                } else {
                    SmbUtils.getDanmakuSmbUri(mediaUri.toUri())
                }
                when (uri.scheme?.lowercase()) {
                    "smb" -> SmbUtils.openSmbFileInputStream(uri, "video")
                    "http", "https" -> when (dataSourceType) {
                        "WEBDAV" -> SmbUtils.openWebDavFileInputStream(uri, "video")
                        "HTTP" -> SmbUtils.openHTTPLinkXmlInputStream(uri.toString(), "video")
                        else -> URL(uri.toString()).openStream()
                    }
                    "file" -> context.contentResolver.openInputStream(uri)
                    "ftp" -> SmbUtils.openFtpFileInputStream(uri, "video")
                    "nfs" -> SmbUtils.openNfsFileInputStream(uri, "video")
                    else -> null
                }
            } ?: return@LaunchedEffect
            val items = withContext(Dispatchers.Default) { toItems(data) }
            danmakuPlayer.updateData(items)
            onLoaded(items)
            loaded = true
            Log.i("DanmakuPlayback", "Sent ${items.size} danmaku items to player.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("DanmakuPlayback", "Failed to load danmaku ($dataSourceType): ${e.javaClass.simpleName}")
        }
    }
    return loaded
}
