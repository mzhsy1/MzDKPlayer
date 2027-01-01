package org.mz.mzdkplayer.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.mz.mzdkplayer.data.repository.Resource
import org.mz.mzdkplayer.data.repository.SettingsRepository
import org.mz.mzdkplayer.common.LanguageManager
import org.mz.mzdkplayer.tool.logic.FileSortLogic
import org.mz.mzdkplayer.tool.logic.PhoneSettingsLogic
import org.mz.mzdkplayer.tool.logic.ScrapeSourcePolicy
import org.mz.mzdkplayer.tool.logic.ScrapeTimeoutPolicy
import org.mz.mzdkplayer.tool.logic.SeekAccelerationPolicy
import org.mz.mzdkplayer.tool.logic.SeekFeedbackPolicy
import org.mz.mzdkplayer.tool.logic.SubtitleOffsetLogic

// 简单的数据类用于 UI 状态
data class SettingsUiState(
    val hideDetails: Boolean = false,
    val hideNetworkSpeed: Boolean = true,
    val tvAdvancedVisualEffects: Boolean = true,
    val audioLang: String = "",
    val subLang: String = "",
    val enableTunneling: Boolean = false,
    val enablePassthrough: Boolean = false,
    val exoAudioDecodeMode: Int = 1, // 新增：音频解码模式
    val subFontSize: Float = 22f,
    val subColor: Long = 0xFFFFFFFF,
    val subBgColor: Long = 0x80000000,
    val subBottomPadding: Float = 30f,
    val subFontPath: String = "",
    val forcePgsCenter: Boolean = false,
    val autoLoadSubtitle: Boolean = true,
    /** 字幕时间轴偏移（毫秒）：正值 = 字幕延后出现，负值 = 字幕提前出现 */
    val subtitleDelayMs: Int = 0,
    /** ASS/SSA 字幕整体缩放百分比（100 = 脚本原尺寸） */
    val subAssScale: Int = 100,
    val vlcSubtitleMarginPx: Int = 0,
    /** 忽略 ASS/SSA 字幕脚本里指定的字体，强制用 subFontPath */
    val ignoreAssFont: Boolean = false,
    /** 是否按文件记住播放偏好（音轨/字幕轨/倍速/画面比例） */
    val rememberPlaybackPreference: Boolean = true,
    val lockVideoRatio: Boolean = false,
    val globalVideoRatio: String = "FIT",
    val defaultPlayer: String = "exo",
    // 新增：遥控器上下键功能 (默认: 上=弹幕设置 D, 下=音轨选择 A)
    val dpadUpAction: String = "D",
    val dpadDownAction: String = "A",
    val ffDuration: Int = 15,
    val rwDuration: Int = 15,
    /** 电视端长按左右键的加速档位（倍数链），档位表见 [SeekAccelerationPolicy] */
    val seekAccelerationLevel: Int = SeekAccelerationPolicy.DEFAULT_LEVEL,
    /** 电视端单击左右键是否唤起底部控制栏（默认开，保持老行为） */
    val dpadSeekShowControls: Boolean = SeekFeedbackPolicy.DEFAULT_SHOW_CONTROLS,
    val videoFinishAction: Int = 2, // 新增：播放完成动作 (0: 循环播放, 1: 播放暂停, 2: 播放下一个)
    // 刮削
    val scrapingEnabled: Boolean = true,
    val smb: Boolean = true,
    val webdav: Boolean = true,
    val ftp: Boolean = false,
    val nfs: Boolean = false,
    val local: Boolean = false,
    val http: Boolean = false,
    val appLang: String = "",
    val prioritizeLocalNfo: Boolean = false,
    /** 刮削数据源（单选、不做兜底）：`douban` / `tmdb`，见 [ScrapeSourcePolicy] */
    val scrapeSourcePriority: String = ScrapeSourcePolicy.DEFAULT,
    /** 刮削请求超时（秒），豆瓣与 TMDB 共用，档位见 [ScrapeTimeoutPolicy] */
    val scrapeTimeoutSeconds: Int = ScrapeTimeoutPolicy.DEFAULT_SECONDS,
    val tmdbBaseUrl: String = SettingsRepository.DEFAULT_TMDB_URL,
    val recursiveScanLevel: Int = 1,
    /** TMDB 语言：搜索与详情共用（原「搜索语言」已删除，见 [SettingsRepository.tmdbResultLang]） */
    val tmdbResultLang: String = "",
    val removeWebDavFirstItem: Boolean = false,
    /** 文件浏览排序（六个协议共用），存 [FileSortLogic.encode] 的字符串 */
    val fileBrowserSort: String = FileSortLogic.encode(FileSortLogic.DEFAULT),
    /** 手机端：打开目录时是否自动刮削（默认关；电视端没有这个开关） */
    val phoneAutoScrape: Boolean = false,
    /** 手机端播放页：左侧上下滑调亮度 */
    val phoneGestureBrightness: Boolean = true,
    /** 手机端播放页：右侧上下滑调音量 */
    val phoneGestureVolume: Boolean = true,
    /** 手机端播放页：长按画面切到长按倍速 */
    val phoneLongPressSpeed: Boolean = true,
    /** 手机端播放页：长按倍速的档位（2x / 3x） */
    val phoneLongPressSpeedValue: Float = 2f,
    /** 手机端播放页：控制栏自动隐藏的秒数（3/5/8/10） */
    val phoneControlsHideSeconds: Int = 5,
    /** 手机端首页：是否显示「最近观看」 */
    val phoneHomeRecentlyWatched: Boolean = true,
    /** 手机端首页：是否显示「最近添加」 */
    val phoneHomeRecentlyAdded: Boolean = true,
    /** 手机端首页：是否显示「最近访问」 */
    val phoneHomeRecentlyVisited: Boolean = true
) {
    // M2TS 的外挂文本由应用绘制，收不到 VLC 的 sub-margin。沿用原间距作为零点。
    fun subtitleOverlayPaddingDp(useVlc: Boolean, density: Float): Float {
        if (!useVlc || vlcSubtitleMarginPx == 0) return subBottomPadding
        // 下移最多到屏幕底边。如果原间距已为负，不能让下移反而把字幕抬高。
        val minPadding = minOf(0f, subBottomPadding)
        return (subBottomPadding + vlcSubtitleMarginPx / density).coerceAtLeast(minPadding)
    }
}

