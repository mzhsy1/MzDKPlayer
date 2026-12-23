package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.DenseListItem
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import com.kuaishou.akdanmaku.ui.DanmakuPlayer
import kotlinx.coroutines.flow.StateFlow
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.VideoItem
import org.mz.mzdkplayer.player.core.IMzPlayer
import org.mz.mzdkplayer.player.core.MzAspectRatio
import org.mz.mzdkplayer.player.core.MzBasicTrack
import org.mz.mzdkplayer.player.core.MzIsoTitle
import org.mz.mzdkplayer.player.core.MzVideoTrack
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.ui.common.formatAspectRatio
import org.mz.mzdkplayer.ui.theme.TvListItemPalette
import org.mz.mzdkplayer.ui.theme.mySideListItemColor
import org.mz.mzdkplayer.viewmodel.SettingsViewModel
import org.mz.mzdkplayer.viewmodel.VideoPlayerViewModel

private val SettingsBackground = Brush.verticalGradient(
    listOf(TvListItemPalette.container.copy(alpha = 0.96f), PlaybackShade.copy(alpha = 0.94f))
)

private data class SettingOption(
    val panel: VideoPanel,
    val title: Int,
    val icon: Int,
    val value: String? = null
)

@Composable
private fun RootSettingsPanel(
    state: VideoPlayerState,
    videoPlayerViewModel: VideoPlayerViewModel,
    mediaUri: String,
    useVlc: Boolean,
    isoTitles: List<MzIsoTitle>,
    playbackSpeed: Float,
    currentAspectRatio: MzAspectRatio
) {
    val isIso = Tools.extractFileExtension(mediaUri).uppercase() == "ISO"
    val showBluRayIcon = useVlc && isIso
    val options = listOf(
        SettingOption(
            if (showBluRayIcon && isoTitles.isNotEmpty()) VideoPanel.IsoTitle else VideoPanel.Video,
            R.string.ui_label_video_track,
            if (showBluRayIcon) R.drawable.blu_ray_disc else R.drawable.baseline_hd_24
        ),
        SettingOption(VideoPanel.Audio, R.string.ui_label_audio_track, R.drawable.baseline_speaker_24),
        SettingOption(VideoPanel.Subtitle, R.string.ui_label_subtitle_select, R.drawable.player_subtitles),
        SettingOption(VideoPanel.SubtitleTiming, R.string.ui_label_subtitle_delay, R.drawable.player_sync),
        SettingOption(VideoPanel.Speed, R.string.ui_label_speed, R.drawable.player_speed, "$playbackSpeed×"),
        SettingOption(
            VideoPanel.AspectRatio, R.string.ui_label_aspect_ratio,
            R.drawable.player_aspect_ratio, formatAspectRatio(currentAspectRatio)
        ),
        SettingOption(VideoPanel.Danmaku, R.string.ui_label_danmaku_settings, R.drawable.video_danmu_config),
        SettingOption(VideoPanel.Playlist, R.string.ui_label_playlist, R.drawable.player_playlist),
        SettingOption(VideoPanel.FinishAction, R.string.setting_video_finish_action, R.drawable.baseline_settings_24)
    )
    val focus = rememberPanelListFocus(options.size, options.indexOfFirst { it.panel == state.panel.returnTo })

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.ui_label_settings),
                fontWeight = FontWeight.Bold,
                color = TvListItemPalette.content,
                fontSize = 24.sp,
                lineHeight = 30.sp
            )
            Text(
                text = stringResource(if (useVlc) R.string.setting_default_player_vlc else R.string.setting_default_player_exo),
                color = TvListItemPalette.focusedSelectedContainer,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        LazyColumn(
            state = focus.listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(options.size) { index ->
                val option = options[index]
                SettingItem(
                    title = stringResource(option.title),
                    icon = option.icon,
                    value = option.value,
                    modifier = focus.item(index),
                    onClick = { state.openPanel(option.panel) }
                )
            }
            item {
                SettingItem(
                    title = stringResource(
                        if (videoPlayerViewModel.isCusSubtitleViewVis) R.string.ui_label_hide_custom_subtitle
                        else R.string.ui_label_show_custom_subtitle
                    ),
                    icon = R.drawable.player_subtitles_off,
                    onClick = {
                        videoPlayerViewModel.isCusSubtitleViewVis = !videoPlayerViewModel.isCusSubtitleViewVis
                    }
                )
            }
        }
    }
}

