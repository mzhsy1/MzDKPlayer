package org.mz.mzdkplayer.ui.screen.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.TVEpisode
import org.mz.mzdkplayer.data.model.TVSeriesDetails
import org.mz.mzdkplayer.data.repository.Resource
import org.mz.mzdkplayer.di.RepositoryProvider
import org.mz.mzdkplayer.di.viewModelWithFactory
import org.mz.mzdkplayer.tool.Tools.formatImageUrl
import org.mz.mzdkplayer.tool.Tools.fromBase64
import org.mz.mzdkplayer.tool.Tools.getCountryName
import org.mz.mzdkplayer.ui.screen.common.DetailError
import org.mz.mzdkplayer.ui.screen.common.DetailInfoLabel
import org.mz.mzdkplayer.ui.screen.common.DetailInfoRow
import org.mz.mzdkplayer.ui.screen.common.DetailLoading
import org.mz.mzdkplayer.ui.screen.common.DetailPanel
import org.mz.mzdkplayer.ui.screen.common.DetailPanelTitle
import org.mz.mzdkplayer.ui.screen.common.FileInformationSection
import org.mz.mzdkplayer.ui.screen.common.FullDescriptionDialog
import org.mz.mzdkplayer.ui.screen.common.LocalizedStatusText
import org.mz.mzdkplayer.ui.screen.common.MediaDetails
import org.mz.mzdkplayer.viewmodel.MovieViewModel