class SettingsViewModel : ViewModel() {
    private val repo = SettingsRepository // 假设已在 App 启动时 init
    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState = _uiState.asStateFlow()

    init {
        refreshState()
        viewModelScope.launch {
            repo.scrapingEnabledFlow.collect { enabled ->
                _uiState.update { it.copy(scrapingEnabled = enabled) }
            }
        }
    }

    private fun refreshState() {
        _uiState.update {
            SettingsUiState(
                hideDetails = repo.hideDetails,
                hideNetworkSpeed = repo.hideNetworkSpeed,
                tvAdvancedVisualEffects = repo.tvAdvancedVisualEffects,
                audioLang = repo.audioLanguage,
                subLang = repo.subtitleLanguage,
                enableTunneling = repo.enableTunneling,
                enablePassthrough = repo.enablePassthrough,
                exoAudioDecodeMode = repo.exoAudioDecodeMode, // 新增这一行
                subFontSize = repo.subtitleFontSize,
                subColor = repo.subtitleColorHex,
                subBgColor = repo.subtitleBgColorHex,
                subBottomPadding = repo.subtitleBottomPadding,
                subFontPath = repo.subFontPath,
                forcePgsCenter = repo.forcePgsCenter,
                autoLoadSubtitle = repo.autoLoadSubtitle,
                subtitleDelayMs = repo.subtitleDelayMs,
                subAssScale = repo.subtitleAssScale,
                vlcSubtitleMarginPx = repo.vlcSubtitleMarginPx,
                ignoreAssFont = repo.ignoreAssFont,
                rememberPlaybackPreference = repo.rememberPlaybackPreference,
                lockVideoRatio = repo.lockVideoRatio,
                globalVideoRatio = repo.globalVideoRatio,
                defaultPlayer = repo.defaultPlayer,
                dpadUpAction = repo.dpadUpAction,
                dpadDownAction = repo.dpadDownAction,
                ffDuration = repo.ffDuration,
                rwDuration = repo.rwDuration,
                seekAccelerationLevel = repo.seekAccelerationLevel,
                dpadSeekShowControls = repo.dpadSeekShowControls,
                videoFinishAction = repo.videoFinishAction,
                scrapingEnabled = repo.scrapingEnabled,
                smb = repo.enableSmb,
                webdav = repo.enableWebDav,
                ftp = repo.enableFtp,
                nfs = repo.enableNfs,
                local = repo.enableLocal,
                http = repo.enableHttp,
                appLang = repo.appLanguage,
                prioritizeLocalNfo = repo.prioritizeLocalNfo,
                scrapeSourcePriority = repo.scrapeSourcePriority,
                scrapeTimeoutSeconds = repo.scrapeTimeoutSeconds,
                tmdbBaseUrl = repo.tmdbBaseUrl,
                recursiveScanLevel = repo.recursiveScanLevel,
                tmdbResultLang = repo.tmdbResultLang,
                removeWebDavFirstItem = repo.removeWebDavFirstItem,
                fileBrowserSort = repo.fileBrowserSort,
                phoneAutoScrape = repo.phoneAutoScrape,
                phoneGestureBrightness = repo.phoneGestureBrightness,
                phoneGestureVolume = repo.phoneGestureVolume,
                phoneLongPressSpeed = repo.phoneLongPressSpeed,
                phoneLongPressSpeedValue = repo.phoneLongPressSpeedValue,
                phoneControlsHideSeconds = repo.phoneControlsHideSeconds,
                phoneHomeRecentlyWatched = repo.phoneHomeRecentlyWatched,
                phoneHomeRecentlyAdded = repo.phoneHomeRecentlyAdded,
                phoneHomeRecentlyVisited = repo.phoneHomeRecentlyVisited
            )
        }
    }

