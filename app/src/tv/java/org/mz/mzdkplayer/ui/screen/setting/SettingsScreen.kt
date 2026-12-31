package org.mz.mzdkplayer.ui.screen.setting

import android.R.attr.versionCode
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.FilterChipDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Switch
import androidx.tv.material3.SwitchDefaults
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.common.MzToastManager
import org.mz.mzdkplayer.di.RepositoryProvider
import org.mz.mzdkplayer.data.repository.SettingsRepository
import org.mz.mzdkplayer.player.core.MzAspectRatio
import org.mz.mzdkplayer.tool.logic.DpadActionPolicy
import org.mz.mzdkplayer.tool.logic.SubtitleOffsetLogic
import org.mz.mzdkplayer.tool.logic.VlcSubtitlePosition
import org.mz.mzdkplayer.di.viewModelWithFactory
import org.mz.mzdkplayer.ui.common.VIDEO_FINISH_ACTION_COUNT
import org.mz.mzdkplayer.ui.common.aspectRatioFromName
import org.mz.mzdkplayer.ui.common.formatAppLang
import org.mz.mzdkplayer.ui.common.formatAspectRatio
import org.mz.mzdkplayer.ui.common.formatAudioDecodeMode
import org.mz.mzdkplayer.ui.common.formatFileSort
import org.mz.mzdkplayer.ui.common.formatLang
import org.mz.mzdkplayer.ui.common.formatRecursiveScanLevel
import org.mz.mzdkplayer.ui.common.formatScrapeSource
import org.mz.mzdkplayer.ui.common.formatScrapeTimeout
import org.mz.mzdkplayer.ui.common.formatSeekAccelerationLevel
import org.mz.mzdkplayer.ui.common.formatSubFontName
import org.mz.mzdkplayer.ui.common.formatTmdbLang
import org.mz.mzdkplayer.ui.common.formatVideoFinishAction
import org.mz.mzdkplayer.ui.common.parseBgColorName
import org.mz.mzdkplayer.ui.screen.common.DeleteConfirmDialog
import org.mz.mzdkplayer.ui.screen.common.FilePermissionScreen
import org.mz.mzdkplayer.ui.screen.common.MyIconButton
import org.mz.mzdkplayer.viewmodel.AudioViewModel
import org.mz.mzdkplayer.viewmodel.MediaHistoryViewModel
import org.mz.mzdkplayer.viewmodel.MovieViewModel
import org.mz.mzdkplayer.viewmodel.SettingsUiState
import org.mz.mzdkplayer.viewmodel.SettingsViewModel
import org.mz.mzdkplayer.ui.theme.myListItemCoverColor
import org.mz.mzdkplayer.ui.theme.mySideFilterChipColor
import org.mz.mzdkplayer.ui.videoplayer.components.NumberControl
import androidx.core.net.toUri

// 定义左侧菜单分类
// 顺序：通用 → 播放 → 遥控器 → 音频 → 字幕 → 数据源 → 刮削与媒体库 → 工具 → 关于
enum class SettingCategory(@param:StringRes val titleRes: Int, val iconRes: Int? = null) {
    General(R.string.cat_general),
    Playback(R.string.cat_playback),
    Remote(R.string.cat_remote),
    Audio(R.string.cat_audio),
    Subtitle(R.string.cat_subtitle),
    Source(R.string.cat_source),
    Metadata(R.string.cat_metadata),
    Tools(R.string.cat_tools),
    About(R.string.cat_about)
}

