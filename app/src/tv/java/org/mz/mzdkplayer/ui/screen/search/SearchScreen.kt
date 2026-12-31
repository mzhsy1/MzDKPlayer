package org.mz.mzdkplayer.ui.screen.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.di.RepositoryProvider.createSearchViewModel
import org.mz.mzdkplayer.di.viewModelWithFactory
import org.mz.mzdkplayer.tool.Tools.toBase64
import org.mz.mzdkplayer.ui.screen.common.EmptyStateView
import org.mz.mzdkplayer.ui.screen.common.MediaCard
import org.mz.mzdkplayer.ui.screen.common.MyIconButton
import org.mz.mzdkplayer.ui.screen.common.TvSearchField
import org.mz.mzdkplayer.ui.screen.common.TwoArcLoading
import org.mz.mzdkplayer.ui.screen.library.EpisodeSelectionDialog
import org.mz.mzdkplayer.viewmodel.SearchViewModel

@Composable
fun SearchScreen(
    navController: NavController, // 需要传入 NavController 进行跳转
    scrapingEnabled: Boolean,
    // 主页搜索框带过来的初始关键词（已解码）；为空表示直接进入搜索页
    initialQuery: String = "",
    viewModel: SearchViewModel =  viewModelWithFactory {
        createSearchViewModel()
    }
) {
    val searchField = rememberTextFieldState(initialQuery.ifBlank { viewModel.searchQuery.value })
    val hasInput by remember(searchField) { computedStateOf { searchField.text.isNotEmpty() } }
    val hasQuery by remember(searchField) { computedStateOf { searchField.text.isNotBlank() } }
    val pagedItems = viewModel.searchResults.collectAsLazyPagingItems()

    // 初始关键词、后续输入和清空均从同一个输入框状态进入原有的防抖搜索。
    LaunchedEffect(searchField, viewModel) {
        snapshotFlow { searchField.text.toString() }.collect(viewModel::onSearchQueryChanged)
    }

    // --- TV 弹窗状态管理 ---
    val episodes by viewModel.selectedSeriesEpisodes.collectAsState()
    var showEpisodeDialog by remember { mutableStateOf(false) }
    var selectedSeriesName by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        searchFocusRequester.requestFocus()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 48.dp, top = 24.dp, end = 48.dp)
    ) {
        // --- 顶部搜索栏 (保持不变) ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvSearchField(
                state = searchField,
                placeholder = stringResource(R.string.ui_label_search_movies_shows),
                modifier = Modifier.weight(1f).focusRequester(searchFocusRequester),
            )
            Spacer(modifier = Modifier.width(16.dp))
            MyIconButton(
                text = if (hasInput) stringResource(R.string.ui_label_clear) else stringResource(R.string.ui_label_search),
                icon = R.drawable.baseline_search_24,
                onClick = {
                    searchField.clearText()
                    searchFocusRequester.requestFocus()
                }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- 结果展示区域 ---
        val refreshState = pagedItems.loadState.refresh
        when {
            // 加载中：在空态位置放转圈，避免「按了搜索没反应」的错觉
            pagedItems.itemCount == 0 && hasQuery && refreshState is LoadState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    TwoArcLoading(modifier = Modifier.size(64.dp))
                }
            }
            // 无结果：统一空态组件（图标底 + 标题 + 提示），不再是一行灰字
            pagedItems.itemCount == 0 && hasQuery && refreshState is LoadState.NotLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyStateView(
                        iconRes = R.drawable.searchoff,
                        title = stringResource(R.string.ui_label_no_results_found),
                        description = stringResource(R.string.ui_label_search_empty_hint),
                        accent = Color(0xFF90A4AE)
                    )
                }
            }
            else -> {
            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    count = pagedItems.itemCount,
                    key = pagedItems.itemKey { it.videoUri },
                    contentType = { "media" }
                ) { index ->
                    val media = pagedItems[index]
                    if (media != null) {
                        // 提取年份逻辑
                        val releaseDate = media.releaseDate
                        val episodeAirDate = media.episodeAirDate
                        val year = when {
                            !releaseDate.isNullOrEmpty() -> releaseDate.take(4)
                            !episodeAirDate.isNullOrEmpty() -> episodeAirDate.take(4)
                            else -> ""
                        }

                        MediaCard(
                            title = media.title,
                            posterPath = media.posterPath,
                            year = year,
                            onClick = {
                                // === 核心逻辑修改：区分 TV 和 电影 ===
                                if (media.mediaType == "tv") {
                                    // 1. 如果是电视剧，设置名称，加载集数，显示弹窗
                                    selectedSeriesName = media.title
                                    viewModel.loadEpisodes(media)
                                    showEpisodeDialog = true
                                } else {
                                    // 2. 如果是电影，直接跳转到详情页或播放页
                                    // 这里沿用你的 URI 编码逻辑，但针对电影结构可能略有不同
                                    // 假设电影也跳一样的详情页，或者你有单独的 MovieDetails
                                    val encodedUri = media.videoUri.toBase64()
                                    val encodedFileName = media.fileName.toBase64()
                                    val connectionName = media.connectionName.toBase64()

                                    // 注意：电影没有 Season/Episode，传 0 或其他默认值
                                    navController.navigate(
                                        "MovieDetails/$encodedUri/${media.dataSourceType}/$encodedFileName/$connectionName/${media.tmdbId}"
                                    )
                                }
                            },
                            onLongClick = {}
                        )
                    }
                }
            }
            }
        }
    }

    // --- 整合 TV 集数选择弹窗 ---
    if (showEpisodeDialog) {
        // 直接复用你现有的 EpisodeSelectionDialog 组件
        EpisodeSelectionDialog(
            title = selectedSeriesName,
            episodes = episodes,
            scrapingEnabled = scrapingEnabled,
            onDismiss = {
                showEpisodeDialog = false
                viewModel.clearSelectedEpisodes()
            },
            onEpisodeClick = { episode ->
                showEpisodeDialog = false
                viewModel.clearSelectedEpisodes() // 跳转前清理

                // 执行跳转逻辑 (与 TvLibraryScreen 一致)
                            val encodedUri = episode.videoUri.toBase64()
                val encodedFileName = episode.fileName.toBase64()
                val connectionName = episode.connectionName.toBase64()

                navController.navigate(
                    "TVSeriesDetails/$encodedUri/${episode.dataSourceType}/$encodedFileName/$connectionName/${episode.tmdbId}/${episode.seasonNumber}/${episode.episodeNumber}"
                )
            },
            navController = navController
        )
    }
}