    // 通用的更新方法
    fun toggleHideDetails(v: Boolean) { repo.hideDetails = v; refreshState() }
    fun toggleHideNetWorkSpeed(v: Boolean) { repo.hideNetworkSpeed = v; refreshState() }
    fun setTvAdvancedVisualEffects(enabled: Boolean) {
        repo.tvAdvancedVisualEffects = enabled
        refreshState()
    }
    fun setAudioLanguage(v: String) { repo.audioLanguage = v; refreshState() }
    fun setSubLanguage(v: String) { repo.subtitleLanguage = v; refreshState() }
    fun toggleTunneling(v: Boolean) { repo.enableTunneling = v; refreshState() }
    fun togglePassthrough(v: Boolean) { repo.enablePassthrough = v; refreshState() }

    fun setSubFontSize(v: Float) { repo.subtitleFontSize = v; refreshState() }
    fun setSubColor(v: Long) { repo.subtitleColorHex = v; refreshState() }
    fun setSubBgColor(v: Long) { repo.subtitleBgColorHex = v; refreshState() }
    fun setSubBottomPadding(v: Float) { repo.subtitleBottomPadding = v; refreshState() }
    fun setSubFontPath(v: String) { repo.subFontPath = v; refreshState() }
    fun togglePgsCenter(v: Boolean) { repo.forcePgsCenter = v; refreshState() }
    fun toggleAutoLoadSubtitle(v: Boolean) { repo.autoLoadSubtitle = v; refreshState() }
    fun setSubtitleDelayMs(v: Int) {
        repo.subtitleDelayMs = SubtitleOffsetLogic.clamp(v)
        refreshState()
    }
    /** ASS/SSA 字幕缩放（%），存储层会夹到 50~300 */
    fun setSubAssScale(v: Int) { repo.subtitleAssScale = v; refreshState() }
    fun setVlcSubtitleMarginPx(v: Int) { repo.vlcSubtitleMarginPx = v; refreshState() }
    fun toggleIgnoreAssFont(v: Boolean) { repo.ignoreAssFont = v; refreshState() }
    fun toggleRememberPlaybackPreference(v: Boolean) {
        repo.rememberPlaybackPreference = v
        refreshState()
    }
    fun toggleLockVideoRatio(v: Boolean) { repo.lockVideoRatio = v; refreshState() }
    fun setGlobalVideoRatio(v: String) { repo.globalVideoRatio = v; refreshState() }
    fun setDefaultPlayer(kernel: String) {
        repo.defaultPlayer = kernel
        refreshState()
    }
    fun setDpadUpAction(v: String) { repo.dpadUpAction = v; refreshState() }
    fun setDpadDownAction(v: String) { repo.dpadDownAction = v; refreshState() }
    fun setFFDuration(v: Int) { repo.ffDuration = v; refreshState() }
    fun setRWDuration(v: Int) { repo.rwDuration = v; refreshState() }
    /** 单击左右键是否唤起底部控制栏（只影响单击，长按的迷你提示不受影响） */
    fun toggleDpadSeekShowControls(v: Boolean) { repo.dpadSeekShowControls = v; refreshState() }
    fun setVideoFinishAction(v: Int) { repo.videoFinishAction = v; refreshState() }
    fun setAppLanguage(context: Context, lang: String) {
        repo.appLanguage = lang
        LanguageManager.setLanguage(context, lang)
        refreshState()
    }