@Composable
fun SettingsScreen(
    mainNavController: NavHostController,
    settingsVM: SettingsViewModel = viewModel(),
    audioViewModel: AudioViewModel
) {
    // 获取 ViewModel

    val movieVM: MovieViewModel = viewModelWithFactory { RepositoryProvider.createMovieViewModel() }
    // 「清空播放历史」用：和手机端设置页同一个 ViewModel，调用 clearAll() 清空 media_history
    val mediaHistoryViewModel: MediaHistoryViewModel = viewModelWithFactory {
        RepositoryProvider.createMediaHistoryViewModel()
    }
    val state by settingsVM.uiState.collectAsState()
    val context = LocalContext.current
// 👇 1. 为lie创建 FocusRequester
    val listFocusRequester = remember { FocusRequester() }
    // 当前选中的分类，默认为第一个
    var selectedCategory by remember { mutableStateOf(SettingCategory.General) }

    // 焦点计数器 (用于隐藏的计数)
    var focusClickCount by remember { mutableIntStateOf(0) }
    // 跟踪上次点击时间，用于防止长按或焦点保持
    var lastClickTime by remember { mutableLongStateOf(0L) }

    // 重置焦点的协程
    LaunchedEffect(focusClickCount) {
        if (focusClickCount > 0) {
            val currentTime = System.currentTimeMillis()
            // 如果两次点击间隔超过 1000ms，则重置计数器
            if (currentTime - lastClickTime > 1000L) {
                focusClickCount = 0
            }
            lastClickTime = currentTime
        }
    }
    // 👇 关键：页面加载后，主动把焦点丢给按钮
    LaunchedEffect(Unit) {
        listFocusRequester.requestFocus()
    }
    // 使用 Row 实现左右两栏布局
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 24.dp, bottom = 24.dp)
    ) {
        // --- 左侧：导航栏 (占宽 30%) ---
        LazyColumn(
            modifier = Modifier
                .weight(0.3f)
                .fillMaxHeight()
                .selectableGroup() // 优化无障碍和焦点
                .padding(end = 12.dp).focusRequester(listFocusRequester),
            contentPadding = PaddingValues(horizontal = 16.dp)
        )
        {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 24.dp, start = 12.dp)
                )
            }
            items(SettingCategory.entries.toTypedArray()) { category ->
                CategoryItem(
                    category = category,
                    isSelected = category == selectedCategory,
                    onClick = { selectedCategory = category }
                )
            }
        }

        // --- 中间分割线 (可选) ---
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.border.copy(alpha = 0.5f))
        )

        // --- 右侧：内容区域 (占宽 70%) ---
        // 使用 Box 容纳内容，根据 selectedCategory 切换显示不同的 Composable
        Box(
            modifier = Modifier
                .weight(0.7f)
                .fillMaxHeight()
                .padding(horizontal = 32.dp)
        ) {
            // 这里使用 LazyColumn 保证右侧内容过多时也可以在内部滚动
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 50.dp)
            ) {
                item {
                    // 右侧顶部的标题提示
                    Text(
                        text = stringResource(selectedCategory.titleRes),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                }

                // 根据分类加载具体内容
                when (selectedCategory) {
                    SettingCategory.General -> item {
                        GeneralSection(state, settingsVM, context = context)
                    }

                    SettingCategory.Playback -> item {
                        PlaybackSection(state, settingsVM)
                    }

                    SettingCategory.Remote -> item {
                        RemoteSection(state, settingsVM)
                    }

                    SettingCategory.Audio -> item {
                        AudioSection(state, settingsVM)
                    }

                    SettingCategory.Subtitle -> item {
                        SubtitleSection(state, settingsVM, mainNavController)
                    }

                    SettingCategory.Source -> item {
                        SourceSection(state, settingsVM)
                    }

                    SettingCategory.Metadata -> item {
                        MetadataSection(state, settingsVM)
                    }

                    SettingCategory.Tools -> item {
                        ToolsSection(movieVM, audioViewModel, mediaHistoryViewModel)
                    }

                    SettingCategory.About -> item {
                        AboutSection(context, mainNavController)
                    }
                }
            }
        }
    }
}

// --- 左侧菜单项组件 ---
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CategoryItem(
    category: SettingCategory,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    ListItem(
        selected = isSelected,
        onClick = onClick,
        headlineContent = { Text(stringResource(category.titleRes)) },
        colors = myListItemCoverColor(),
        trailingContent = {
            if (isSelected) {
                Icon(painterResource(R.drawable.chevronright24dp), contentDescription = null)
            }
        },
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

// --- 以下为拆分后的右侧具体设置内容块 ---

@Composable
fun GeneralSection(state: SettingsUiState, settingsVM: SettingsViewModel,context: Context) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionSettingItem(
            title = stringResource(R.string.setting_app_lang),
            value = formatAppLang(state.appLang),
            onClick = {
                val next = when(state.appLang){
                    "" -> "zh"
                    "zh" -> "en"
                    "en" -> "ja"
                    else -> ""
                }
                settingsVM.setAppLanguage(context,next)
            }
        )

        SwitchSettingItem(
            title = stringResource(R.string.setting_hide_details),
            subtitle = stringResource(R.string.setting_hide_details_sub),
            checked = state.hideDetails,
            onCheckedChange = { settingsVM.toggleHideDetails(it) }
        )

        SwitchSettingItem(
            title = stringResource(R.string.setting_hide_net_speed),
            checked = state.hideNetworkSpeed,
            onCheckedChange = { settingsVM.toggleHideNetWorkSpeed(it) }
        )

        SwitchSettingItem(
            title = stringResource(R.string.setting_advanced_visual_effects),
            subtitle = stringResource(R.string.setting_advanced_visual_effects_sub),
            checked = state.tvAdvancedVisualEffects,
            onCheckedChange = settingsVM::setTvAdvancedVisualEffects
        )
    }
}