@Composable
fun TVSeriesDetailsScreen(
    videoUri: String,
    dataSourceType: String,
    fileName: String,
    connectionName: String,
    seriesId: Int,
    currentSeason: Int,
    currentEpisode: Int,
    navController: NavHostController,
    movieViewModel: MovieViewModel = viewModelWithFactory {
        RepositoryProvider.createMovieViewModel()
    }
) {
    val tvSeriesDetails by movieViewModel.tvSeriesResults.collectAsState()
    val tvEpisodeDetails by movieViewModel.tvEpisodeResults.collectAsState()

    // 仅在展示或查询时解码，播放路由沿用传入的编码参数。
    val decodedUri = remember(videoUri) { videoUri.fromBase64() }
    val decodedFileName = remember(fileName) { fileName.fromBase64() }
    val decodedConnectionName = remember(connectionName) { connectionName.fromBase64() }

    LaunchedEffect(seriesId, currentSeason, currentEpisode) {
        if (seriesId > 0 && currentSeason > 0 && currentEpisode > 0) {
            movieViewModel.getTVDetailsWithCache(
                seriesId = seriesId,
                season = currentSeason,
                episode = currentEpisode,
                videoUri = decodedUri,
                dataSourceType,
                decodedFileName,
                decodedConnectionName
            )
        }
    }

    val play = {
        navController.navigate("VideoPlayer/$videoUri/$dataSourceType/$fileName/$connectionName")
    }
    when (val result = tvSeriesDetails) {
        is Resource.Loading -> DetailLoading(
            message = stringResource(R.string.ui_label_loading_tv_series_info),
            onPlayClick = play
        )
        is Resource.Error -> DetailError(
            message = stringResource(R.string.ui_label_tv_series_loading_failed, result.message),
            onPlayClick = play
        )
        is Resource.Success -> {
            val series = result.data
            val name = series.name?.takeIf { it.isNotBlank() }
                ?: series.originalName?.takeIf { it.isNotBlank() }
                ?: decodedFileName
            val episode = tvEpisodeDetails
            val still = (episode as? Resource.Success)?.data?.stillPath
            val hasEpisode = currentSeason > 0 && currentEpisode > 0
            MediaDetails(
                backdropPath = still?.takeIf { it.isNotEmpty() } ?: series.backdropPath,
                title = if (hasEpisode) "$name S$currentSeason·E$currentEpisode" else name,
                rating = series.voteAverage,
                year = series.firstAirDate?.take(4),
                genres = series.genreList.take(2).joinToString(" • ") { it.name },
                overview = series.overview.orEmpty(),
                playLabel = if (hasEpisode) {
                    stringResource(R.string.ui_label_play_season_episode, currentSeason, currentEpisode)
                } else {
                    stringResource(R.string.ui_label_play_now)
                },
                onPlayClick = play
            ) {
                if (hasEpisode && episode !is Resource.Error) {
                    DetailPanelTitle(
                        text = stringResource(R.string.ui_label_current_playback_info),
                        style = MaterialTheme.typography.headlineSmall,
                        barHeight = 26.dp
                    )
                    Spacer(Modifier.height(24.dp))
                    if (episode is Resource.Success) {
                        CurrentEpisodeInfoSection(currentSeason, currentEpisode, episode.data)
                    } else {
                        Text(
                            stringResource(R.string.ui_label_loading_episode_details),
                            color = Color.Gray
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                }
                SeriesAdditionalInfoSection(series)
                Spacer(Modifier.height(24.dp))
                FileInformationSection(decodedFileName, dataSourceType, decodedConnectionName)
            }
        }
    }
}

// 剧集附加信息部分
@Composable
private fun SeriesAdditionalInfoSection(tvSeries: TVSeriesDetails) {
    DetailPanel {
        DetailPanelTitle(text = stringResource(R.string.ui_label_tv_series_details))
        Spacer(modifier = Modifier.height(20.dp))

        // 完整季数/集数
        DetailInfoRow(
            label = stringResource(R.string.ui_label_seasons_episodes),
            value = stringResource(
                id = R.string.ui_label_seasons_episodes_summary,
                tvSeries.numberOfSeasons ?: 0,
                tvSeries.numberOfEpisodes ?: 0
            ),
            labelWidth = 100.dp
        )
        Spacer(modifier = Modifier.height(12.dp))

        // 完整类型列表
        val genres = tvSeries.genreList.joinToString(" • ") { it.name }
        if (genres.isNotEmpty()) {
            DetailInfoRow(
                label = stringResource(R.string.ui_label_genre),
                value = genres,
                labelWidth = 100.dp
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // 制作国家
        val countries = tvSeries.originCountry.joinToString(", ") { getCountryName(it) }
        if (countries.isNotEmpty()) {
            DetailInfoRow(
                label = stringResource(R.string.ui_label_countries_of_origin),
                value = countries,
                labelWidth = 100.dp
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // 状态
        Row(verticalAlignment = Alignment.CenterVertically) {
            DetailInfoLabel(text = stringResource(R.string.ui_label_status), width = 100.dp)
            LocalizedStatusText(tvSeries.status)
        }
    }
}

@Composable
private fun CurrentEpisodeInfoSection(
    season: Int,
    episode: Int,
    details: TVEpisode
) {
    var showSummary by remember(details) { mutableStateOf(false) }
    val hasSummary = details.overview.isNotBlank()

    DetailPanel(onClick = if (hasSummary) ({ showSummary = true }) else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 正在播放：绿色圆点 + 文案
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF12EA89))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.ui_label_playing_now),
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF12EA89),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF12EA89).copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "S${season} E${episode}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF12EA89),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            // 单集缩略图
            Box(
                modifier = Modifier
                    .width(220.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
            ) {
                if (!details.stillPath.isNullOrEmpty()) {
                    AsyncImage(
                        model = formatImageUrl(details.stillPath, "w500"),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.ui_label_no_image), color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Spacer(modifier = Modifier.width(24.dp))

            // 单集文字信息
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = details.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))

                // 1. 获取基础日期文案
                val airDateText = stringResource(R.string.ui_label_air_date, details.airDate.ifBlank { "N/A" })

                // 2. 根据条件获取运行时文案（如果 runtime 为空则为空字符串）
                // 跨 module 的 public 属性不能 smart cast，先取本地变量
                val runtime = details.runtime
                val runtimeSuffix = if (runtime != null && runtime > 0) {
                    stringResource(R.string.ui_label_runtime_suffix, runtime)
                } else {
                    ""
                }

                // 3. 在 Text 中显示
                Text(
                    text = "$airDateText$runtimeSuffix",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.65f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(
                        if (hasSummary) R.string.ui_label_show_episode_summary_spoiler
                        else R.string.ui_label_no_episode_summary_available
                    ),
                    color = Color.White.copy(alpha = if (hasSummary) 0.7f else 0.4f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }

    // 保留单集卡片作为焦点目标，关闭剧透简介后仍能继续上下导航。
    if (showSummary) {
        FullDescriptionDialog(details.name, details.overview) { showSummary = false }
    }
}
