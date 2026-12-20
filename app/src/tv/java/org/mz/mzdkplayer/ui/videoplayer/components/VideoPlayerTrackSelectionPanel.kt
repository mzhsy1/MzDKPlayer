package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import org.mz.mzdkplayer.common.handleDPadKeyEvents
import org.mz.mzdkplayer.data.model.VideoItem
import org.mz.mzdkplayer.data.repository.VideoPlaylistRepository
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

@Composable
private fun RootSettingsPanel(
    videoPlayerViewModel: VideoPlayerViewModel,
    mediaUri: String,
    useVlc: Boolean,
    isoTitles: List<MzIsoTitle>,
    playbackSpeed: Float,
    currentAspectRatio: MzAspectRatio
) {
    val isIso = Tools.extractFileExtension(mediaUri).uppercase() == "ISO"
    val showBluRayIcon = useVlc && isIso
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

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
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            item {
                SettingItem(
                    title = stringResource(R.string.ui_label_video_track),
                    icon = if (showBluRayIcon) R.drawable.blu_ray_disc else R.drawable.baseline_hd_24,
                    modifier = Modifier.focusRequester(focusRequester),
                    onClick = {
                        if (useVlc && isIso && isoTitles.isNotEmpty()) {
                            videoPlayerViewModel.selectedAorVorS = "ISO"
                        } else {
                            videoPlayerViewModel.selectedAorVorS = "V"
                        }
                    }
                )
            }
            item {
                SettingItem(
                    title = stringResource(R.string.ui_label_audio_track),
                    icon = R.drawable.baseline_speaker_24,
                    onClick = { videoPlayerViewModel.selectedAorVorS = "A" }
                )
            }
            item {
                SettingItem(
                    title = stringResource(R.string.ui_label_subtitle_select),
                    icon = R.drawable.player_subtitles,
                    onClick = { videoPlayerViewModel.selectedAorVorS = "S" }
                )
            }
            item {
                SettingItem(
                    title = stringResource(R.string.ui_label_subtitle_delay),
                    icon = R.drawable.player_sync,
                    onClick = { videoPlayerViewModel.selectedAorVorS = "SUBTIME" }
                )
            }
            item {
                SettingItem(
                    title = stringResource(R.string.ui_label_speed),
                    icon = R.drawable.player_speed,
                    value = "$playbackSpeed×",
                    onClick = { videoPlayerViewModel.selectedAorVorS = "SPEED" }
                )
            }
            item {
                SettingItem(
                    title = stringResource(R.string.ui_label_aspect_ratio),
                    icon = R.drawable.player_aspect_ratio,
                    value = formatAspectRatio(currentAspectRatio),
                    onClick = { videoPlayerViewModel.selectedAorVorS = "R" }
                )
            }
            item {
                SettingItem(
                    title = stringResource(R.string.ui_label_danmaku_settings),
                    icon = R.drawable.video_danmu_config,
                    onClick = { videoPlayerViewModel.selectedAorVorS = "D" }
                )
            }
            item {
                SettingItem(
                    title = stringResource(R.string.ui_label_playlist),
                    icon = R.drawable.player_playlist,
                    onClick = { videoPlayerViewModel.selectedAorVorS = "L" }
                )
            }
            item {
                SettingItem(
                    title = stringResource(R.string.setting_video_finish_action),
                    icon = R.drawable.baseline_settings_24,
                    onClick = { videoPlayerViewModel.selectedAorVorS = "ACTION" }
                )
            }
            item {
                SettingItem(
                    title = if (videoPlayerViewModel.isCusSubtitleViewVis) 
                        stringResource(R.string.ui_label_hide_custom_subtitle) 
                        else stringResource(R.string.ui_label_show_custom_subtitle),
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
    onHideControls: () -> Unit,
    onVideoSelected: (VideoItem) -> Unit
) {
    AnimatedVisibility(
        videoPlayerViewModel.atpVisibility,
        enter = fadeIn(tween(180)) + slideInHorizontally(tween(200)) { it / 5 },
        exit = fadeOut(tween(140)) + slideOutHorizontally(tween(140)) { it / 5 },
        modifier = Modifier
            .width(360.dp)
            .fillMaxHeight()
            .align(AbsoluteAlignment.CenterRight)
            .onFocusChanged {
                videoPlayerViewModel.atpFocus = it.isFocused
                if (!it.isFocused && videoPlayerViewModel.atpVisibility) {
                    onHideControls()
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SettingsBackground)
                .handleDPadKeyEvents(
                    onRight = {},
                    onUp = {},
                    onDown = {}
                )
        ) {
        when (videoPlayerViewModel.selectedAorVorS) {
            "ROOT" -> RootSettingsPanel(
                videoPlayerViewModel = videoPlayerViewModel,
                mediaUri = mediaUri,
                useVlc = useVlc,
                isoTitles = isoTitles,
                playbackSpeed = playbackSpeed,
                currentAspectRatio = currentAspectRatio
            )

            "A" -> AudioTrackPanel(
                lists = audioTracks, onTrackSelected = { track ->
                    player.selectAudioTrack(track)
                }
            )

            "V" -> VideoTrackPanel(lists = videoTracks, onTrackSelected = { track ->
                player.selectVideoTrack(track)
            })

            "D" -> DanmakuPanel(
                danmakuPlayer = mDanmakuPlayer,
                videoPlayerViewModel = videoPlayerViewModel,
            )

            "ISO" -> IsoTitlePanel(
                lists = isoTitles,
                onTitleSelected = { title ->
                    player.selectIsoTitle(title.index)
                }
            )

            "SPEED" -> PlaybackSpeedPanel(
                currentSpeed = playbackSpeed,
                onSpeedSelected = { speed ->
                    player.setPlaybackSpeed(speed)
                },
                isPassthroughEnabled = enablePassthrough
            )

            "R" -> {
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

            "S" -> {
                SubtitleTrackPanel(
                    subtitleTracks = subtitleTracksFlow,
                    onTrackSelected = { track ->
                        player.selectSubtitleTrack(track)
                    },
                    onLoadExternalSubtitle = {
                        val lastDotIndex = mediaUri.lastIndexOf('.')
                        if (lastDotIndex > 0) {
                            val basePath = mediaUri.substring(0, lastDotIndex)
                            val extensions = listOf("ass", "srt", "ssa", "vtt")
                            val subList = extensions.map { ext ->
                                val rawSubtitleUrl = "$basePath.$ext"
                                val safeSubtitleUrl = Tools.encodeUrlForPlayer(rawSubtitleUrl)
                                safeSubtitleUrl to "[外部加载]$ext"
                            }
                            player.addExternalSubtitles(subList)
                        }
                    }
                )
            }

            "SUBTIME" -> {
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

            "L" -> {
                val playlist by VideoPlaylistRepository.playlist.collectAsState()
                val currentVideoIndex = playlist.indexOfFirst { it.uri == mediaUri }
                VideoListPanel(
                    selectedIndex = currentVideoIndex,
                    onVideoSelected = { videoItem, index ->
                        videoPlayerViewModel.atpVisibility = false
                        onVideoSelected(videoItem)
                    },
                    lists = playlist
                )
            }

            "ACTION" -> {
                VideoFinishActionPanel(settingsViewModel = settingsViewModel)
            }
        }
        BackHandler(true) {
            if (videoPlayerViewModel.selectedAorVorS != "ROOT") {
                videoPlayerViewModel.selectedAorVorS = "ROOT"
            } else {
                videoPlayerViewModel.atpVisibility = false
            }
        }
    }
}
}