@Composable
fun PlaybackSection(state: SettingsUiState, settingsVM: SettingsViewModel) {

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // --- 播放内核 ---
        ActionSettingItem(
            title = stringResource(R.string.setting_default_player),
            value = if (state.defaultPlayer == "vlc") stringResource(R.string.setting_default_player_vlc) else stringResource(R.string.setting_default_player_exo),
            onClick = {
                val next = if (state.defaultPlayer == "exo") "vlc" else "exo"
                settingsVM.setDefaultPlayer(next)
            }
        )
        SwitchSettingItem(
            title = stringResource(R.string.setting_tunneling),
            subtitle = stringResource(R.string.setting_tunneling_sub),
            checked = state.enableTunneling,
            onCheckedChange = { settingsVM.toggleTunneling(it) }
        )

        // --- 画面 ---
        SwitchSettingItem(
            title = stringResource(R.string.setting_lock_video_ratio),
            checked = state.lockVideoRatio,
            onCheckedChange = { settingsVM.toggleLockVideoRatio(it) }
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_global_video_ratio),
            subtitle = stringResource(R.string.setting_global_video_ratio_sub),
            value = formatAspectRatio(aspectRatioFromName(state.globalVideoRatio)),
            onClick = {
                val entries = MzAspectRatio.entries
                val next = entries[(aspectRatioFromName(state.globalVideoRatio).ordinal + 1) % entries.size]
                settingsVM.setGlobalVideoRatio(next.name)
            }
        )

        // --- 播放行为 ---
        ActionSettingItem(
            title = stringResource(R.string.setting_video_finish_action),
            value = formatVideoFinishAction(state.videoFinishAction),
            onClick = {
                settingsVM.setVideoFinishAction((state.videoFinishAction + 1) % VIDEO_FINISH_ACTION_COUNT)
            }
        )
        NumberControl(
            value = state.ffDuration,
            onValueChange = { settingsVM.setFFDuration(it) },
            maxValue = 600,
            minValue = 5,
            label = stringResource(R.string.setting_ff_duration)
        )
        NumberControl(
            value = state.rwDuration,
            onValueChange = { settingsVM.setRWDuration(it) },
            maxValue = 600,
            minValue = 5,
            label = stringResource(R.string.setting_rw_duration)
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_seek_acceleration),
            subtitle = stringResource(R.string.setting_seek_acceleration_sub),
            value = formatSeekAccelerationLevel(state.seekAccelerationLevel),
            onClick = { settingsVM.nextSeekAccelerationLevel() }
        )
        SwitchSettingItem(
            title = stringResource(R.string.setting_remember_playback_pref),
            subtitle = stringResource(R.string.setting_remember_playback_pref_sub),
            checked = state.rememberPlaybackPreference,
            onCheckedChange = { settingsVM.toggleRememberPlaybackPreference(it) }
        )
    }
}

// 遥控器与交互：播放页内上/下键绑定的功能
@Composable
fun RemoteSection(state: SettingsUiState, settingsVM: SettingsViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionSettingItem(
            title = stringResource(R.string.setting_dpad_up_action),
            value = formatDpadAction(state.dpadUpAction),
            onClick = {
                settingsVM.setDpadUpAction(nextDpadAction(state.dpadUpAction))
            }
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_dpad_down_action),
            value = formatDpadAction(state.dpadDownAction),
            onClick = {
                settingsVM.setDpadDownAction(nextDpadAction(state.dpadDownAction))
            }
        )
        // 单击左右键快进/快退时的反馈：默认弹底部控制栏（老行为），可关掉只留箭头脉冲
        SwitchSettingItem(
            title = stringResource(R.string.setting_dpad_seek_show_controls),
            subtitle = stringResource(R.string.setting_dpad_seek_show_controls_sub),
            checked = state.dpadSeekShowControls,
            onCheckedChange = { settingsVM.toggleDpadSeekShowControls(it) }
        )
    }
}

