package org.mz.mzdkplayer.ui.screen.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.ListItem
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.ui.common.MediaArtwork
import org.mz.mzdkplayer.ui.screen.common.MyFileDialog
import org.mz.mzdkplayer.ui.screen.common.TvDialog
import org.mz.mzdkplayer.viewmodel.MediaLibraryViewModel
import org.mz.mzdkplayer.viewmodel.SettingsViewModel
import org.mz.mzdkplayer.ui.theme.myListItemCoverColor
import org.mz.mzdkplayer.tool.Tools.toBase64

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvLibraryScreen(
    viewModel: MediaLibraryViewModel,
    navController: NavController,
    homeNavController: NavController,
    settingsViewModel: SettingsViewModel = viewModel(),
    contentModifier: Modifier = Modifier
) {
    val tvSeriesList = viewModel.pagedTVSeries.collectAsLazyPagingItems()
    val episodes by viewModel.selectedSeriesEpisodes.collectAsState()

    val settingsState by settingsViewModel.uiState.collectAsState()
    var selectedSeries by remember { mutableStateOf<MediaCacheEntity?>(null) }

    VideoLibraryBrowser(
        tab = MediaLibraryTab.TV,
        videos = tvSeriesList,
        homeNavController = homeNavController,
        contentModifier = contentModifier,
        onClick = { series ->
            viewModel.clearSelectedEpisodes()
            viewModel.loadEpisodes(series)
            selectedSeries = series
        }
    )

    selectedSeries?.let { series ->
        EpisodeSelectionDialog(
            title = series.title,
            episodes = episodes.takeIf { list -> list.any { it.videoUri == series.videoUri } }.orEmpty(),
            scrapingEnabled = settingsState.scrapingEnabled,
            navController = navController,
            onDismiss = {
                selectedSeries = null
                viewModel.clearSelectedEpisodes()
            },
            onEpisodeClick = { episode ->
                selectedSeries = null
                viewModel.clearSelectedEpisodes()
                val encodedUri = episode.videoUri.toBase64()
                val encodedFileName = episode.fileName.toBase64()
                val connectionName = episode.connectionName.toBase64()
                // 核心：这里将具体的 Uri 和 Season/Episode 传给详情页
                if (!settingsState.hideDetails) {
                    navController.navigate(
                        "TVSeriesDetails/$encodedUri/${episode.dataSourceType}/$encodedFileName/$connectionName/${episode.tmdbId}/${episode.seasonNumber}/${episode.episodeNumber}"
                    )
                } else {
                    navController.navigate("VideoPlayer/$encodedUri/${episode.dataSourceType}/$encodedFileName/$connectionName")
                }
            }
        )
    }
}

// 集数选择弹窗：左侧剧集海报 + 右侧剧集列表
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun EpisodeSelectionDialog(
    title: String,
    episodes: List<MediaCacheEntity>,
    scrapingEnabled: Boolean,
    onDismiss: () -> Unit,
    onEpisodeClick: (MediaCacheEntity) -> Unit,
    navController: NavController
) {
    // 状态：当前选中的、准备编辑的单集
    var selectedEpisodeForEdit by remember(scrapingEnabled) { mutableStateOf<MediaCacheEntity?>(null) }
    // usePlatformDefaultWidth = false：解除平台对 Dialog 宽度的限制，才能按屏幕比例铺开
    TvDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxWidth(0.8f).fillMaxHeight(0.82f),
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp)
        ) {
            // 左侧：剧集海报（有封面时才展示，避免空框）
            val poster = episodes.firstOrNull()?.posterPath
            if (!poster.isNullOrEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(2f / 3f)
                        .background(Color(0xFF252830), RoundedCornerShape(14.dp))
                ) {
                    MediaArtwork(
                        model = org.mz.mzdkplayer.tool.Tools.formatImageUrl(poster, "w500"),
                        crossfade = true,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(24.dp))
            }

            // 右侧：标题 + 提示 + 剧集列表
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.ui_label_select_episode_for_title, title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (scrapingEnabled) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.ui_label_tip_long_press_edit_tmdb_info),
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalContentColor.current.copy(alpha = 0.75f)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                if (episodes.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.ui_label_loading))
                    }
                } else {
                    // 等弹窗中的列表挂载后再请求焦点，避免窗口创建时丢失请求。
                    val listFocus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { listFocus.requestFocus() }
                    LazyColumn(
                        Modifier.weight(1f).focusRequester(listFocus),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(episodes) { episode ->
                            ListItem(
                                selected = false,
                                onClick = { onEpisodeClick(episode) },
                                onLongClick = if (scrapingEnabled) {
                                    { selectedEpisodeForEdit = episode }
                                } else null,
                                modifier = Modifier.fillMaxWidth(),
                                colors = myListItemCoverColor(),
                                // headlineContent: 显示季集序号
                                headlineContent = {
                                    // 1. 先准备好剧集名称后缀（如果有名字，就加上 " · 名字"）
                                    val episodeNameSuffix = if (!episode.episodeName.isNullOrEmpty()) {
                                        " · ${episode.episodeName}"
                                    } else {
                                        ""
                                    }
                                    // 2. 使用 stringResource 填充
                                    Text(
                                        text = stringResource(
                                            R.string.ui_label_episode_format,
                                            episode.seasonNumber,
                                            episode.episodeNumber,
                                            episodeNameSuffix
                                        ),
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                // overlineContent: 显示数据源与文件名
                                overlineContent = {
                                    Text(
                                        "${episode.dataSourceType} · ${episode.fileName}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
    // --- 长按后的二级弹窗 ---
    if (selectedEpisodeForEdit != null) {
        MyFileDialog(
            onDismiss = { selectedEpisodeForEdit = null },
            fileName = selectedEpisodeForEdit?.fileName,
            onEditClick = {
                val episode = selectedEpisodeForEdit
                if (episode != null) {
                    val encodedUri = episode.videoUri.toBase64()
                    // 跳转到修改页面
                    navController.navigate("EditTMDBInfoScreen/$encodedUri")
                }
                selectedEpisodeForEdit = null // 关闭菜单
                onDismiss() // 如果需要，跳转后可以关闭剧集选择弹窗
            },
            onCloseClick = { selectedEpisodeForEdit = null }
        )
    }
}