@Composable
private fun SettingItem(
    title: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null
) {
    DenseListItem(
        selected = false,
        onClick = onClick,
        modifier = modifier,
        shape = ListItemDefaults.shape(RoundedCornerShape(10.dp)),
        scale = ListItemDefaults.scale(focusedScale = 1.02f),
        colors = mySideListItemColor(),
        headlineContent = {
            Text(title, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
        },
        leadingContent = { Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (value != null) {
                    Text(
                        text = value,
                        modifier = Modifier.widthIn(max = 116.dp).alpha(0.8f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp).alpha(0.65f)
                )
            }
        }
    )
}

@Composable
fun BoxScope.VideoPlayerTrackSelectionPanel(
    videoPlayerViewModel: VideoPlayerViewModel,
    settingsViewModel: SettingsViewModel,
    player: IMzPlayer,
    audioTracks: List<MzBasicTrack>,
    videoTracks: List<MzVideoTrack>,
    subtitleTracksFlow: StateFlow<List<MzBasicTrack>>,
    isoTitles: List<MzIsoTitle>,
    playbackSpeed: Float,
    currentAspectRatio: MzAspectRatio,
    enablePassthrough: Boolean,
    mDanmakuPlayer: DanmakuPlayer,
    mediaUri: String,
    useVlc: Boolean,
    state: VideoPlayerState,
    playlist: List<VideoItem>,
    playlistIndex: Int,
    onLoadExternalSubtitle: () -> Unit,
    onVideoSelected: (VideoItem) -> Unit
) {
    AnimatedVisibility(
        visible = state.panelVisible,
        enter = fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 5 },
        exit = fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { it / 5 },
        modifier = Modifier
            .width(360.dp)
            .fillMaxHeight()
            .align(AbsoluteAlignment.CenterRight)
    ) {
        val entry = state.panel
        val empty = when (entry.page) {
            VideoPanel.Audio -> audioTracks.isEmpty()
            VideoPanel.Video -> videoTracks.isEmpty()
            VideoPanel.IsoTitle -> isoTitles.isEmpty()
            VideoPanel.Playlist -> playlist.isEmpty()
            else -> false
        }
        val emptyFocus = remember { FocusRequester() }
        LaunchedEffect(entry, empty, state.panelVisible) {
            if (empty && state.panelVisible) emptyFocus.requestFocus()
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SettingsBackground)
                .focusProperties {
                    onExit = { if (state.panelVisible) cancelFocusChange() }
                    onEnter = { if (!state.panelVisible) cancelFocusChange() }
                }
                .focusGroup()
                .focusRequester(emptyFocus)
                .focusable(enabled = empty)
        ) {
            key(entry) {
                when (entry.page) {
                    VideoPanel.Settings -> RootSettingsPanel(
                        state = state,
                        videoPlayerViewModel = videoPlayerViewModel,
                        mediaUri = mediaUri,
                        useVlc = useVlc,
                        isoTitles = isoTitles,
                        playbackSpeed = playbackSpeed,
                        currentAspectRatio = currentAspectRatio
                    )

                    VideoPanel.Audio -> AudioTrackPanel(audioTracks, player::selectAudioTrack)

                    VideoPanel.Video -> VideoTrackPanel(videoTracks, player::selectVideoTrack)

                    VideoPanel.Danmaku -> DanmakuPanel(
                        danmakuPlayer = mDanmakuPlayer,
                        videoPlayerViewModel = videoPlayerViewModel,
                    )

                    VideoPanel.IsoTitle -> IsoTitlePanel(
                        lists = isoTitles,
                        onTitleSelected = { title ->
                            player.selectIsoTitle(title.index)
                        }
                    )

                    VideoPanel.Speed -> PlaybackSpeedPanel(
                        currentSpeed = playbackSpeed,
                        onSpeedSelected = player::setPlaybackSpeed,
                        isPassthroughEnabled = enablePassthrough
                    )

                    VideoPanel.AspectRatio -> {
                        val settingsState by settingsViewModel.uiState.collectAsState()
                        AspectRatioPanel(
                            currentRatio = currentAspectRatio,
                            isLocked = settingsState.lockVideoRatio,
                            onRatioSelected = { ratio ->
                                player.setAspectRatio(ratio)
                                if (settingsState.lockVideoRatio) {
                                    settingsViewModel.setGlobalVideoRatio(ratio.name)
                                }
                            },
                            onLockedChange = { locked ->
                                settingsViewModel.toggleLockVideoRatio(locked)
                                if (locked) {
                                    settingsViewModel.setGlobalVideoRatio(currentAspectRatio.name)
                                }
                            }
                        )
                    }

                    VideoPanel.Subtitle -> SubtitleTrackPanel(
                        subtitleTracks = subtitleTracksFlow,
                        onTrackSelected = player::selectSubtitleTrack,
                        onLoadExternalSubtitle = onLoadExternalSubtitle
                    )

                    VideoPanel.SubtitleTiming -> {
                        val settingsState by settingsViewModel.uiState.collectAsState()
                        SubtitleTimingPanel(
                            currentDelayMs = settingsState.subtitleDelayMs,
                            useVlc = useVlc,
                            onDelayChange = { newDelayMs ->
                                // 设置页与这里共用同一个存储值，顺手同步给播放器即时生效
                                settingsViewModel.setSubtitleDelayMs(newDelayMs)
                                player.setSubtitleDelay(newDelayMs)
                            }
                        )
                    }

                    VideoPanel.Playlist -> VideoListPanel(
                        selectedIndex = playlistIndex,
                        onVideoSelected = { videoItem, _ ->
                            state.dismissOverlays()
                            onVideoSelected(videoItem)
                        },
                        lists = playlist
                    )

                    VideoPanel.FinishAction -> VideoFinishActionPanel(settingsViewModel)
                }
            }
        }
    }
}