@Composable
fun AudioSection(state: SettingsUiState, settingsVM: SettingsViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionSettingItem(
            title = stringResource(R.string.setting_audio_lang),
            value = formatLang(state.audioLang),
            onClick = {
                val next = when (state.audioLang) {
                    "" -> "zh"; "zh" -> "en"; else -> ""
                }
                settingsVM.setAudioLanguage(next)
            }
        )
        SwitchSettingItem(
            title =stringResource(R.string.setting_passthrough),
            subtitle = stringResource(R.string.setting_passthrough_sub),
            checked = state.enablePassthrough,
            onCheckedChange = { settingsVM.togglePassthrough(it) }
        )
        // 新增音频解码模式切换选项
        ActionSettingItem(
            title = stringResource(R.string.setting_exo_audio_decode_mode),
            value = formatAudioDecodeMode(state.exoAudioDecodeMode),
            onClick = {
                // 循环切换逻辑: 1(硬优先) -> 2(软优先) -> 0(纯硬解) -> 1(硬优先)
                val next = when (state.exoAudioDecodeMode) {
                    1 -> 2
                    2 -> 0
                    else -> 1
                }
                settingsVM.setExoAudioDecodeMode(next)
            }
        )

    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SubtitleSection(state: SettingsUiState, settingsVM: SettingsViewModel, navController: NavHostController) {
    val secondsUnit = stringResource(R.string.unit_seconds)
    val engineTabs = listOf(R.string.setting_default_player_exo, R.string.setting_default_player_vlc)
    val tabFocusRequesters = remember { List(engineTabs.size) { FocusRequester() } }
    var selectedTab by rememberSaveable { mutableIntStateOf(if (state.defaultPlayer == "vlc") 1 else 0) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.setting_subtitle_common),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        NumberControl(
            value = state.subFontSize.toInt(),
            onValueChange = { settingsVM.setSubFontSize(it.toFloat()) },
            maxValue = 100,
            minValue = 16,
            label = stringResource(R.string.setting_font_size),
            subtitle = stringResource(R.string.setting_sub_font_size_shared),
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_sub_font),
            subtitle = stringResource(R.string.setting_sub_font_sub),
            value = formatSubFontName(state.subFontPath),
            onClick = { navController.navigate("FontPickerScreen") }
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_font_color),
            value = stringResource(if (state.subColor == 0xFFFFFFFF) R.string.color_white else R.string.color_yellow),
            onClick = {
                val next = if (state.subColor == 0xFFFFFFFF) 0xFFFFFF00 else 0xFFFFFFFF
                settingsVM.setSubColor(next)
            }
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_bg_color),
            value = parseBgColorName(state.subBgColor),
            onClick = {
                val next = when (state.subBgColor) {
                    0x80000000 -> 0x80FFFFFF
                    0x80FFFFFF -> 0x80FFFF00
                    0x80FFFF00 -> 0x00000000
                    else -> 0x80000000
                }
                settingsVM.setSubBgColor(next)
            }
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_sub_lang),
            value = formatLang(state.subLang),
            onClick = {
                val next = when (state.subLang) {
                    "" -> "zh"; "zh" -> "en"; else -> ""
                }
                settingsVM.setSubLanguage(next)
            }
        )
        // 字幕时间轴偏移：正值 = 字幕延后出现，负值 = 字幕提前出现。
        // 播放页浮层里也有同样一个入口，改的是同一个值。
        NumberControl(
            value = state.subtitleDelayMs,
            onValueChange = { settingsVM.setSubtitleDelayMs(it) },
            maxValue = SubtitleOffsetLogic.MAX_MS,
            minValue = -SubtitleOffsetLogic.MAX_MS,
            label = stringResource(R.string.setting_subtitle_delay),
            step = SubtitleOffsetLogic.STEP_MS,
            displayValue = { SubtitleOffsetLogic.formatSeconds(it) + secondsUnit },
            subtitle = stringResource(R.string.ui_label_subtitle_delay_text_only)
        )
        SwitchSettingItem(
            title = stringResource(R.string.setting_auto_load_subtitle),
            subtitle = stringResource(R.string.setting_auto_load_subtitle_sub),
            checked = state.autoLoadSubtitle,
            onCheckedChange = { settingsVM.toggleAutoLoadSubtitle(it) }
        )

        Text(
            text = stringResource(R.string.setting_subtitle_engine),
            modifier = Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        Row(
            modifier = Modifier
                .focusRestorer(tabFocusRequesters[selectedTab])
                .focusGroup()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            engineTabs.forEachIndexed { index, label ->
                FilterChip(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    modifier = Modifier
                        .height(40.dp)
                        .focusRequester(tabFocusRequesters[index])
                        .onFocusChanged { if (it.isFocused) selectedTab = index }
                        .semantics { role = Role.Tab },
                    shape = FilterChipDefaults.shape(shape = RoundedCornerShape(percent = 50)),
                    colors = mySideFilterChipColor(),
                    scale = FilterChipDefaults.scale(focusedScale = 1.05f),
                    border = FilterChipDefaults.border(
                        border = Border.None,
                        selectedBorder = Border.None,
                        focusedSelectedBorder = Border.None
                    )
                ) {
                    Text(
                        text = stringResource(label),
                        modifier = Modifier.padding(horizontal = 6.dp),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        if (selectedTab == 0) {
            ExoSubtitleSettings(state, settingsVM)
        } else {
            VlcSubtitleSettings(state, settingsVM)
        }
    }
}

@Composable
private fun ExoSubtitleSettings(state: SettingsUiState, settingsVM: SettingsViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberControl(
            value = state.subBottomPadding.toInt(),
            onValueChange = { settingsVM.setSubBottomPadding(it.toFloat()) },
            maxValue = 200,
            minValue = -100,
            label = stringResource(R.string.setting_bottom_padding)
        )
        SwitchSettingItem(
            title = stringResource(R.string.setting_force_pgs_center),
            subtitle = stringResource(R.string.setting_force_pgs_center_sub),
            checked = state.forcePgsCenter,
            onCheckedChange = { settingsVM.togglePgsCenter(it) }
        )
    }
}

@Composable
private fun VlcSubtitleSettings(state: SettingsUiState, settingsVM: SettingsViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberControl(
            value = state.vlcSubtitleMarginPx,
            onValueChange = settingsVM::setVlcSubtitleMarginPx,
            maxValue = VlcSubtitlePosition.MAX_PX,
            minValue = -VlcSubtitlePosition.MAX_PX,
            step = VlcSubtitlePosition.STEP_PX,
            label = stringResource(R.string.setting_vlc_sub_position),
            displayValue = VlcSubtitlePosition::format,
            subtitle = stringResource(R.string.setting_vlc_sub_position_sub)
        )
        NumberControl(
            value = state.subAssScale,
            onValueChange = { settingsVM.setSubAssScale(it) },
            maxValue = 300,
            minValue = 50,
            step = 5,
            label = stringResource(R.string.setting_ass_scale),
            displayValue = { "$it%" },
            subtitle = stringResource(R.string.setting_ass_scale_sub)
        )
        SwitchSettingItem(
            title = stringResource(R.string.setting_ignore_ass_font),
            subtitle = stringResource(R.string.setting_ignore_ass_font_sub),
            checked = state.ignoreAssFont,
            onCheckedChange = { settingsVM.toggleIgnoreAssFont(it) }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SourceSection(state: SettingsUiState, settingsVM: SettingsViewModel) {

    Column(Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(
                if (state.scrapingEnabled) R.string.setting_source_switch_hint
                else R.string.ui_label_scraping_disabled
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Gray
        )
        if (state.scrapingEnabled) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val modifier = Modifier.weight(1f)
                DataSourceSwitch("SMB", state.smb, modifier) { settingsVM.toggleSource("SMB", it) }
                DataSourceSwitch("WebDav", state.webdav, modifier) { settingsVM.toggleSource("WebDav", it) }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val modifier = Modifier.weight(1f)
                DataSourceSwitch("FTP", state.ftp, modifier) { settingsVM.toggleSource("FTP", it) }
                DataSourceSwitch("NFS", state.nfs, modifier) { settingsVM.toggleSource("NFS", it) }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                val modifier = Modifier.weight(1f)
                DataSourceSwitch("Local", state.local, modifier) { settingsVM.toggleSource("Local", it) }
                DataSourceSwitch("HTTP", state.http, modifier) { settingsVM.toggleSource("HTTP", it) }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        SwitchSettingItem(
            title = stringResource(R.string.setting_webdav_remove_first_item),
            subtitle = stringResource(R.string.setting_webdav_remove_first_item_sub),
            checked = state.removeWebDavFirstItem,
            onCheckedChange = { settingsVM.toggleRemoveWebDavFirstItem(it) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        // 文件浏览排序：六个协议共用一条，点一下换一档（更细的选择在各列表页的排序按钮里）
        ActionSettingItem(
            title = stringResource(R.string.setting_file_sort),
            subtitle = stringResource(R.string.setting_file_sort_sub),
            value = formatFileSort(state.fileBrowserSort),
            onClick = { settingsVM.nextFileBrowserSort() }
        )
    }
}

// 刮削与媒体库：TMDB 元数据来源 + 本地 NFO 优先 + 批量扫描深度
@Composable
fun MetadataSection(state: SettingsUiState, settingsVM: SettingsViewModel) {
    var showTmdbConfig by remember(state.scrapingEnabled) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwitchSettingItem(
            title = stringResource(R.string.setting_scraping_enabled),
            subtitle = stringResource(R.string.setting_scraping_enabled_sub),
            checked = state.scrapingEnabled,
            onCheckedChange = settingsVM::toggleScrapingEnabled
        )
        if (!state.scrapingEnabled) return@Column

        ActionSettingItem(
            title = stringResource(R.string.setting_tmdb_api_mirror),
            subtitle = stringResource(R.string.setting_tmdb_api_mirror_sub),
            value = if (state.tmdbBaseUrl == SettingsRepository.DEFAULT_TMDB_URL) "Official" else state.tmdbBaseUrl,
            onClick = { showTmdbConfig = true }
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_tmdb_result_lang),
            value = formatTmdbLang(state.tmdbResultLang),
            onClick = {
                val next = when (state.tmdbResultLang) {
                    "" -> "zh-CN"
                    "zh-CN" -> "zh-TW"
                    "zh-TW" -> "en-US"
                    "en-US" -> "ja-JP"
                    "ja-JP" -> "ko-KR"
                    else -> ""
                }
                settingsVM.setTmdbResultLang(next)
            }
        )
        SwitchSettingItem(
            title = stringResource(R.string.setting_prioritize_nfo),
            subtitle = stringResource(R.string.setting_prioritize_nfo_sub),
            checked = state.prioritizeLocalNfo,
            onCheckedChange = { settingsVM.togglePrioritizeLocalNfo(it) }
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_scrape_source),
            subtitle = stringResource(R.string.setting_scrape_source_sub),
            value = formatScrapeSource(state.scrapeSourcePriority),
            onClick = { settingsVM.toggleScrapeSourcePriority() }
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_scrape_timeout),
            subtitle = stringResource(R.string.setting_scrape_timeout_sub),
            value = formatScrapeTimeout(state.scrapeTimeoutSeconds),
            onClick = { settingsVM.nextScrapeTimeout() }
        )
        ActionSettingItem(
            title = stringResource(R.string.setting_recursive_scan_level),
            subtitle = stringResource(R.string.setting_recursive_scan_level_sub),
            value = formatRecursiveScanLevel(state.recursiveScanLevel),
            onClick = {
                val next = (state.recursiveScanLevel + 1) % 6
                settingsVM.setRecursiveScanLevel(next)
            }
        )
    }

    if (showTmdbConfig) {
        TMDBConfigDialog(
            settingsVM = settingsVM,
            onDismiss = { showTmdbConfig = false }
        )
    }
}

@Composable
fun ToolsSection(
    movieVM: MovieViewModel,
    audioViewModel: AudioViewModel,
    mediaHistoryViewModel: MediaHistoryViewModel
) {
    val context = LocalContext.current
    // 清理弹窗：影视库 / 音乐库 / 播放历史
    var showClearMovieDialog by remember { mutableStateOf(false) }
    var showClearAudioDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // --- 权限管理板块 ---
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.cat_tools),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = Color.White.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(8.dp)
            ) {
                FilePermissionScreen()
            }
        }

        // --- 数据库管理板块 ---
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.tool_section_database),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = Color.White.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        MyIconButton(
                            text = stringResource(R.string.btn_clear_movie_db),
                            icon = R.drawable.delete24dp,
                            modifier = Modifier.weight(1f),
                            onClick = { showClearMovieDialog = true }
                        )
                        MyIconButton(
                            text = stringResource(R.string.btn_clear_audio_db),
                            icon = R.drawable.delete24dp,
                            modifier = Modifier.weight(1f),
                            onClick = { showClearAudioDialog = true }
                        )
                    }
                    // 播放历史与「影视库 / 音乐库」是两回事：前者只是 media_history 里的进度记录，
                    // 清掉不影响已刮削的影片信息，所以单独占一行，图标也用「历史」而不是垃圾桶
                    MyIconButton(
                        text = stringResource(R.string.ui_label_clear_playback_history),
                        icon = R.drawable.historyoff24dp,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showClearHistoryDialog = true }
                    )
                }
            }
        }

        // --- 性能测试工具板块 ---
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.tool_section_performance),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = Color.White.copy(alpha = 0.05f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(8.dp)
            ) {
                PerformanceTestScreen()
            }
        }
    }

    // 4. 在界面底部挂载弹窗组件（当状态为 true 时显示）
    if (showClearMovieDialog) {
        DeleteConfirmDialog(
            title = stringResource(R.string.btn_clear_movie_db), // 可以直接复用按钮的文案当标题
            message = stringResource(R.string.msg_clear_movie_db_confirm),
            confirmLabel = stringResource(R.string.ui_label_clear),
            onConfirm = {
                // 用户点击确认后，真正执行清理逻辑
                movieVM.clearMediaLibrary()
                showClearMovieDialog = false
            },
            onDismiss = {
                // 关闭弹窗
                showClearMovieDialog = false
            }
        )
    }

    if (showClearAudioDialog) {
        DeleteConfirmDialog(
            title = stringResource(R.string.btn_clear_audio_db),
            message = stringResource(R.string.msg_clear_audio_db_confirm),
            confirmLabel = stringResource(R.string.ui_label_clear),
            onConfirm = {
                audioViewModel.clearLibrary()
                showClearAudioDialog = false
            },
            onDismiss = {
                showClearAudioDialog = false
            }
        )
    }

    if (showClearHistoryDialog) {
        DeleteConfirmDialog(
            title = stringResource(R.string.ui_label_clear_playback_history),
            message = stringResource(R.string.ui_label_clear_playback_history_confirm),
            confirmLabel = stringResource(R.string.ui_label_clear),
            onConfirm = {
                mediaHistoryViewModel.clearAll()
                showClearHistoryDialog = false
                MzToastManager.show(
                    context.getString(R.string.ui_label_playback_history_cleared)
                )
            },
            onDismiss = {
                showClearHistoryDialog = false
            }
        )
    }
}


