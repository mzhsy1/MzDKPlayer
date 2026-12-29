package org.mz.mzdkplayer.ui.screen.library

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.local.MediaCacheEntity
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.ui.theme.TvListItemPalette

/** 电影与剧集沿用各自的分页查询和点击操作，共用预览与列表。 */
@Composable
internal fun VideoLibraryBrowser(
    tab: MediaLibraryTab,
    videos: LazyPagingItems<MediaCacheEntity>,
    homeNavController: NavController,
    contentModifier: Modifier,
    onLongClick: ((MediaCacheEntity) -> Unit)? = null,
    onClick: (MediaCacheEntity) -> Unit
) {
    // 两个 Pager 均关闭了占位符。预览读取快照，行绑定时访问 videos[index] 触发预取。
    LibraryBrowser(
        tab = tab,
        items = videos.itemSnapshotList.items,
        itemUri = { it.videoUri },
        artworkFor = { video ->
            val backdrop = video.backdropPath?.takeIf { it.isNotBlank() }
            Tools.formatImageUrl(backdrop, "w780") ?: Tools.formatImageUrl(video.posterPath, "w500")
        },
        contentModifier = contentModifier,
        homeNavController = homeNavController,
        loading = videos.loadState.refresh is LoadState.Loading,
        preview = { VideoPreview(it, tab, showLongClickTip = onLongClick != null) }
    ) { rowIndex, modifier ->
        val item = videos[rowIndex] ?: return@LibraryBrowser
        LibraryListItem(
            index = rowIndex,
            title = item.title.ifBlank { item.fileName },
            subtitle = item.releaseDate?.take(4),
            trailing = if (tab == MediaLibraryTab.TV) item.seasonCount() ?: item.rating() else item.rating(),
            modifier = modifier,
            onLongClick = onLongClick?.let { action -> { action(item) } },
            onClick = { onClick(item) }
        )
    }
}

@Composable
private fun VideoPreview(video: MediaCacheEntity, tab: MediaLibraryTab, showLongClickTip: Boolean) {
    val color = TvListItemPalette.content
    Text(
        text = video.title.ifBlank { video.fileName },
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.SemiBold,
        color = color,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
    val metadata = listOfNotNull(
        video.releaseDate?.take(4),
        video.genres.take(2).joinToString("/") { it.name },
        if (tab == MediaLibraryTab.TV) video.seasonCount() else null,
        video.rating()
    ).filter { it.isNotBlank() }.joinToString(" · ")
    if (metadata.isNotEmpty()) {
        Text(
            text = metadata,
            style = MaterialTheme.typography.labelLarge,
            color = color.copy(alpha = 0.8f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
    if (video.overview.isNotBlank()) {
        Text(
            text = video.overview,
            style = MaterialTheme.typography.bodyMedium,
            color = color.copy(alpha = 0.74f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
    if (showLongClickTip) {
        Text(
            text = stringResource(R.string.ui_label_remote_control_tip),
            style = MaterialTheme.typography.labelMedium,
            color = color.copy(alpha = 0.54f),
            modifier = Modifier.padding(top = 16.dp)
        )
    }
}

@Composable
private fun MediaCacheEntity.rating(): String? = voteAverage.takeIf { it > 0 }?.let {
    String.format(LocalLocale.current.platformLocale, "%.1f ★", it)
}

@Composable
private fun MediaCacheEntity.seasonCount(): String? = numberOfSeasons?.takeIf { it > 0 }?.let {
    pluralStringResource(R.plurals.ui_label_season_count, it, it)
}
