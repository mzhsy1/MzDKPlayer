package org.mz.mzdkplayer.ui.audioplayer

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import java.io.InputStream
import java.net.URL
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.datasource.FtpDataSource
import org.mz.mzdkplayer.data.datasource.SmbUtils
import org.mz.mzdkplayer.data.datasource.WebDavDataSource
import org.mz.mzdkplayer.data.model.AudioInfo
import org.mz.mzdkplayer.data.model.AudioItem
import org.mz.mzdkplayer.data.model.MediaHistoryRecord
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.Tools.saveCoverImageToInternalStorage
import org.mz.mzdkplayer.tool.metadata.createArtworkBitmap
import org.mz.mzdkplayer.tool.metadata.extractAudioInfoAndLyricsFromStream
import org.mz.mzdkplayer.tool.metadata.isApeAudio
import org.mz.mzdkplayer.tool.metadata.readApeAudioInfo
import org.mz.mzdkplayer.ui.audioplayer.components.*
import org.mz.mzdkplayer.ui.screen.common.showToast
import org.mz.mzdkplayer.ui.videoplayer.BackPress
import org.mz.mzdkplayer.viewmodel.AudioPlayerViewModel
import org.mz.mzdkplayer.viewmodel.AudioViewModel
import org.mz.mzdkplayer.viewmodel.MediaHistoryViewModel

// --- 主要 Composable ---

/** 播放历史的定时落盘间隔：播放中每隔这么久写一次数据库 */
private const val HISTORY_SAVE_INTERVAL_MS = 10_000L

/** 相比上一次落盘，播放位置至少要推进这么多毫秒，才值得再写一次库 */
private const val HISTORY_SAVE_MIN_DELTA_MS = 1_000L