    fun toggleScrapingEnabled(enabled: Boolean) {
        repo.scrapingEnabled = enabled
        refreshState()
    }

    fun toggleSource(source: String, v: Boolean) {
        when(source) {
            "SMB" -> repo.enableSmb = v
            "WebDav" -> repo.enableWebDav = v
            "FTP" -> repo.enableFtp = v
            "NFS" -> repo.enableNfs = v
            "Local" -> repo.enableLocal = v
            "HTTP" -> repo.enableHttp = v
        }
        refreshState()
    }
    /** 手机端：打开目录时是否自动刮削（与 [toggleSource] 的「来源开关」是两件事） */
    fun togglePhoneAutoScrape(v: Boolean) {
        repo.phoneAutoScrape = v
        refreshState()
    }

    // ---- 手机端播放页手势与首页区块（第八阶段）----

    fun togglePhoneGestureBrightness(v: Boolean) {
        repo.phoneGestureBrightness = v
        refreshState()
    }

    fun togglePhoneGestureVolume(v: Boolean) {
        repo.phoneGestureVolume = v
        refreshState()
    }

    fun togglePhoneLongPressSpeed(v: Boolean) {
        repo.phoneLongPressSpeed = v
        refreshState()
    }

    /** 长按倍速档位：只接受 `PhoneSettingsLogic.LONG_PRESS_SPEED_OPTIONS` 里的值 */
    fun setPhoneLongPressSpeedValue(v: Float) {
        repo.phoneLongPressSpeedValue = PhoneSettingsLogic.normalizeLongPressSpeed(v)
        refreshState()
    }

    /** 控制栏自动隐藏秒数：只接受 `PhoneSettingsLogic.CONTROLS_HIDE_OPTIONS` 里的值 */
    fun setPhoneControlsHideSeconds(v: Int) {
        repo.phoneControlsHideSeconds = PhoneSettingsLogic.normalizeControlsHideSeconds(v)
        refreshState()
    }

    fun togglePhoneHomeRecentlyWatched(v: Boolean) {
        repo.phoneHomeRecentlyWatched = v
        refreshState()
    }

    fun togglePhoneHomeRecentlyAdded(v: Boolean) {
        repo.phoneHomeRecentlyAdded = v
        refreshState()
    }

    fun togglePhoneHomeRecentlyVisited(v: Boolean) {
        repo.phoneHomeRecentlyVisited = v
        refreshState()
    }

    fun setExoAudioDecodeMode(mode: Int) {
        repo.exoAudioDecodeMode = mode
        refreshState()
    }
    fun togglePrioritizeLocalNfo(v: Boolean) {
        repo.prioritizeLocalNfo = v
        refreshState()
    }

