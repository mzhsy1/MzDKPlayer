package org.mz.mzdkplayer.data.repository


import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.mz.mzdkplayer.data.scrape.ScrapeSession
import org.mz.mzdkplayer.tool.logic.FileSortLogic
import org.mz.mzdkplayer.tool.logic.ScrapeSourcePolicy
import org.mz.mzdkplayer.tool.logic.ScrapeTimeoutPolicy
import org.mz.mzdkplayer.tool.logic.SeekAccelerationPolicy
import org.mz.mzdkplayer.tool.logic.SeekFeedbackPolicy
import org.mz.mzdkplayer.tool.logic.VlcSubtitlePosition

// 定义一个单例或者通过 Hilt 注入，这里用简单的单例模式
object SettingsRepository {
    private const val PREF_NAME = "app_settings"
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        updateScraping(prefs.getBoolean(KEY_SCRAPING_ENABLED, true))
    }

    @Volatile
    internal var scrapeSession: ScrapeSession? = null
        private set
    private val _scrapingEnabled = MutableStateFlow(false)
    val scrapingEnabledFlow = _scrapingEnabled.asStateFlow()

    var scrapingEnabled: Boolean
        get() = scrapeSession != null
        set(value) {
            prefs.edit { putBoolean(KEY_SCRAPING_ENABLED, value) }
            updateScraping(value)
        }

    @Synchronized
    private fun updateScraping(enabled: Boolean) {
        if (enabled == scrapingEnabled) return
        val previous = scrapeSession
        scrapeSession = if (enabled) ScrapeSession() else null
        previous?.stop()
        _scrapingEnabled.value = enabled
    }

    // --- 常规设置Keys ---
    private const val KEY_HIDE_DETAILS = "hide_details"

    private const val KEY_HIDE_NETWORK_SPEED = "hide_network_speed"
    private const val KEY_TV_ADVANCED_VISUAL_EFFECTS = "tv_advanced_visual_effects"

    // --- 播放/视频/音频 Keys ---
    private const val KEY_AUDIO_LANG = "audio_lang" // ""=Auto, "zh", "en"
    private const val KEY_SUB_LANG = "sub_lang"     // ""=Auto, "zh", "en"
    private const val KEY_VIDEO_TUNNELING = "video_tunneling" // 视频隧道模式(ExoPlayer TV常用)
    private const val KEY_AUDIO_PASSTHROUGH = "audio_passthrough" // 音频透传

    // --- 字幕设置 Keys ---
    private const val KEY_SUB_SIZE = "sub_size_sp"
    private const val KEY_SUB_COLOR = "sub_color_hex"
    private const val KEY_SUB_BG_COLOR = "sub_bg_color_hex" // 存 Hex 字符串
    private const val KEY_SUB_BOTTOM_PADDING = "sub_bottom_padding_dp"
    private const val KEY_SUB_PGS_CENTER = "sub_pgs_center"

    // 第三方自定义字幕字体文件绝对路径（仅对 CustomSubtitleView 纯文本字幕生效）
    private const val KEY_SUB_FONT_PATH = "sub_font_path"

    // 字幕时间轴偏移（毫秒）：正值=字幕延后出现，负值=字幕提前出现
    private const val KEY_SUB_DELAY_MS = "sub_delay_ms"

    // ASS/SSA 字幕整体缩放百分比（100 = 按字幕脚本原尺寸）。电视上看字幕脚本自带的字号普遍偏小
    private const val KEY_SUB_ASS_SCALE = "sub_ass_scale"
    private const val KEY_VLC_SUB_MARGIN = "vlc_sub_margin_px"

    // 忽略 ASS/SSA 字幕里指定的字体，强制用上面选中的字体渲染
    private const val KEY_SUB_IGNORE_ASS_FONT = "sub_ignore_ass_font"

    // 是否按文件记住播放偏好（音轨/字幕轨/倍速/画面比例）
    private const val KEY_REMEMBER_PLAYBACK_PREF = "remember_playback_pref"

    // 🔥 新增：自动加载同名字幕
    private const val KEY_AUTO_LOAD_SUBTITLE = "auto_load_subtitle"

    // 🔥 新增：默认播放器内核
    private const val KEY_DEFAULT_PLAYER = "default_player"

    // 🔥 新增：遥控器上下键功能
    private const val KEY_DPAD_UP_ACTION = "dpad_up_action"
    private const val KEY_DPAD_DOWN_ACTION = "dpad_down_action"

    // 🔥 新增：快进快退时长 (秒)
    private const val KEY_FF_DURATION = "ff_duration"
    private const val KEY_RW_DURATION = "rw_duration"

    /**
     * 电视端长按左右键时步长的放大档位，档位定义见 [SeekAccelerationPolicy]。
     * 存的是档位下标而不是倍数：以后想改档位表也不用迁移老数据。
     */
    private const val KEY_SEEK_ACCELERATION_LEVEL = "seek_acceleration_level"

    /**
     * 遥控器左右键**单击**快进/快退时，是否唤起底部控制栏（默认 true，保持老行为）。
     *
     * 控制栏自带一层从顶到底的黑色渐变，只看一眼「跳了多少」就把画面压暗，观感代价太大。
     * 关掉后单击只跳步 + 方向箭头脉冲，长按的迷你 seek 提示条不受影响（它本来就只在
     * 控制栏收起时出现）。
     */
    private const val KEY_DPAD_SEEK_SHOW_CONTROLS = "dpad_seek_show_controls"

    // 🔥 新增：视频播放完成动作 (0: 循环播放, 1: 播放暂停, 2: 播放下一个)
    private const val KEY_VIDEO_FINISH_ACTION = "video_finish_action"

    // --- 刮削设置 Keys ---
    private const val KEY_SCRAPING_ENABLED = "scraping_enabled"
    private const val KEY_SOURCE_SMB = "source_smb"
    private const val KEY_SOURCE_WEBDAV = "source_webdav"
    private const val KEY_SOURCE_FTP = "source_ftp"
    private const val KEY_SOURCE_NFS = "source_nfs"
    private const val KEY_SOURCE_LOCAL = "source_local"
    private const val KEY_SOURCE_HTTP = "source_http"
    private const val KEY_APP_LANGUAGE = "app_language"

    // 🔥 新增：优先选择本地 nfo
    private const val KEY_PRIORITIZE_LOCAL_NFO = "prioritize_local_nfo"

    /**
     * 刮削数据源（`douban` / `tmdb`，见 [ScrapeSourcePolicy]）。
     *
     * 单选：选谁就只用谁，搜不到也不会用另一个源兜底。默认豆瓣。
     * key 里保留 `PRIORITY` 这个名字是为了不动老用户已存的设置值。
     */
    private const val KEY_SCRAPE_SOURCE_PRIORITY = "scrape_source_priority"

    /** 刮削请求超时（秒），豆瓣与 TMDB 共用，档位见 [ScrapeTimeoutPolicy] */
    private const val KEY_SCRAPE_TIMEOUT_SECONDS = "scrape_timeout_seconds"

    // 🔥 新增：TMDB API Base URL
    private const val KEY_TMDB_BASE_URL = "tmdb_base_url"
    const val DEFAULT_TMDB_URL = "https://api.themoviedb.org/3/"

    // 🔥 新增：Exo音频解码模式 (0=纯硬解, 1=硬解优先, 2=软解优先)
    private const val KEY_EXO_AUDIO_DECODE_MODE = "exo_audio_decode_mode"

    // 🔥 新增：锁定视频比例
    private const val KEY_LOCK_VIDEO_RATIO = "lock_video_ratio"
    private const val KEY_GLOBAL_VIDEO_RATIO = "global_video_ratio"

    // 🔥 新增：递归扫描层级 (0=当前文件夹, 1=当前+1层子文件夹, ...)
    private const val KEY_RECURSIVE_SCAN_LEVEL = "recursive_scan_level"

    /**
     * TMDB 语言（搜索与详情共用）。
     *
     * 原来还有一条独立的「搜索语言」`tmdb_search_lang`：它只影响搜索结果的标题字段，
     * 而「修改文件对应影视信息」这类页面真正要的是详情语言，两个开关并存时用户只会
     * 觉得「设了没用」。现在删掉它，搜索与详情统一走这一条 —— 改一处即全生效。
     * 老设备上残留的 `tmdb_search_lang` 值是死数据，不需要迁移（不再有人读）。
     */
    private const val KEY_TMDB_RESULT_LANG = "tmdb_result_lang"

    // 🔥 新增：是否移除 WebDAV 列表的首个元素
    private const val KEY_REMOVE_WEBDAV_FIRST_ITEM = "remove_webdav_first_item"

    /**
     * 文件浏览排序：电视端本地 / SMB / FTP / NFS / HTTP / WebDAV 六个列表页共用一条。
     *
     * 存 [FileSortLogic.encode] 的结果（例如 `name-asc-dirs`），而不是档位序号 ——
     * 以后往排序档位中间插新值，老用户的选择也不会错位。
     */
    private const val KEY_FILE_BROWSER_SORT = "file_browser_sort"

    // --- 手机端（Phone）外观 Keys ---
    /** 主题模式：`PhoneThemeMode` 的枚举名（SYSTEM / LIGHT / DARK） */
    private const val KEY_PHONE_THEME_MODE = "phone_theme_mode"

    /** 是否使用系统动态取色（Material You，仅 Android 12+ 生效） */
    private const val KEY_PHONE_DYNAMIC_COLOR = "phone_dynamic_color"

    /** 手机进入目录时的自动刮削偏好（默认关闭）。总开关和对应来源也须开启。 */
    private const val KEY_PHONE_AUTO_SCRAPE = "phone_auto_scrape"

    // --- 手机端（Phone）播放页与首页 Keys（第八阶段）---

    /**
     * 播放页：左侧上下滑调亮度（电视端没有触摸屏，因此是手机端独有）。
     * 与 [KEY_PHONE_GESTURE_VOLUME] 分开两个开关，用户可以只留其中一个。
     */
    private const val KEY_PHONE_GESTURE_BRIGHTNESS = "phone_gesture_brightness"

    /** 播放页：右侧上下滑调音量 */
    private const val KEY_PHONE_GESTURE_VOLUME = "phone_gesture_volume"

    /** 播放页：长按画面临时切到 [KEY_PHONE_LONG_PRESS_SPEED_VALUE] 倍速 */
    private const val KEY_PHONE_LONG_PRESS_SPEED = "phone_long_press_speed"

    /** 长按倍速的档位（2 或 3，收敛规则见 `PhoneSettingsLogic.normalizeLongPressSpeed`） */
    private const val KEY_PHONE_LONG_PRESS_SPEED_VALUE = "phone_long_press_speed_value"

    /** 播放页控制栏自动隐藏的秒数（3/5/8/10，收敛规则见 `PhoneSettingsLogic`） */
    private const val KEY_PHONE_CONTROLS_HIDE_SECONDS = "phone_controls_hide_seconds"

    /** 首页「最近观看」区块是否显示 */
    private const val KEY_PHONE_HOME_RECENTLY_WATCHED = "phone_home_recently_watched"

    /** 首页「最近添加」区块是否显示 */
    private const val KEY_PHONE_HOME_RECENTLY_ADDED = "phone_home_recently_added"

    /** 首页「最近访问」区块是否显示 */
    private const val KEY_PHONE_HOME_RECENTLY_VISITED = "phone_home_recently_visited"

    // --- Getters & Setters ---

    // 常规
    var hideDetails: Boolean
        get() = prefs.getBoolean(KEY_HIDE_DETAILS, false)
        set(value) = prefs.edit { putBoolean(KEY_HIDE_DETAILS, value) }
    var hideNetworkSpeed: Boolean
        get() = prefs.getBoolean(KEY_HIDE_NETWORK_SPEED, true)
        set(value) = prefs.edit { putBoolean(KEY_HIDE_NETWORK_SPEED, value) }
    var tvAdvancedVisualEffects: Boolean
        get() = prefs.getBoolean(KEY_TV_ADVANCED_VISUAL_EFFECTS, true)
        set(value) = prefs.edit { putBoolean(KEY_TV_ADVANCED_VISUAL_EFFECTS, value) }

    // 播放 - 语言
    var audioLanguage: String // "" = Auto
        get() = prefs.getString(KEY_AUDIO_LANG, "") ?: ""
        set(value) = prefs.edit { putString(KEY_AUDIO_LANG, value) }

    var subtitleLanguage: String
        get() = prefs.getString(KEY_SUB_LANG, "") ?: ""
        set(value) = prefs.edit { putString(KEY_SUB_LANG, value) }

    // 视频 (ExoPlayer 建议)
    var enableTunneling: Boolean
        get() = prefs.getBoolean(KEY_VIDEO_TUNNELING, false)
        set(value) = prefs.edit { putBoolean(KEY_VIDEO_TUNNELING, value) }

    // 音频 (ExoPlayer 建议)
    var enablePassthrough: Boolean
        get() = prefs.getBoolean(KEY_AUDIO_PASSTHROUGH, false)
        set(value) = prefs.edit { putBoolean(KEY_AUDIO_PASSTHROUGH, value) }
    var exoAudioDecodeMode: Int
        get() = prefs.getInt(KEY_EXO_AUDIO_DECODE_MODE, 1) // 默认 1 (硬解优先)
        set(value) = prefs.edit { putInt(KEY_EXO_AUDIO_DECODE_MODE, value) }

    var lockVideoRatio: Boolean
        get() = prefs.getBoolean(KEY_LOCK_VIDEO_RATIO, false)
        set(value) = prefs.edit { putBoolean(KEY_LOCK_VIDEO_RATIO, value) }

    var globalVideoRatio: String
        get() = prefs.getString(KEY_GLOBAL_VIDEO_RATIO, "FIT") ?: "FIT"
        set(value) = prefs.edit { putString(KEY_GLOBAL_VIDEO_RATIO, value) }

    // 字幕外观
    var subtitleFontSize: Float
        get() = prefs.getFloat(KEY_SUB_SIZE, 22f)
        set(value) = prefs.edit { putFloat(KEY_SUB_SIZE, value) }

    var subtitleColorHex: Long
        get() = prefs.getLong(KEY_SUB_COLOR, 0xFFFFFFFF) // White
        set(value) = prefs.edit { putLong(KEY_SUB_COLOR, value) }

    // 默认黑色 50%透明 (ARGB: 0x80000000)
    var subtitleBgColorHex: Long
        get() = prefs.getLong(KEY_SUB_BG_COLOR, 0x80000000)
        set(value) = prefs.edit { putLong(KEY_SUB_BG_COLOR, value) }

    var subtitleBottomPadding: Float
        get() = prefs.getFloat(KEY_SUB_BOTTOM_PADDING, 30f)
        set(value) = prefs.edit { putFloat(KEY_SUB_BOTTOM_PADDING, value) }

    var forcePgsCenter: Boolean
        get() = prefs.getBoolean(KEY_SUB_PGS_CENTER, false)
        set(value) = prefs.edit { putBoolean(KEY_SUB_PGS_CENTER, value) }

    var subFontPath: String
        get() = prefs.getString(KEY_SUB_FONT_PATH, "") ?: ""
        set(value) = prefs.edit { putString(KEY_SUB_FONT_PATH, value) }

    /** 字幕时间轴偏移（毫秒）。正值 = 字幕延后出现，负值 = 字幕提前出现 */
    var subtitleDelayMs: Int
        get() = prefs.getInt(KEY_SUB_DELAY_MS, 0)
        set(value) = prefs.edit { putInt(KEY_SUB_DELAY_MS, value) }

    /**
     * ASS/SSA 字幕整体缩放百分比，100 = 字幕脚本原尺寸。
     * 电视端字幕组做的 ASS 普遍偏小，靠这个放大；纯文本字幕走字号设置。
     */
    var subtitleAssScale: Int
        get() = prefs.getInt(KEY_SUB_ASS_SCALE, 100)
        set(value) = prefs.edit { putInt(KEY_SUB_ASS_SCALE, value.coerceIn(50, 300)) }

    /** VLC 字幕相对原位置的垂直偏移，独立于 ExoPlayer 的底部间距。 */
    var vlcSubtitleMarginPx: Int
        get() = VlcSubtitlePosition.clamp(prefs.getInt(KEY_VLC_SUB_MARGIN, 0))
        set(value) = prefs.edit { putInt(KEY_VLC_SUB_MARGIN, VlcSubtitlePosition.clamp(value)) }

    /** 忽略 ASS/SSA 字幕脚本里指定的字体，强制使用用户选的字体（VLC 内核） */
    var ignoreAssFont: Boolean
        get() = prefs.getBoolean(KEY_SUB_IGNORE_ASS_FONT, false)
        set(value) = prefs.edit { putBoolean(KEY_SUB_IGNORE_ASS_FONT, value) }

    /** 是否按文件记住播放偏好（音轨/字幕轨/倍速/画面比例） */
    var rememberPlaybackPreference: Boolean
        get() = prefs.getBoolean(KEY_REMEMBER_PLAYBACK_PREF, true)
        set(value) = prefs.edit { putBoolean(KEY_REMEMBER_PLAYBACK_PREF, value) }

    var autoLoadSubtitle: Boolean
        get() = prefs.getBoolean(KEY_AUTO_LOAD_SUBTITLE, true)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_LOAD_SUBTITLE, value) }

    var defaultPlayer: String
        get() = prefs.getString(KEY_DEFAULT_PLAYER, "exo") ?: "exo"
        set(value) = prefs.edit { putString(KEY_DEFAULT_PLAYER, value) }

    // 🔥 新增：遥控器上下键功能 (默认: 上=弹幕设置, 下=音轨选择)
    var dpadUpAction: String
        get() = prefs.getString(KEY_DPAD_UP_ACTION, "D") ?: "D"
        set(value) = prefs.edit { putString(KEY_DPAD_UP_ACTION, value) }

    var dpadDownAction: String
        get() = prefs.getString(KEY_DPAD_DOWN_ACTION, "A") ?: "A"
        set(value) = prefs.edit { putString(KEY_DPAD_DOWN_ACTION, value) }

    var ffDuration: Int
        get() = prefs.getInt(KEY_FF_DURATION, 15)
        set(value) = prefs.edit { putInt(KEY_FF_DURATION, value) }

    var rwDuration: Int
        get() = prefs.getInt(KEY_RW_DURATION, 15)
        set(value) = prefs.edit { putInt(KEY_RW_DURATION, value) }

    /**
     * 长按左右键的加速档位（倍数链），档位表见 [SeekAccelerationPolicy]。
     * 读写都过一次 `normalize`，老版本残留 / 手改过的存储值会回退到默认档位。
     */
    var seekAccelerationLevel: Int
        get() = SeekAccelerationPolicy.normalize(
            prefs.getInt(KEY_SEEK_ACCELERATION_LEVEL, SeekAccelerationPolicy.DEFAULT_LEVEL)
        )
        set(value) = prefs.edit {
            putInt(KEY_SEEK_ACCELERATION_LEVEL, SeekAccelerationPolicy.normalize(value))
        }

    /**
     * 单击左右键是否唤起底部控制栏，默认开（见 [KEY_DPAD_SEEK_SHOW_CONTROLS]）。
     * 只影响**单击**：长按的迷你 seek 提示条与「控制栏已可见时续期」都不看这个开关。
     */
    var dpadSeekShowControls: Boolean
        get() = prefs.getBoolean(
            KEY_DPAD_SEEK_SHOW_CONTROLS,
            SeekFeedbackPolicy.DEFAULT_SHOW_CONTROLS
        )
        set(value) = prefs.edit { putBoolean(KEY_DPAD_SEEK_SHOW_CONTROLS, value) }

    var videoFinishAction: Int
        get() = prefs.getInt(KEY_VIDEO_FINISH_ACTION, 2) // 默认 2: 播放下一个
        set(value) = prefs.edit { putInt(KEY_VIDEO_FINISH_ACTION, value) }

    // 刮削源
    var enableSmb: Boolean get() = prefs.getBoolean(KEY_SOURCE_SMB, true); set(v) = prefs.edit {
        putBoolean(
            KEY_SOURCE_SMB,
            v
        )
    }
    var enableWebDav: Boolean get() = prefs.getBoolean(KEY_SOURCE_WEBDAV, true); set(v) = prefs.edit {
        putBoolean(
            KEY_SOURCE_WEBDAV,
            v
        )
    }
    var enableFtp: Boolean get() = prefs.getBoolean(KEY_SOURCE_FTP, false); set(v) = prefs.edit {
        putBoolean(
            KEY_SOURCE_FTP,
            v
        )
    }
    var enableNfs: Boolean get() = prefs.getBoolean(KEY_SOURCE_NFS, false); set(v) = prefs.edit {
        putBoolean(
            KEY_SOURCE_NFS,
            v
        )
    }
    var enableLocal: Boolean get() = prefs.getBoolean(KEY_SOURCE_LOCAL, false); set(v) = prefs.edit {
        putBoolean(
            KEY_SOURCE_LOCAL,
            v
        )
    }
    var enableHttp: Boolean get() = prefs.getBoolean(KEY_SOURCE_HTTP, false); set(v) = prefs.edit {
        putBoolean(
            KEY_SOURCE_HTTP,
            v
        )
    }
    var appLanguage: String
        get() = prefs.getString(KEY_APP_LANGUAGE, "") ?: "" // "" = 跟随系统
        set(value) = prefs.edit { putString(KEY_APP_LANGUAGE, value) }

    var prioritizeLocalNfo: Boolean
        get() = prefs.getBoolean(KEY_PRIORITIZE_LOCAL_NFO, false)
        set(value) = prefs.edit { putBoolean(KEY_PRIORITIZE_LOCAL_NFO, value) }

    /**
     * 刮削数据源（单选）：`douban`（默认）或 `tmdb`。
     *
     * 选谁就只用谁，不再拿去兜底（见 [ScrapeSourcePolicy]）。存储 key 里仍留着 `PRIORITY`
     * 这个名字是为了不动老用户已存的设置值，语义上它现在只是「用哪个源」。
     *
     * 读的时候就走一次 [ScrapeSourcePolicy.normalize]，把脏数据 / 旧版本残留收敛掉。
     */
    var scrapeSourcePriority: String
        get() = ScrapeSourcePolicy.normalize(prefs.getString(KEY_SCRAPE_SOURCE_PRIORITY, ScrapeSourcePolicy.DEFAULT))
        set(value) = prefs.edit { putString(KEY_SCRAPE_SOURCE_PRIORITY, ScrapeSourcePolicy.normalize(value)) }

    /**
     * 刮削请求的超时时间（秒），豆瓣与 TMDB 共用，档位见 [ScrapeTimeoutPolicy]。
     *
     * 读写都过一次 [ScrapeTimeoutPolicy.normalize]：旧版本残留 / 被手改的存储值收敛到合法档位。
     */
    var scrapeTimeoutSeconds: Int
        get() = ScrapeTimeoutPolicy.normalize(
            prefs.getInt(KEY_SCRAPE_TIMEOUT_SECONDS, ScrapeTimeoutPolicy.DEFAULT_SECONDS)
        )
        set(value) = prefs.edit { putInt(KEY_SCRAPE_TIMEOUT_SECONDS, ScrapeTimeoutPolicy.normalize(value)) }

    var tmdbBaseUrl: String
        get() = prefs.getString(KEY_TMDB_BASE_URL, DEFAULT_TMDB_URL) ?: DEFAULT_TMDB_URL
        set(value) = prefs.edit { putString(KEY_TMDB_BASE_URL, value) }

    var recursiveScanLevel: Int
        get() = prefs.getInt(KEY_RECURSIVE_SCAN_LEVEL, 1)
        set(value) = prefs.edit { putInt(KEY_RECURSIVE_SCAN_LEVEL, value) }

    var tmdbResultLang: String
        get() = prefs.getString(KEY_TMDB_RESULT_LANG, "") ?: ""
        set(value) = prefs.edit { putString(KEY_TMDB_RESULT_LANG, value) }

    var removeWebDavFirstItem: Boolean
        get() = prefs.getBoolean(KEY_REMOVE_WEBDAV_FIRST_ITEM, false)
        set(value) = prefs.edit { putBoolean(KEY_REMOVE_WEBDAV_FIRST_ITEM, value) }

    /**
     * 文件浏览排序，读写都过一次 [FileSortLogic.normalize]：
     * 被手改 / 早期版本写入的半截值收敛回默认档，「文件夹优先 + 名称升序」。
     */
    var fileBrowserSort: String
        get() = FileSortLogic.normalize(prefs.getString(KEY_FILE_BROWSER_SORT, null))
        set(value) = prefs.edit { putString(KEY_FILE_BROWSER_SORT, FileSortLogic.normalize(value)) }

    /**
     * 手机端主题模式，存 [PhoneThemeMode] 的枚举名。
     *
     * 存枚举名而不是序号：以后往枚举中间插值不会把老用户的设置读错。
     */
    var phoneThemeMode: String
        get() = prefs.getString(KEY_PHONE_THEME_MODE, "SYSTEM") ?: "SYSTEM"
        set(value) = prefs.edit { putString(KEY_PHONE_THEME_MODE, value) }

    /** 手机端是否使用系统动态取色（Material You） */
    var phoneDynamicColor: Boolean
        get() = prefs.getBoolean(KEY_PHONE_DYNAMIC_COLOR, false)
        set(value) = prefs.edit { putBoolean(KEY_PHONE_DYNAMIC_COLOR, value) }

    /** 手机端打开目录时是否自动刮削（默认关，见 [KEY_PHONE_AUTO_SCRAPE] 的注释） */
    var phoneAutoScrape: Boolean
        get() = prefs.getBoolean(KEY_PHONE_AUTO_SCRAPE, false)
        set(value) = prefs.edit { putBoolean(KEY_PHONE_AUTO_SCRAPE, value) }

    /** 播放页：左侧上下滑调亮度（默认开） */
    var phoneGestureBrightness: Boolean
        get() = prefs.getBoolean(KEY_PHONE_GESTURE_BRIGHTNESS, true)
        set(value) = prefs.edit { putBoolean(KEY_PHONE_GESTURE_BRIGHTNESS, value) }

    /** 播放页：右侧上下滑调音量（默认开） */
    var phoneGestureVolume: Boolean
        get() = prefs.getBoolean(KEY_PHONE_GESTURE_VOLUME, true)
        set(value) = prefs.edit { putBoolean(KEY_PHONE_GESTURE_VOLUME, value) }

    /** 播放页：长按画面切到长按倍速（默认开） */
    var phoneLongPressSpeed: Boolean
        get() = prefs.getBoolean(KEY_PHONE_LONG_PRESS_SPEED, true)
        set(value) = prefs.edit { putBoolean(KEY_PHONE_LONG_PRESS_SPEED, value) }

    /**
     * 长按倍速的档位。
     *
     * 这里**只做存储**，不在这里收敛：收敛口径统一由 `PhoneSettingsLogic` 提供，
     * 免得出现「设置页显示 2x、播放页读到 3x」这种两处各判一次的分叉。
     */
    var phoneLongPressSpeedValue: Float
        get() = prefs.getFloat(KEY_PHONE_LONG_PRESS_SPEED_VALUE, 2f)
        set(value) = prefs.edit { putFloat(KEY_PHONE_LONG_PRESS_SPEED_VALUE, value) }

    /** 播放页控制栏自动隐藏的秒数（默认 5，与第七阶段写死的值一致） */
    var phoneControlsHideSeconds: Int
        get() = prefs.getInt(KEY_PHONE_CONTROLS_HIDE_SECONDS, 5)
        set(value) = prefs.edit { putInt(KEY_PHONE_CONTROLS_HIDE_SECONDS, value) }

    /** 首页「最近观看」区块是否显示（默认显示） */
    var phoneHomeRecentlyWatched: Boolean
        get() = prefs.getBoolean(KEY_PHONE_HOME_RECENTLY_WATCHED, true)
        set(value) = prefs.edit { putBoolean(KEY_PHONE_HOME_RECENTLY_WATCHED, value) }

    /** 首页「最近添加」区块是否显示（默认显示） */
    var phoneHomeRecentlyAdded: Boolean
        get() = prefs.getBoolean(KEY_PHONE_HOME_RECENTLY_ADDED, true)
        set(value) = prefs.edit { putBoolean(KEY_PHONE_HOME_RECENTLY_ADDED, value) }

    /** 首页「最近访问」区块是否显示（默认显示） */
    var phoneHomeRecentlyVisited: Boolean
        get() = prefs.getBoolean(KEY_PHONE_HOME_RECENTLY_VISITED, true)
        set(value) = prefs.edit { putBoolean(KEY_PHONE_HOME_RECENTLY_VISITED, value) }
}