@OptIn(UnstableApi::class)
@Composable
fun AudioPlayerScreen(
    mediaUri: String,
    dataSourceType: String,
    fileName: String,
    extraList: List<AudioItem>,
    currentIndex: Int,
    startMs: Long,
    connectionName: String,
    mediaHistoryViewModel: MediaHistoryViewModel,
    audioViewModel: AudioViewModel
) {
    val context = LocalContext.current
    val exoPlayer = rememberAudioPlayer(context, mediaUri, dataSourceType)
    val audioPlayerViewModel: AudioPlayerViewModel = viewModel()
    var backPressState by remember { mutableStateOf<BackPress>(BackPress.Idle) }
    var contentCurrentPosition by remember { mutableLongStateOf(startMs) }
    var isPlaying: Boolean by remember { mutableStateOf(exoPlayer.isPlaying) }
    var durationMs by remember(exoPlayer) { mutableLongStateOf(0L) }

    var audioInfo: AudioInfo? by remember { mutableStateOf(null) } // 存储 audioInfo，包含所有音频信息
    var currentMediaUri by remember { mutableStateOf(mediaUri) }
    var currentFileName by remember { mutableStateOf(fileName) } // 替换原来的 fileName 状态
    var isAudioInfoLoading by remember { mutableStateOf(true) } // 添加加载状态

    // 添加缓存状态，用于在单曲循环时恢复音频信息
    var cachedAudioInfo by remember { mutableStateOf<AudioInfo?>(null) }
    var currentAudioSessionId by remember { mutableIntStateOf(exoPlayer.audioSessionId) }
    BuilderMzAudioPlayer(exoPlayer, extraList, currentIndex, startMs, audioPlayerViewModel)

    // ==================== 播放进度持久化 ====================
    // 上一次写入数据库的播放位置，用于给「定时保存」去重，避免同一进度反复写库
    var lastSavedPosition by remember { mutableLongStateOf(-1L) }
    // 上一次落盘对应的曲目，换歌后用它重置去重基准（否则会拿上一首的位置和新歌比较）
    var lastSavedUri by remember { mutableStateOf(currentMediaUri) }

    // 统一的历史保存入口：「定时保存」和「退出保存」共用同一份逻辑。
    // 注意这里用 currentMediaUri / currentFileName（由 onMediaItemTransition 实时维护），
    // 而不是入参 mediaUri / fileName —— 后者永远是进入播放页时的第一首，
    // 换歌后会把当前进度写到第一首的记录上。
    val savePlaybackHistory: () -> Unit = {
        // 1. 获取播放器当前状态
        val currentPos = exoPlayer.currentPosition
        val totalDur = exoPlayer.duration

        // 2. 只要播放过（进度 > 0）且总时长有效，才保存
        if (currentPos > 0 && totalDur > 0) {
            val record = MediaHistoryRecord(
                mediaUri = currentMediaUri,
                fileName = currentFileName,
                playbackPosition = currentPos,
                mediaDuration = totalDur,
                // 处理协议名称显示的逻辑
                protocolName = if (dataSourceType == "LOCAL") "LOCAL" else dataSourceType,
                connectionName = connectionName,
                serverAddress = "test", // 如果你有真实的 server IP，请传入，否则留空或用占位符
                mediaType = "AUDIO",    // 明确标记为音频
                timestamp = System.currentTimeMillis()
            )

            // 3. 调用 ViewModel 保存 (ViewModel 内部会启动协程写入数据库)
            mediaHistoryViewModel.saveHistory(record)

            // 4. 记下这次落盘的曲目和位置，供定时任务去重
            lastSavedPosition = currentPos
            lastSavedUri = currentMediaUri
        }
    }

    // 让定时任务始终能拿到最新一版的保存逻辑
    val currentSavePlaybackHistory by rememberUpdatedState(savePlaybackHistory)

    // 定时保存：播放中每隔 HISTORY_SAVE_INTERVAL_MS 落一次盘。
    // 这样即使崩溃、断电或被系统回收进程，最多也只会丢一个间隔的进度，而不是整段收听记录。
    LaunchedEffect(exoPlayer) {
        while (true) {
            delay(HISTORY_SAVE_INTERVAL_MS)

            // 换歌了：重置去重基准，避免拿上一首的位置和新曲目做减法
            if (currentMediaUri != lastSavedUri) {
                lastSavedPosition = -1L
                lastSavedUri = currentMediaUri
            }

            // 只有真正在播放时才写。
            // ExoPlayer 的 isPlaying 等价于 playWhenReady && playbackState == STATE_READY，
            // 所以能走到这里时 duration / currentPosition 一定属于「当前曲目」，不会串到上一首；
            // 而换歌瞬间 onMediaItemTransition 触发时播放器会先转 BUFFERING（isPlaying = false），
            // 这段过渡窗口天然被跳过，不会把上一首的时长写到新曲目上。
            if (!exoPlayer.isPlaying) continue

            // 进度几乎没往前走（例如卡在同一帧），这次就没必要写库
            val currentPos = exoPlayer.currentPosition
            if (currentPos <= 0) continue
            if (abs(currentPos - lastSavedPosition) < HISTORY_SAVE_MIN_DELTA_MS) continue

            currentSavePlaybackHistory()
        }
    }

    // 当 Composable 离开组合时：先落盘，再释放资源
    DisposableEffect(Unit) {
        onDispose {
            // 退出前最后保存一次，保证库里是最新位置（播放到结尾、暂停后退出等场景）
            savePlaybackHistory()

            exoPlayer.release()
            // 彻底释放协议层的全局静态连接
            FtpDataSource.releaseGlobalResources()
            WebDavDataSource.releaseGlobalResources()
        }
    }
// 1. 状态：是否有录音权限
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val spectrumPermissionMessage = stringResource(R.string.ui_label_no_recording_permission_spectrum)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasAudioPermission = isGranted
        if (!isGranted) {
            showToast(context, spectrumPermissionMessage)
        }
    }

    // 3. 进入页面时自动检查并申请
    LaunchedEffect(Unit) {
        if (!hasAudioPermission) {
            launcher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    // 加载音频信息和歌词 - 使用 currentMediaUri 作为依赖项
    LaunchedEffect(currentMediaUri, audioPlayerViewModel.selectedAtIndex) {
        Log.d("AudioPlayerScreen", "Loading audio info for URI: $currentMediaUri")
        isAudioInfoLoading = true
        val cachedEntity = withContext(Dispatchers.IO) {
            audioViewModel.getAudioCacheByUri(currentMediaUri)
        }
        if (cachedEntity != null && cachedEntity.isDetailsLoaded&& cachedEntity.sampleRate.isNotBlank()) {
            Log.d("AudioPlayerScreen", "使用数据库缓存元数据")
            // 将数据库实体转换为 AudioInfo 对象
            audioInfo = AudioInfo(
                title = cachedEntity.title,
                artist = cachedEntity.artist,
                album = cachedEntity.album,
                durationSeconds = cachedEntity.duration / 1000, // 注意单位转换
                lyrics = cachedEntity.lyrics,
                artworkData = null, // 此时没有字节流
                localCoverPath = cachedEntity.localCoverPath,
                bit = cachedEntity.bit,
                bitsPerSample = cachedEntity.bitsPerSample,
                sampleRate = cachedEntity.sampleRate
                // 我们可以在 AudioInfo 里临时存一下这个 path，或者通过其他 State 传递
            ) // 如果你给 AudioInfo 加了字段的话
            isAudioInfoLoading = false
            // 如果已经加载好了，直接跳过后面的流解析逻辑
            return@LaunchedEffect
        }
        val uri = currentMediaUri
        val name = currentFileName
        try {
            val info = withContext(Dispatchers.IO) {
                // APE 提取器给播放器输出的是 PCM，元数据需要从原文件的 APEv2 标签读取。
                if (isApeAudio(name, uri)) {
                    return@withContext readApeAudioInfo(context, uri, dataSourceType, name)
                }
                val mimeType = when (uri.toUri().lastPathSegment?.substringAfterLast('.')?.lowercase()) {
                    "flac" -> "audio/flac"
                    "wav" -> "audio/wav"
                    "aac" -> "audio/aac"
                    "m4a" -> "audio/mp4"
                    "mp3" -> "audio/mpeg"
                    else -> withContext(Dispatchers.Main) {
                        exoPlayer.audioFormat?.sampleMimeType ?: "audio/mpeg"
                    }
                }
                val inputStream: InputStream? =
                    when (uri.toUri().scheme?.lowercase()) {
                        "smb" -> SmbUtils.openSmbFileInputStream(
                            uri.toUri(),
                            mimeType
                        )

                        "http", "https" -> {
                            when (dataSourceType) {
                                "WEBDAV" -> SmbUtils.openWebDavFileInputStream(
                                    uri.toUri(),
                                    mimeType
                                )

                                "HTTP" -> SmbUtils.openHTTPLinkXmlInputStream(
                                    uri,
                                    mimeType
                                )

                                else -> URL(uri).openStream()
                            }
                        }

                        "file" -> context.contentResolver.openInputStream(uri.toUri())
                            ?: throw java.io.IOException("Could not open file input stream for $uri")

                        "ftp" -> SmbUtils.openFtpFileInputStream(
                            uri.toUri(),
                            mimeType
                        )

                        "nfs" -> SmbUtils.openNfsFileInputStream(
                            uri.toUri(),
                            mimeType
                        )

                        else -> {
                            Log.w(
                                "AudioPlayerScreen",
                                "Unsupported scheme for URI: $uri"
                            )
                            null
                        }
                    }
                inputStream?.use { extractAudioInfoAndLyricsFromStream(context, it, mimeType, name) }
            }
            audioInfo = info
            cachedAudioInfo = info
            if (info != null) {
                val savedCoverPath = withContext(Dispatchers.IO) {
                    saveCoverImageToInternalStorage(context, uri, info.artworkData)
                }
                audioViewModel.updateAudioInfo(
                    uri = uri,
                    info = info,
                    localCoverPath = savedCoverPath,
                    duration = exoPlayer.duration.takeIf { it > 0 } ?: (info.durationSeconds ?: 0L) * 1000,
                    isDetailsLoaded = true
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("AudioPlayerScreen", "Failed to load audio info or lyrics from $uri", e)
        } finally {
            isAudioInfoLoading = false
        }

    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && exoPlayer.repeatMode == Player.REPEAT_MODE_ONE) {
                    cachedAudioInfo?.let { audioInfo = it }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                super.onMediaItemTransition(mediaItem, reason)
                Log.d("onMediaItemTransition", mediaItem?.localConfiguration?.uri.toString())

                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                    val newUri = mediaItem?.localConfiguration?.uri?.toString() ?: return
                    Log.d("onMediaItemTransition", "Transitioning to new URI: $newUri")
                    currentMediaUri = newUri
                    contentCurrentPosition = exoPlayer.currentPosition
                    audioInfo = null
                    isAudioInfoLoading = true
                    val index = exoPlayer.currentMediaItemIndex
                    audioPlayerViewModel.selectedAtIndex = index
                    currentFileName = extraList.getOrNull(index)?.fileName
                        ?: Tools.extractFileNameFromUri(newUri.substringBefore('?'))
                } else {
                    Log.d("onMediaItemTransition", "Repeat transition - keeping current audio info")
                }
            }

            override fun onIsPlayingChanged(isExoPlaying: Boolean) {
                isPlaying = isExoPlaying
            }

            override fun onPlayerError(error: PlaybackException) {
                super.onPlayerError(error)
                Log.e("AudioPlayerScreen", "Player error: ${error.message}", error)

                // 如果是FLAC格式的解析错误，尝试使用通用音频格式
                if (error.cause?.message?.contains("contentIsMalformed") == true) {
                    Log.w("AudioPlayerScreen", "FLAC parsing error detected, continuing...")
                    // 不要中断播放，只是记录错误
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                super.onPositionDiscontinuity(oldPosition, newPosition, reason)
                contentCurrentPosition = newPosition.positionMs
            }

            override fun onEvents(player: Player, events: Player.Events) {
                durationMs = player.duration.coerceAtLeast(0L)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                super.onAudioSessionIdChanged(audioSessionId)
                Log.d("audioSessionIdC", "Got new ID: $audioSessionId")
                // 当 ID 变化且有效时，更新状态
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    currentAudioSessionId = audioSessionId
                }
            }
        }

        exoPlayer.addListener(listener)

        // 再次检查初始值（防止监听器绑定前ID已经生成）
        if (exoPlayer.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            currentAudioSessionId = exoPlayer.audioSessionId
        }

        onDispose {
            exoPlayer.removeListener(listener)
        }
    }
    // 跳转时由 onPositionDiscontinuity 立即同步，正常播放时定时更新。
    LaunchedEffect(exoPlayer, isPlaying) {
        contentCurrentPosition = exoPlayer.currentPosition
        while (isPlaying) {
            delay(200)
            contentCurrentPosition = exoPlayer.currentPosition
        }
    }

    // 处理双击返回退出逻辑
    LaunchedEffect(key1 = backPressState) {
        if (backPressState == BackPress.InitialTouch) {
            delay(2000.milliseconds) // 2秒延迟
            backPressState = BackPress.Idle // 重置状态
        }
    }
    val exitMessage = stringResource(R.string.ui_label_press_again_to_exit)
    BackHandler(backPressState == BackPress.Idle) {
        backPressState = BackPress.InitialTouch
        // 提示必须在按键回调里发：原来写在组合里的 if (showToast) 属于组合期副作用，
        // 播放页每次重组都会重新 show 一遍、把 3 秒的自动消失计时重置，
        // 于是提示有时正常消失、有时一直挂在屏幕上（与视频播放页同一处问题）
        showToast(context, exitMessage)
    }

    val playFocus = remember { FocusRequester() }
    val queueVisible = audioPlayerViewModel.atpVisibility
    LaunchedEffect(queueVisible) {
        if (!queueVisible) playFocus.requestFocus()
    }

    // 封面只解码一次，唱片和背景取色共用，切歌时取消上一张的解码结果。
    val coverBitmap by produceState<Bitmap?>(null, audioInfo, currentMediaUri) {
        val info = audioInfo
        value = withContext(Dispatchers.IO) {
            info?.artworkData?.takeIf { it.isNotEmpty() }?.let(::createArtworkBitmap)
                ?: info?.localCoverPath?.takeIf { it.isNotBlank() }?.let(BitmapFactory::decodeFile)
        }
    }

    Box(
        Modifier.fillMaxSize().onKeyEvent { event ->
            when (event.key) {
                Key.Menu, Key.ButtonY -> {
                    audioPlayerViewModel.atpVisibility = true
                    true
                }
                else -> false
            }
        }
    ) {
        // --- 背景层 ---
        AudioPlayerBackground(
            coverBitmap = coverBitmap,
            isPlaying = isPlaying,
            currentAudioSessionId = currentAudioSessionId,
            hasAudioPermission = hasAudioPermission
        )

        // --- 内容层 ---
        AudioPlayerMainContent(
            audioInfo = audioInfo,
            isAudioInfoLoading = isAudioInfoLoading,
            currentFileName = currentFileName,
            coverBitmap = coverBitmap,
            isPlaying = isPlaying,
            currentPositionProvider = { contentCurrentPosition },
            player = exoPlayer,
            durationMs = durationMs,
            playFocus = playFocus,
            queueVisible = queueVisible,
            onShowQueue = { audioPlayerViewModel.atpVisibility = true }
        )

        // --- 浮层：侧边播放列表 ---
        AudioPlaylistSidePanel(
            isVisible = queueVisible,
            onVisibilityChange = {
                audioPlayerViewModel.atpVisibility = it
                if (!it) audioPlayerViewModel.atpFocus = false
            },
            audioPlayerViewModel = audioPlayerViewModel,
            extraList = extraList,
            exoPlayer = exoPlayer,
            modifier = Modifier.align(AbsoluteAlignment.CenterRight)
        )
    }
}