// --- 基础组件 (保持大致不变，略微调整以适应新布局) ---

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SwitchSettingItem(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        selected = false,
        onClick = { onCheckedChange(!checked) },
        headlineContent = { Text(title) },
        colors = myListItemCoverColor(),
        supportingContent = if (subtitle != null) {
            { Text(subtitle) }
        } else null,
        trailingContent = {
            // 默认开关是 Material 的紫色，和整页暖白/深灰的配色不是一套；
            // 打开态改成暖金色轨道 + 深色滑块，和侧边栏选中色、卡片描边同一个色系
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF16151A),
                    checkedTrackColor = Color(0xFFE9C46A),
                    checkedBorderColor = Color(0xFFE9C46A),
                    uncheckedThumbColor = Color(0xFF9A96A6),
                    uncheckedTrackColor = Color(0xFF2A2A32),
                    uncheckedBorderColor = Color(0xFF4A4752)
                )
            )
        },
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ActionSettingItem(
    title: String,
    value: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    ListItem(
        selected = false,
        onClick = onClick,
        headlineContent = { Text(title) },
        colors = myListItemCoverColor(),
        supportingContent = if (subtitle != null) {
            { Text(subtitle) }
        } else null,
        trailingContent = {
            Text(text = value, style = MaterialTheme.typography.bodyMedium)
        },
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DataSourceSwitch(
    name: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit
) {
    FilterChip(
        selected = checked,
        onClick = { onCheckedChange(!checked) },
        colors = mySideFilterChipColor(),
        scale = FilterChipDefaults.scale(1f, 1.05f),
        modifier = modifier,
        leadingIcon = {
            if (checked) Icon(painterResource(R.drawable.check24dp), contentDescription = null)
        }
    ) {
        Text(name)
    }
}
val PackageInfo.versionCodeCompat: Long
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        longVersionCode // API 28+ 使用这个
    } else {
        @Suppress("DEPRECATION")
        android.R.attr.versionCode.toLong() // 旧版本使用这个，并压制警告
    }
@Composable
fun AboutSection(context: Context, navController: NavHostController) {
    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
    // 用于记录点击次数
    var clickCount by remember { mutableIntStateOf(0) }
    // 记录最后一次点击时间，超过 2 秒没点就重置计数
    var lastClickTime by remember { mutableLongStateOf(0L) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // --- 头部：Logo 和 版本信息 ---
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(colorResource(R.color.ic_launcher_background), RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    // 将自适应图标 108dp 画布中间的 72dp 对齐到 100dp 背景。
                    modifier = Modifier.requiredSize(150.dp)
                )
            }
            Spacer(Modifier.width(24.dp))
            Column {
                Text(
                    text = context.getString(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(8.dp)),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = Color.Transparent,
                        focusedContainerColor = Color.White.copy(alpha = 0.1f),
                        pressedContainerColor = Color.White.copy(alpha = 0.2f)
                    ),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)))
                    ),
                    onClick = {
                        val currentTime = System.currentTimeMillis()
                        if (currentTime - lastClickTime < 1000) {
                            clickCount++
                        } else {
                            clickCount = 1
                        }
                        lastClickTime = currentTime

                        if (clickCount >= 5) {
                            clickCount = 0
                            if (System.currentTimeMillis() % 2 == 0L) {
                                navController.navigate("SolarSystemScreen")
                            } else {
                                navController.navigate("BlackHoleSimulationScreen")
                            }
                        }
                    }
                ) {
                    Text(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        text = stringResource(R.string.ui_label_version_prefix) + "${pkgInfo?.versionName} (${pkgInfo?.versionCodeCompat})",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                }
            }
        }

        // --- 内容：项目链接和版权 ---
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AboutItem(
                label = stringResource(R.string.ui_label_author),
                value = "@MZHSY",
            )

            AboutItem(
                label = stringResource(R.string.ui_label_official_website),
                value = "https://mzdkplayer.pages.dev/",
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, "https://mzdkplayer.pages.dev/".toUri())
                    context.startActivity(intent)
                }
            )

            AboutItem(
                label = stringResource(R.string.ui_label_github),
                value = "https://github.com/mzhsy1/MzDKPlayer",
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW,
                        "https://github.com/mzhsy1/MzDKPlayer".toUri())
                    context.startActivity(intent)
                }
            )

            AboutItem(
                label = stringResource(R.string.ui_label_gitee),
                value = "https://gitee.com/mzhsy/MzDKPlayer",
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW,
                        "https://gitee.com/mzhsy/MzDKPlayer".toUri())
                    context.startActivity(intent)
                }
            )
        }

        // --- 底部：版权和免责声明 ---
        Column(
            modifier = Modifier.padding(top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.ui_label_copyright),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.4f)
            )
            Text(
                text = stringResource(R.string.ui_label_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.3f)
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun AboutItem(
    label: String,
    value: String,
    icon: Int? = null,
    onClick: (() -> Unit)? = null
) {
    ListItem(
        selected = false,
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        headlineContent = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.6f)
            )
        },
        supportingContent = {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White
            )
        },
        leadingContent = icon?.let {
            { Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(24.dp)) }
        },
        shape = ListItemDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors = ListItemDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.05f),
            focusedContainerColor = Color.White.copy(alpha = 0.15f),
            pressedContainerColor = Color.White.copy(alpha = 0.2f),
            contentColor = Color.White,
            focusedContentColor = Color.White
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

