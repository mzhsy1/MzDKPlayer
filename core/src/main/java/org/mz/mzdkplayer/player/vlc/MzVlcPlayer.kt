package org.mz.mzdkplayer.player.vlc



import android.content.Context

import android.graphics.Color

import android.net.Uri

import android.util.Log

import org.mz.mzdkplayer.common.MzToastManager

import androidx.compose.foundation.layout.fillMaxSize

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

import kotlinx.coroutines.Dispatchers

import kotlinx.coroutines.delay

import kotlinx.coroutines.flow.MutableStateFlow

import kotlinx.coroutines.flow.StateFlow

import kotlinx.coroutines.flow.asStateFlow

import kotlinx.coroutines.launch

import kotlinx.coroutines.SupervisorJob

import kotlinx.coroutines.cancel

import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi

import org.mz.mzdkplayer.player.core.IMzPlayer

import org.mz.mzdkplayer.player.core.MzAspectRatio

import org.mz.mzdkplayer.player.core.MzBasicTrack

import org.mz.mzdkplayer.player.core.MzIsoTitle

import org.mz.mzdkplayer.player.core.MzVideoTrack

import org.mz.mzdkplayer.data.repository.PlaybackPreferenceRepository

import org.mz.mzdkplayer.data.repository.SettingsRepository

import org.mz.mzdkplayer.data.datasource.FtpDataSource

import org.mz.mzdkplayer.tool.logic.PlaybackPreference

import org.mz.mzdkplayer.tool.logic.PlaybackPreferenceLogic

import org.mz.mzdkplayer.tool.logic.PlaybackTrackRef


import org.mz.mzdkplayer.tool.logic.SubtitleOffsetLogic
import org.mz.mzdkplayer.tool.logic.SubtitleTextSize

import org.mz.mzdkplayer.tool.Tools

import org.mz.mzdkplayer.data.datasource.WebDavDataSource

import org.mz.mzdkplayer.viewmodel.SettingsViewModel



import org.mz.mzdkplayer.viewmodel.VideoPlayerStatus

import org.videolan.libvlc.LibVLC

import org.videolan.libvlc.Media

import org.videolan.libvlc.MediaPlayer

import org.videolan.libvlc.interfaces.IMedia

import org.videolan.libvlc.util.VLCVideoLayout

import kotlin.collections.mapIndexed

import kotlin.time.Duration.Companion.milliseconds

import androidx.core.net.toUri


@UnstableApi

