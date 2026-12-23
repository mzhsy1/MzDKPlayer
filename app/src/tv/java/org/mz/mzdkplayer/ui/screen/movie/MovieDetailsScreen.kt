package org.mz.mzdkplayer.ui.screen.movie

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.MovieDetails
import org.mz.mzdkplayer.data.repository.Resource
import org.mz.mzdkplayer.di.RepositoryProvider
import org.mz.mzdkplayer.di.viewModelWithFactory
import org.mz.mzdkplayer.tool.Tools.formatImageUrl
import org.mz.mzdkplayer.tool.Tools.fromBase64
import org.mz.mzdkplayer.tool.Tools.getCountryName
import org.mz.mzdkplayer.ui.screen.common.DetailChip
import org.mz.mzdkplayer.ui.screen.common.DetailError
import org.mz.mzdkplayer.ui.screen.common.DetailInfoLabel
import org.mz.mzdkplayer.ui.screen.common.DetailInfoRow
import org.mz.mzdkplayer.ui.screen.common.DetailLoading
import org.mz.mzdkplayer.ui.screen.common.DetailMetaRow
import org.mz.mzdkplayer.ui.screen.common.DetailPanel
import org.mz.mzdkplayer.ui.screen.common.DetailPanelTitle
import org.mz.mzdkplayer.ui.screen.common.DetailRatingBadge
import org.mz.mzdkplayer.ui.screen.common.FileInformationSection
import org.mz.mzdkplayer.ui.screen.common.LocalizedStatusText
import org.mz.mzdkplayer.ui.screen.common.MediaDetails
import org.mz.mzdkplayer.viewmodel.MovieViewModel

@Composable
fun MovieDetailsScreen(
    videoUri: String,
    dataSourceType: String,
    fileName: String,
    connectionName: String,
    movieId: Int,
    navController: NavHostController,
    movieViewModel: MovieViewModel = viewModelWithFactory {
        RepositoryProvider.createMovieViewModel()
    }
) {
    val movieDetails by movieViewModel.movieDeResults.collectAsState()

    // 仅在展示或查询时解码，播放路由沿用传入的编码参数。
    val decodedUri = remember(videoUri) { videoUri.fromBase64() }
    val decodedFileName = remember(fileName) { fileName.fromBase64() }
    val decodedConnectionName = remember(connectionName) { connectionName.fromBase64() }

    LaunchedEffect(movieId) {
        if (movieId > 0) {
            movieViewModel.getMovieDetailsWithCache(
                movieId, decodedUri, dataSourceType, decodedFileName, decodedConnectionName
            )
        }
    }

    val play = {
        navController.navigate("VideoPlayer/$videoUri/$dataSourceType/$fileName/$connectionName")
    }
    when (val result = movieDetails) {
        is Resource.Loading -> DetailLoading(
            message = stringResource(R.string.ui_label_loading_movie_details),
            onPlayClick = play
        )
        is Resource.Error -> DetailError(
            message = stringResource(R.string.ui_label_loading_failed),
            onPlayClick = play
        )
        is Resource.Success -> {
            val movie = result.data
            MediaDetails(
                backdropPath = movie.backdropPath,
                title = movie.title ?: stringResource(R.string.ui_label_unknown_movie),
                originalTitle = movie.originalTitle,
                rating = movie.voteAverage,
                year = movie.releaseDate?.take(4),
                genres = movie.genreList.take(2).joinToString(" • ") { it.name },
                overview = movie.overview,
                playLabel = stringResource(R.string.ui_label_play_now),
                onPlayClick = play
            ) {
                MoviePosterSection(movie)
                Spacer(Modifier.height(32.dp))
                MovieAdditionalInfoSection(movie)
                Spacer(Modifier.height(24.dp))
                FileInformationSection(decodedFileName, dataSourceType, decodedConnectionName)
            }
        }
    }
}

// 电影海报卡片
@Composable
private fun MoviePosterSection(movie: MovieDetails) {
    DetailPanel(contentPadding = PaddingValues(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 海报图
            Box(
                modifier = Modifier
                    .width(170.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black)
            ) {
                if (!movie.posterPath.isNullOrEmpty()) {
                    AsyncImage(
                        model = formatImageUrl(movie.posterPath, "w500"),
                        contentDescription = movie.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.ui_label_no_poster),
                            color = Color.Gray,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(28.dp))

            // 右侧信息
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = movie.title ?: stringResource(R.string.ui_label_unknown_movie),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val originalTitle = movie.originalTitle
                if (!originalTitle.isNullOrEmpty() && originalTitle != movie.title) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = originalTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.55f),
                        fontStyle = FontStyle.Italic,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 评分 / 年份
                val ratingText =
                    "TMDB " + String.format(
                        LocalLocale.current.platformLocale,
                        "%.1f",
                        movie.voteAverage
                    )
                DetailMetaRow {
                    DetailRatingBadge(text = ratingText)

                    val year = movie.releaseDate?.take(4)
                    if (!year.isNullOrEmpty()) {
                        Text(
                            text = year,
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // 类型标签
                if (movie.genreList.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        movie.genreList.take(4).forEach { genre ->
                            DetailChip(text = genre.name)
                        }
                    }
                }
            }
        }
    }
}

// 电影附加信息部分
@Composable
private fun MovieAdditionalInfoSection(movie: MovieDetails) {
    DetailPanel {
        DetailPanelTitle(text = stringResource(R.string.ui_label_movie_details))
        Spacer(modifier = Modifier.height(20.dp))

        // 完整类型列表
        val genres = movie.genreList.joinToString(" • ") { it.name }
        if (genres.isNotEmpty()) {
            DetailInfoRow(label = stringResource(R.string.ui_label_genre), value = genres)
            Spacer(modifier = Modifier.height(12.dp))
        }

        // 制作国家
        val countries = movie.originCountry.joinToString(", ") { getCountryName(it) }
        if (countries.isNotEmpty()) {
            DetailInfoRow(
                label = stringResource(R.string.ui_label_countries_of_origin),
                value = countries
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // 状态
        Row(verticalAlignment = Alignment.CenterVertically) {
            DetailInfoLabel(text = stringResource(R.string.ui_label_status))
            LocalizedStatusText(movie.status)
        }

        // 上映日期
        val releaseDate = movie.releaseDate
        if (!releaseDate.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            DetailInfoRow(
                label = stringResource(R.string.ui_label_release_date),
                value = releaseDate
            )
        }
    }
}