// --- Helper Functions ---
// 「设置里存的原始值 → 界面文案」的映射（formatLang / parseBgColorName / formatSubFontName /
// formatAppLang / formatAudioDecodeMode / formatRecursiveScanLevel / formatTmdbLang）
// 第八阶段搬到了 main 的 `ui/common/SettingValueText.kt`：
// 手机端设置页要用同一批文案，两端各写一份迟早会漂移。

// 遥控器上下键可选功能列表见 `DpadActionPolicy.ORDER`（纯逻辑在 core，播放页要按同一份 code 分流）
private fun nextDpadAction(current: String): String = DpadActionPolicy.next(current)

@Composable
fun formatDpadAction(code: String): String = when (code) {
    DpadActionPolicy.AUDIO -> stringResource(R.string.ui_label_audio_track)
    DpadActionPolicy.SUBTITLE -> stringResource(R.string.ui_label_subtitle_select)
    DpadActionPolicy.DANMAKU -> stringResource(R.string.ui_label_danmaku_settings)
    DpadActionPolicy.VIDEO -> stringResource(R.string.ui_label_video_track)
    DpadActionPolicy.SPEED -> stringResource(R.string.ui_label_speed)
    DpadActionPolicy.ASPECT_RATIO -> stringResource(R.string.ui_label_aspect_ratio)
    DpadActionPolicy.CONTROLS -> stringResource(R.string.ui_label_show_controls)
    DpadActionPolicy.PLAYLIST -> stringResource(R.string.ui_label_playlist)
    else -> stringResource(R.string.ui_label_unknown)
}