class MzVlcPlayer(

    private val context: Context,

    private val mediaUri: String,

    private val dataSourceType: String,

// 如果需要，可以把语言偏好也传进来

    settingsViewModel: SettingsViewModel

) : IMzPlayer {

    val isPassthroughEnabled = settingsViewModel.uiState.value.enablePassthrough // 获取当前的设置状态

    val preferredAudioLang: String = settingsViewModel.uiState.value.audioLang

    val preferredTextLang: String =settingsViewModel.uiState.value.subLang

    private val isNetworkProtocol: Boolean by lazy {

        val lower = mediaUri.lowercase()

        lower.startsWith("http://") || lower.startsWith("https://") ||

                lower.startsWith("ftp://") || lower.startsWith("smb://") ||

                lower.startsWith("nfs://") || lower.startsWith("rtsp://") ||

                lower.startsWith("rtmp://") ||

                !lower.startsWith("file:///") // 其他全部当网络处理

    }

// 0. 字幕字体：优先用户在设置里挑的第三方字体，否则用内置的得意黑。
//    精简版 aar 的字幕字体补丁支持直接传字体文件的绝对路径（以前只能传字体族名）。

    private val m2tsFileName = mediaUri.toUri().lastPathSegment?.takeIf { it.endsWith(".m2ts", true) }
    private val subtitleSettings = settingsViewModel.uiState.value
    private val subtitleFontFile = Tools.resolveSubtitleFont(context, subtitleSettings.subFontPath)

// 1. 初始化 VLC 命令行参数

    private val options = arrayListOf(

        "-vvv",

        "--mediacodec-dr",

        "--vout=android_display", // 强制使用安卓原生显示输出，HDR 关键

        "--no-video-deco", // 禁用装饰，防止 GLES 混合导致 HDR 失效

        "--aout=audiotrack",

// 动态 caching（本地快，网络稳）

        "--file-caching=${if (!isNetworkProtocol) 200 else 1200}",

        "--network-caching=100",

        "--clock-jitter=0",



        "--clock-synchro=0"

    ).apply {

// 如果开启了直通，在全局参数里也加上支持

        if (isPassthroughEnabled) {

            add("--spdif")



        }

//add(":no-bluray-menu")

// 1. 字幕字体：传字体文件的绝对路径，aar 会注册成内部字体族 user-font 并作为默认字体

        subtitleFontFile?.let {

            Log.d("MzVlcPlayer", "subtitle font = ${it.absolutePath}")

            add("--freetype-font=${it.absolutePath}")

        }

        // 视频输出侧的 FreeType 使用共用字号，媒体输入侧的 libass 另设缩放。
        add("--freetype-rel-fontsize=${SubtitleTextSize.VLC_HEIGHT_DIVISOR}")
        add("--sub-text-scale=${SubtitleTextSize.vlcScalePercent(subtitleSettings.subFontSize)}")
        // sub-margin 由视频输出在合成字幕时应用，包含 libass 已定位的字幕区域。
        if (subtitleSettings.vlcSubtitleMarginPx != 0) {
            add("--sub-margin=${subtitleSettings.vlcSubtitleMarginPx}")
        }
        // VLC 的 FreeType 分别接收 RGB 与 0–255 的不透明度，设置页保存的是 ARGB。
        add("--freetype-color=${subtitleSettings.subColor and 0xFFFFFFL}")
        add("--freetype-opacity=${(subtitleSettings.subColor ushr 24) and 0xFFL}")
        val background = subtitleSettings.subBgColor.toInt()
        val backgroundOpacity = Color.alpha(background)
        // android_display 的字幕 Surface 按预乘 Alpha 合成，VLC 3 写入的背景 RGB 需要先乘不透明度。
        val backgroundRgb = Color.rgb(
            Color.red(background) * backgroundOpacity / 255,
            Color.green(background) * backgroundOpacity / 255,
            Color.blue(background) * backgroundOpacity / 255,
        ) and 0xFFFFFF
        add("--freetype-background-color=$backgroundRgb")
        add("--freetype-background-opacity=$backgroundOpacity")

        // M2TS 的外挂字幕由应用统一扫描，避免 VLC 自行挂载字幕时切走当前 TS 节目。
        if (subtitleSettings.autoLoadSubtitle && m2tsFileName == null) {
            add("--sub-autodetect-file")
            add("--sub-autodetect-fuzzy=2")
        } else {
            add("--no-sub-autodetect-file")
        }

        if (subtitleSettings.ignoreAssFont) {

            subtitleFontFile?.let {

                Log.d("MzVlcPlayer", "force ASS font = ${it.absolutePath}")

                add("--ssa-force-font=${it.absolutePath}")

            }

        }

// VLC 的语言设置通常在初始化时通过参数传入

        add("--audio-language=$preferredAudioLang")

        add("--sub-language=$preferredTextLang")



    }



    private val libVLC = LibVLC(context, options)

    private val mediaPlayer = MediaPlayer(libVLC)

    /**
     * 播放器自己的协程作用域。所有「等一会儿再读轨道」的任务都挂在这里，
     * release() 时一并取消，避免延迟任务在播放器销毁后去碰已释放的 native 对象。
     */
    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var durationProbe: Job? = null
    private var m2tsDurationMs = 0L
    private var pendingSeekMs: Long? = null

    /** release() 之后置 true；此后任何事件回调都不再访问 native 对象 */
    @Volatile
    private var released = false



    private val externalTextTracks = linkedMapOf<String, MzBasicTrack>()
    private var selectedTextId: String? = null
    private var textJob: Job? = null



// 2. 实现接口要求的状态流

    private val _playerStatus = MutableStateFlow<VideoPlayerStatus>(VideoPlayerStatus.IDLE)

    override val playerStatus: StateFlow<VideoPlayerStatus> = _playerStatus.asStateFlow()



    private val _isPlayingFlow = MutableStateFlow(false)

    override val isPlayingFlow: StateFlow<Boolean> = _isPlayingFlow.asStateFlow()



    private val _videoTracks = MutableStateFlow<List<MzVideoTrack>>(emptyList())

    override val videoTracks: StateFlow<List<MzVideoTrack>> = _videoTracks.asStateFlow()



    private val _audioTracks = MutableStateFlow<List<MzBasicTrack>>(emptyList())

    override val audioTracks: StateFlow<List<MzBasicTrack>> = _audioTracks.asStateFlow()



    private val _subtitleTracks = MutableStateFlow<List<MzBasicTrack>>(emptyList())

    override val subtitleTracks: StateFlow<List<MzBasicTrack>> = _subtitleTracks.asStateFlow()

// 1. 增加变量

    private val _isoTitles = MutableStateFlow<List<MzIsoTitle>>(emptyList())

    override val isoTitles: StateFlow<List<MzIsoTitle>> = _isoTitles.asStateFlow()



    private val _playbackSpeed = MutableStateFlow(1.0f)

    override val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _aspectRatio = MutableStateFlow(
        if (settingsViewModel.uiState.value.lockVideoRatio) {
            runCatching { org.mz.mzdkplayer.player.core.MzAspectRatio.valueOf(settingsViewModel.uiState.value.globalVideoRatio) }
                .getOrDefault(org.mz.mzdkplayer.player.core.MzAspectRatio.FIT)
        } else {
            org.mz.mzdkplayer.player.core.MzAspectRatio.FIT
        }
    )
    override val aspectRatio: StateFlow<org.mz.mzdkplayer.player.core.MzAspectRatio> = _aspectRatio.asStateFlow()

    // 字幕时间轴偏移：初值取全局设置，之后由播放页浮层调整
    private val _subtitleDelayMs = MutableStateFlow(
        SubtitleOffsetLogic.clamp(settingsViewModel.uiState.value.subtitleDelayMs)
    )
    override val subtitleDelayMs: StateFlow<Int> = _subtitleDelayMs.asStateFlow()

    /** 本文件的播放偏好（音轨/字幕轨/倍速/画面比例）是否已经尝试恢复过 */
    private var playbackPreferenceRestored = false


// 3. 接口回调

    override var onError: ((String) -> Unit)? = null
    override var onPlaybackEnded: (() -> Unit)? = null
    override var onCuesChanged: ((Any) -> Unit)? = null



    init {



        mediaPlayer.setAudioDigitalOutputEnabled(isPassthroughEnabled)

        Log.e("VLCPlayer", "isPassthroughEnabled → $isPassthroughEnabled")

// if (isPassthroughEnabled) {

        mediaPlayer.setAudioOutput("audiotrack")

// }

// 设置事件监听器同步状态

        Log.d("VLCPlayer", "mediaStr → $mediaUri")



// 🟢 针对 ISO 文件，如果是网络流且协议不支持，则使用本地 HTTP 代理
        val finalUrl = if (org.mz.mzdkplayer.tool.server.ProxyManager.shouldProxy(mediaUri, dataSourceType)) {
            val proxyUrl = org.mz.mzdkplayer.tool.server.ProxyManager.getProxyUrl(mediaUri)
            Log.d("MzVlcPlayer", "Using Proxy URL for ISO: $proxyUrl")
            proxyUrl
        } else {
            val encodedMrl = Tools.encodeUrlForPlayer(mediaUri)
            Log.d("MzVlcPlayer", "Final VLC MRL: $encodedMrl")
            encodedMrl
        }

        val media = Media(libVLC, finalUrl.toUri()).apply {
            setHWDecoderEnabled(true, true)
            // libass 从媒体输入继承缩放，需要显式传入 100% 以覆盖全局文本字号。
            addOption(":sub-text-scale=${subtitleSettings.subAssScale}")
            // ISO 蓝光原盘：固定直接播放正片。
            // 精简版 VLC 编译时关掉了 BD-J（没有 Java 菜单），「尝试显示菜单」等于放不出东西，
            // 所以设置里那个开关也一并去掉了，行为固定成 :no-bluray-menu。
            if (mediaUri.lowercase().endsWith(".iso") || mediaUri.lowercase().endsWith(".iso/")) {
                addOption(":no-bluray-menu")
            }

//addOption(":codec=mediacodec_ndk")



// // 3. 只有开启直通时，才注入这些 Media Option

// if (isPassthroughEnabled) {

// addOption(":audio-passthrough=1")

// addOption(":spdif=hdmi")

// addOption(":audio-passthrough=hdmi")

//// addOption(":http-user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")

// // 注意：如果电视不支持 TrueHD，VLC 只要看到这几个参数就会尝试透传

// // 如果透传失败就会没声音。目前最稳妥是让用户在设置里切开关。

// } else {

// addOption(":audio-passthrough=0")

// }

//addOption(":demux=ts")

            addOption(":http-user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")

            addOption(":no-osd")

            addOption(":file-caching=${if (!isNetworkProtocol) 500 else 1200}") // 实验代码里有的，建议加上

// 🟢 针对 WebDAV/HTTP 的优化，允许连接复用和快速失败

            if (isNetworkProtocol) {

                addOption(":http-reconnect=1")

                addOption(":prefetch-buffer-size=1048576") // 限制预读探测大小为 1MB，防止探头过深

            }

        }

// 针对网络流优化





        mediaPlayer.media = media

// 3. ⭐️ 关键：在这里立即释放局部引用

        media.release()

        setupMediaParseListener()

        setupEventListener()



    }

// 在 MzVlcPlayer 类中添加成员

    private var _videoWidth = 1920

    private var _videoHeight = 1080



// 在 VLC 视频尺寸变化回调里更新（通常是 onNewVideoLayout 或 IVLCVout.Callback）

    override val videoWidth: Int get() = _videoWidth

    override val videoHeight: Int get() = _videoHeight

    private fun onReady() {
        // Playing 和 Buffering(100%) 都可能先到，必须在界面恢复历史进度前启动探测。
        probeM2tsDuration()
        _isPlayingFlow.value = true
        _playerStatus.value = VideoPlayerStatus.READY
    }

    private fun setupEventListener() {

        mediaPlayer.setEventListener { event ->
            if (released) return@setEventListener

            when (event.type) {

                MediaPlayer.Event.Playing -> {

                    onReady()

                    updateTracks() // 播放开始后刷新轨道信息

                }

                MediaPlayer.Event.LengthChanged -> {

// 当 VLC 解析出总时长时会触发这里

                    Log.d("VLCPlayer", "检测到总时长变化: ${event.lengthChanged} ms")

// 这里可以触发 UI 刷新，确保进度条的总长不再是 0

                }

// ⭐️ 新增：监听 Title 改变（蓝光切换章节/正片最有效的信号）

// 当从菜单进入正片，Title 通常会从 0 变更为正片的索引

                MediaPlayer.Event.Paused -> {

                    _isPlayingFlow.value = false

                }

                MediaPlayer.Event.Stopped -> {

                    _isPlayingFlow.value = false

                    _playerStatus.value = VideoPlayerStatus.ENDED

                }

                MediaPlayer.Event.Buffering -> {

// VLC 的 buffering 状态包含百分比，缓冲到 100% 时切回 READY

                    if (event.buffering == 100f) {

                        onReady()

                    } else {

                        _isPlayingFlow.value = false

                        _playerStatus.value = VideoPlayerStatus.BUFFERING

                    }

                }

                MediaPlayer.Event.EndReached -> {
                    onPlaybackEnded?.invoke()
                    _playerStatus.value = VideoPlayerStatus.ENDED
                }

                MediaPlayer.Event.EncounteredError -> {

                    onError?.invoke("VLC 播放出错")

                }

// 当轨道发生变化时（例如添加了外部字幕），刷新列表

                MediaPlayer.Event.ESAdded, MediaPlayer.Event.ESDeleted -> {

//Log.i("ESAdded", "字幕轨道变化 → 更新列表, 当前数量: ${mediaPlayer.media?.trackCount}")

// updateTracks()

//Toast.makeText(context,"添加成功，找到外部字幕", Toast.LENGTH_SHORT).show()

                    playerScope.launch {

                        delay(1000.milliseconds)

// val media = mediaPlayer.media ?: return@launch

// val trackCount = media.trackCount

//

// val allTracks = (0 until trackCount).mapNotNull { media.getTrack(it) }

// val subtitleCount = allTracks.count { it.type == IMedia.Track.Type.Text }

//

// Log.i("SubtitleDebug", "字幕数量 = $subtitleCount")

//

// if (subtitleCount > 0) {

// Toast.makeText(context, "已加载外部字幕", Toast.LENGTH_SHORT).show()

// } else {

// Toast.makeText(context, "未找到可用字幕", Toast.LENGTH_SHORT).show()

// }



                        updateTracks()

                    }

                }

            }

        }

    }

    private fun setupMediaParseListener() {

        val media = mediaPlayer.media ?: return



        media.setEventListener { event ->

            if (event.type == IMedia.Event.ParsedChanged &&

                event.parsedStatus == IMedia.ParsedStatus.Done) {

                Log.d("MzVlcPlayer", " Media 解析完成！协议: ${if(isNetworkProtocol) "网络(SMB/NFS/FTP)" else "本地 file:///"}")

                updateTracks()

            }

        }



// 立即启动解析（关键修复）

        if (!media.isParsed) {

            if (!media.isParsed) {

                if (!isNetworkProtocol) {

// 本地文件随便解析，速度极快

                    media.parseAsync(IMedia.Parse.ParseLocal)

                } else {

                    Log.d("MzVlcPlayer", " 网络流跳过预解析，交由 play() 自动接管")

                }

            }

        }

    }

    /**
     * 轨道刷新的统一入口。
     *
     * VLC 的轨道事件是异步派发的：播放结束、切下一集、退出播放页时 MediaPlayer 可能已经
     * release，此时再读 audioTracks/subtitleTracks 会抛
     * IllegalStateException("can't get VLCObject instance")，未捕获就是闪退。
     * 所以这里统一做释放标记 + 异常兜底。
     */
    private fun updateTracks() {

        if (released) return

        try {

            updateTracksInternal()

        } catch (e: IllegalStateException) {

            Log.w("MzVlcPlayer", "updateTracks 跳过：播放器已释放（${e.message}）")

        }

    }

    private fun updateTracksInternal() {

        val media = mediaPlayer.media ?: return



// 1. 获取 Media 的元数据映射表（解析 ES 编码、语言等）

        val trackMetadataMap = (0 until media.trackCount)

            .mapNotNull { media.getTrack(it) }

            .associateBy { it.id }



// 2. 🎧 音频轨道

        val audioDescriptions = mediaPlayer.audioTracks ?: emptyArray()
        val audioMetadata = vlcAudioMetadataByTrackId(
            mediaUri, audioDescriptions.map { it.id }, trackMetadataMap,
        ) { it is IMedia.AudioTrack }

        _audioTracks.value = audioDescriptions.mapIndexed { index, desc ->

            val meta = audioMetadata[desc.id] as? IMedia.AudioTrack

            MzBasicTrack(

                id = desc.id.toString(),

                index = index,

                language = meta?.language ?: "",

                channelCount = meta?.channels ?: 0,

                mimeType = meta?.codec?.takeIf { it.isNotBlank() } ?: meta?.originalCodec.orEmpty(),

                sampleRate = meta?.rate ?: 0,

                bitrate = meta?.bitrate ?: 0,

                name = meta?.description?.takeIf { it.isNotBlank() } ?: desc.name.orEmpty(),

                isSelected = desc.id == mediaPlayer.audioTrack,

                rawData = desc.id

            )

        }



// 3. 📝 字幕轨道

        val spuDescriptions = mediaPlayer.spuTracks ?: emptyArray()

        val nativeSubtitles = spuDescriptions.mapIndexed { index, desc ->

            val meta = trackMetadataMap[desc.id] as? IMedia.SubtitleTrack

            val isDisableTrack = desc.id == -1

            val displayName = if (isDisableTrack) "关闭字幕" else (desc.name ?: "字幕 $index")



            MzBasicTrack(

                id = desc.id.toString(),

                index = index,

                language = meta?.language ?: "",

                mimeType = meta?.codec ?: "",

                name = displayName,

                isSelected = desc.id == mediaPlayer.spuTrack,

                rawData = desc.id

            )

        }



        _subtitleTracks.value = M2tsTextSubtitles.merge(nativeSubtitles, externalTextTracks.values, selectedTextId)

// 4. 📺 视频轨道

        val videoDescriptions = mediaPlayer.videoTracks ?: emptyArray()

        _videoTracks.value = videoDescriptions.mapIndexed { index, desc ->

            MzVideoTrack(

                id = desc.id.toString(),

                index = index,

                height = 0,

                bitrate = 0,

                codecs = "",

                isSelected = desc.id == mediaPlayer.videoTrack,

                rawData = desc.id

            )

        }



// 5. 💿 蓝光/DVD Titles (新增回位)

        val titles = mediaPlayer.titles

        if (titles != null && titles.isNotEmpty()) {

            val currentTitleIdx = mediaPlayer.title

            _isoTitles.value = titles.mapIndexed { index, title ->

                MzIsoTitle(

                    index = index,

                    name = if (title.name.isNullOrBlank()) "视频片段 ${index + 1}" else title.name,

                    isSelected = index == currentTitleIdx,

                    durationText = Tools.formatTime(title.duration)

                )

            }

        } else {

            _isoTitles.value = emptyList() // 非光盘介质清空列表

        }

        // 轨道列表填好之后尝试恢复本文件上次的播放偏好，一次播放只做一次
        if (_audioTracks.value.isNotEmpty() || _subtitleTracks.value.isNotEmpty()) {

            restorePlaybackPreference()

        }

    }



// 3. 实现接口方法

    override fun selectIsoTitle(index: Int) {

        mediaPlayer.title = index

        updateTracks() // 切换后刷新一下选中状态

    }



    // 切集/退出时旧的读取方（定时保存进度等）可能比 release 晚一步，已释放就返回安全默认值
    override val isPlaying: Boolean get() = if (released) false else mediaPlayer.isPlaying

    override val currentPosition: Long get() = if (released) 0L else mediaPlayer.time

    override val duration: Long
        get() {
            if (released) return 0L
            val length = mediaPlayer.length
            return if (length <= 0 && m2tsDurationMs > 0) m2tsDurationMs else length
        }

    private fun probeM2tsDuration() {
        if (m2tsFileName == null || durationProbe != null || mediaPlayer.length > 0) return
        val uri = mediaUri.toUri()
        if (!uri.scheme.equals("smb", true)) return

        durationProbe = playerScope.launch {
            val estimate = try {
                withTimeoutOrNull(8_000L) {
                    runInterruptible(Dispatchers.IO) { M2tsDuration.readSmb(uri) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("MzVlcPlayer", "无法读取 M2TS 时长：${e.javaClass.simpleName}")
                null
            }
            if (released) return@launch
            m2tsDurationMs = estimate ?: 0L
            // READY 后可能立即请求恢复历史位置，只执行探测期间的最后一次请求。
            pendingSeekMs?.let { applySeek(it) }
            pendingSeekMs = null
        }
    }



    override fun play() { mediaPlayer.play() }

    override fun pause() { mediaPlayer.pause() }

    override fun seekTo(positionMs: Long) {
        if (released) return
        if (durationProbe?.isActive == true && mediaPlayer.length <= 0) {
            pendingSeekMs = positionMs
            return
        }
        pendingSeekMs = null
        applySeek(positionMs)
    }

    private fun applySeek(positionMs: Long) {
        // SMB 上 VLC 的 TS 解复用器可能没有时长，此时按时间跳转无效，但可按文件比例定位。
        if (m2tsDurationMs > 0 && mediaPlayer.length <= 0 && mediaPlayer.isSeekable) {
            mediaPlayer.position = (positionMs.toDouble() / m2tsDurationMs).coerceIn(0.0, 1.0).toFloat()
        } else {
            mediaPlayer.time = positionMs
        }
    }

    override fun seekForward(ms: Long) = seekTo(currentPosition + ms)

    override fun seekBack(ms: Long) = seekTo(currentPosition - ms)



    override fun selectVideoTrack(track: MzVideoTrack) {

        mediaPlayer.videoTrack = track.rawData as? Int ?: -1

    }



    override fun selectAudioTrack(track: MzBasicTrack) {

        mediaPlayer.audioTrack = track.rawData as? Int ?: -1

        updateTracks()

        // 用入参而不是轨道列表里的状态：updateTracks 之后列表才会反映新选择
        rememberTrackSelection { it.copy(audio = PlaybackTrackRef(track.id, track.index)) }

    }



    override fun selectSubtitleTrack(track: MzBasicTrack) {
        if (released) return
        applySubtitleTrack(track)
        rememberTrackSelection { it.copy(subtitle = PlaybackTrackRef(track.id, track.index)) }
    }

    private fun applySubtitleTrack(track: MzBasicTrack) {
        textJob?.cancel()
        textJob = null
        if (selectedTextId != null) onCuesChanged?.invoke(CueGroup.EMPTY_TIME_ZERO)
        selectedTextId = null

        val external = externalTextTracks[track.id]
        if (external != null) {
            if (mediaPlayer.spuTrack != -1) mediaPlayer.spuTrack = -1
            selectedTextId = track.id
            textJob = playerScope.launch {
                try {
                    M2tsTextSubtitles.display(
                        external, dataSourceType,
                        positionMs = { currentPosition - _subtitleDelayMs.value },
                        emit = { onCuesChanged?.invoke(it) },
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (released || selectedTextId != track.id) return@launch
                    selectedTextId = null
                    updateTracks()
                    Log.w("MzVlcPlayer", "外挂字幕读取失败：${e.javaClass.simpleName}")
                    MzToastManager.show("无法读取外挂字幕")
                }
            }
        } else {
            mediaPlayer.spuTrack = track.rawData as? Int ?: -1
        }
        updateTracks()
    }

    override fun setSubtitleDelay(ms: Int) {

        // VLC 原生支持字幕延迟（微秒），改完立即生效，不需要重建媒体源
        val clamped = SubtitleOffsetLogic.clamp(ms)

        _subtitleDelayMs.value = clamped

        mediaPlayer.setSpuDelay(SubtitleOffsetLogic.toMicroseconds(clamped))

    }

    /**
     * 恢复本文件上次的播放偏好。只在第一次拿到非空轨道列表时尝试一次；
     * 偏好里记的轨道在当前媒体里找不到时，保持播放器自己的选择不动。
     */
    private fun restorePlaybackPreference() {

        if (playbackPreferenceRestored) return

        playbackPreferenceRestored = true

        if (!SettingsRepository.rememberPlaybackPreference) return

        val saved = PlaybackPreferenceRepository.load(mediaUri) ?: return

        saved.playbackSpeed?.takeIf { it in MIN_SPEED..MAX_SPEED }?.let { setPlaybackSpeed(it) }

        if (PlaybackPreferenceLogic.shouldRememberAspectRatio(SettingsRepository.lockVideoRatio)) {

            saved.aspectRatio
                ?.let { name -> runCatching { MzAspectRatio.valueOf(name) }.getOrNull() }
                ?.let { setAspectRatio(it) }

        }

        val audioIndex = PlaybackPreferenceLogic.selectIndex(
            _audioTracks.value.map { PlaybackTrackRef(it.id, it.index) },
            saved.audio
        )

        if (audioIndex >= 0) selectAudioTrack(_audioTracks.value[audioIndex])

        // 外挂文本轨道要等目录扫描完成后再按文件名恢复，不能套用同序号的内嵌轨道。
        if (saved.subtitle?.id?.startsWith("external:") == true) return
        val subtitleIndex = PlaybackPreferenceLogic.selectIndex(
            _subtitleTracks.value.map { PlaybackTrackRef(it.id, it.index) },
            saved.subtitle
        )

        if (subtitleIndex >= 0) selectSubtitleTrack(_subtitleTracks.value[subtitleIndex])

    }



    /** 读改写一条记录：只动这次变的那一项，其余保持原样 */

    private fun rememberTrackSelection(transform: (PlaybackPreference) -> PlaybackPreference) {

        if (!SettingsRepository.rememberPlaybackPreference) return

        if (mediaUri.isEmpty()) return

        val saved = PlaybackPreferenceRepository.load(mediaUri) ?: PlaybackPreference()

        PlaybackPreferenceRepository.save(mediaUri, transform(saved))

    }





    override fun release() {

        // 先置标记并取消延迟任务，再释放 native 对象：轨道事件回调此刻可能仍在途
        released = true

        playerScope.cancel()

        mediaPlayer.stop()

        mediaPlayer.release()



        libVLC.release()



// 虽然 VLC 可能有自己的连接管理，但如果共用了 DataSources 或为了保险，统一清理

        FtpDataSource.releaseGlobalResources()

        WebDavDataSource.releaseGlobalResources()

    }



    override fun setPlaybackSpeed(speed: Float) {
        if (isPassthroughEnabled && speed != 1.0f) {
            return
        }
        _playbackSpeed.value = speed
        mediaPlayer.rate = speed
        // 1.0 倍速是默认值，没必要占一条记录，改成 null 相当于「这项没记忆」
        rememberTrackSelection { it.copy(playbackSpeed = speed.takeIf { v -> v != 1.0f }) }
    }

    override fun setAspectRatio(ratio: org.mz.mzdkplayer.player.core.MzAspectRatio) {
        _aspectRatio.value = ratio
        if (PlaybackPreferenceLogic.shouldRememberAspectRatio(SettingsRepository.lockVideoRatio)) {
            rememberTrackSelection { it.copy(aspectRatio = ratio.name) }
        }
    }

    @Composable
    override fun PlayerView(modifier: Modifier) {
        val currentRatio by aspectRatio.collectAsState()

        AndroidView(
            factory = { ctx ->
                VLCVideoLayout(ctx).apply {
                    mediaPlayer.attachViews(this, null, true, false)
                    if (!mediaPlayer.isPlaying) {
                        mediaPlayer.play()
                    }
                }
            },
            modifier = modifier.fillMaxSize(),
            update = { view ->
                when (currentRatio) {
                    org.mz.mzdkplayer.player.core.MzAspectRatio.FIT -> {
                        mediaPlayer.aspectRatio = null
                        mediaPlayer.scale = 0f
                    }
                    org.mz.mzdkplayer.player.core.MzAspectRatio.STRETCH -> {
                        mediaPlayer.aspectRatio = null
                        mediaPlayer.scale = 1f // Stretch to fill
                    }
                    org.mz.mzdkplayer.player.core.MzAspectRatio.RATIO_16_9 -> {
                        mediaPlayer.aspectRatio = "16:9"
                        mediaPlayer.scale = 0f
                    }
                    org.mz.mzdkplayer.player.core.MzAspectRatio.RATIO_4_3 -> {
                        mediaPlayer.aspectRatio = "4:3"
                        mediaPlayer.scale = 0f
                    }
                    org.mz.mzdkplayer.player.core.MzAspectRatio.ZOOM -> {
                        // VLC doesn't have a direct "ZOOM" that crops, but we can set aspect ratio and scale
                        mediaPlayer.aspectRatio = null
                        mediaPlayer.scale = 0f // This might need more specific logic
                    }
                }
            },
            onRelease = {
                // 切下一集时视图会先于 release 销毁，也可能反过来；已释放就不能再碰 native 对象
                if (!released) runCatching { mediaPlayer.detachViews() }
            }
        )
    }



    override fun addExternalSubtitles(subtitles: List<Pair<String, String>>) {
        if (released) return
        if (m2tsFileName != null) {
            val added = subtitles.mapNotNull { (uri, name) ->
                M2tsTextSubtitles.track(m2tsFileName, uri, name)
            }
            if (added.isNotEmpty()) {
                added.forEach { externalTextTracks[it.id] = it }
                updateTracks()
                // 手动扫描补入新的语言时，不打断已经选中的字幕。
                if (selectedTextId != null) return
                val savedId = if (SettingsRepository.rememberPlaybackPreference) {
                    PlaybackPreferenceRepository.load(mediaUri)?.subtitle?.id
                } else null
                val preferred = _subtitleTracks.value.firstOrNull { it.id == savedId }
                    ?: added.lastOrNull { it.language.substringBefore('-').equals(preferredTextLang, true) }
                    ?: added.last()
                applySubtitleTrack(preferred)
                return
            }
        }
        subtitles.forEach { (uri, _) ->
            val encodedSubUri = Tools.encodeUrlForPlayer(uri)
            mediaPlayer.addSlave(IMedia.Slave.Type.Subtitle, encodedSubUri.toUri(), true)
        }
    }

    companion object {

        /** 恢复倍速记录时的合理区间，超出范围的值只可能是脏数据 */

        private const val MIN_SPEED = 0.25f

        private const val MAX_SPEED = 4.0f

    }

}