    /** 设置刮削数据源（豆瓣 / TMDB）：选谁就只用谁，不做兜底 */
    fun setScrapeSourcePriority(value: String) {
        repo.scrapeSourcePriority = value
        refreshState()
    }

    /** 在「豆瓣 / TMDB」之间来回切（电视端设置项是「按一次换一个」的交互） */
    fun toggleScrapeSourcePriority() {
        setScrapeSourcePriority(
            if (repo.scrapeSourcePriority == ScrapeSourcePolicy.TMDB) {
                ScrapeSourcePolicy.DOUBAN
            } else {
                ScrapeSourcePolicy.TMDB
            }
        )
    }

    /** 设置刮削请求超时（秒），取值由 [ScrapeTimeoutPolicy] 收敛到合法档位 */
    fun setScrapeTimeout(seconds: Int) {
        repo.scrapeTimeoutSeconds = seconds
        refreshState()
    }

    /** 在档位之间循环（电视端设置项是「按一次换一个」的交互） */
    fun nextScrapeTimeout() {
        setScrapeTimeout(ScrapeTimeoutPolicy.next(repo.scrapeTimeoutSeconds))
    }

    /** 设置长按加速档位，取值由 [SeekAccelerationPolicy] 收敛到合法档位 */
    fun setSeekAccelerationLevel(level: Int) {
        repo.seekAccelerationLevel = level
        refreshState()
    }

    /** 在加速档位之间循环（电视端设置项是「按一次换一个」的交互） */
    fun nextSeekAccelerationLevel() {
        setSeekAccelerationLevel(SeekAccelerationPolicy.next(repo.seekAccelerationLevel))
    }

    private val _tmdbTestResult = MutableStateFlow<Resource<String>?>(null)
    val tmdbTestResult = _tmdbTestResult.asStateFlow()

    fun testTmdbConnection(url: String) {
        val session = repo.scrapeSession ?: return
        session.launchIn(viewModelScope, Dispatchers.IO) {
            _tmdbTestResult.value = Resource.Loading
            try {
                // 使用临时 Retrofit 实例进行测试
                val testClient = okhttp3.OkHttpClient.Builder()
                    .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .build()

                val retrofit = retrofit2.Retrofit.Builder()
                    .baseUrl(url)
                    .client(testClient)
                    .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
                    .build()

                val service = retrofit.create(org.mz.mzdkplayer.data.api.TmdbApiService::class.java)
                val response = service.getPopularMovies(page = 1) // 这是一个简单的 GET 请求

                if (response.isSuccessful) {
                    _tmdbTestResult.value = Resource.Success("Success")
                } else {
                    _tmdbTestResult.value = Resource.Error("HTTP ${response.code()}")
                }
            } catch (e: CancellationException) {
                _tmdbTestResult.value = null
                throw e
            } catch (e: Exception) {
                _tmdbTestResult.value = Resource.Error(e.message ?: "Unknown Error")
            }
        }
    }

    fun clearTmdbTestResult() {
        _tmdbTestResult.value = null
    }

    fun setTmdbBaseUrl(v: String) {
        repo.tmdbBaseUrl = v
        refreshState()
    }

    fun setRecursiveScanLevel(v: Int) {
        repo.recursiveScanLevel = v
        refreshState()
    }

    fun setTmdbResultLang(v: String) {
        repo.tmdbResultLang = v
        refreshState()
    }

    fun toggleRemoveWebDavFirstItem(v: Boolean) {
        repo.removeWebDavFirstItem = v
        refreshState()
    }

    /** 文件浏览排序：传入 [FileSortLogic.encode] 的结果（电视端文件列表页的排序菜单用） */
    fun setFileBrowserSort(v: String) {
        repo.fileBrowserSort = v
        refreshState()
    }

    /** 设置页「点一下换一档」：按 [FileSortLogic.PRESETS] 顺序循环 */
    fun nextFileBrowserSort() {
        repo.fileBrowserSort = FileSortLogic.encode(
            FileSortLogic.next(FileSortLogic.decode(repo.fileBrowserSort))
        )
        refreshState()
    }
}
