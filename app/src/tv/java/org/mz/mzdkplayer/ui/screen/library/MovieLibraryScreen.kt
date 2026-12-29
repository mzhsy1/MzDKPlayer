package org.mz.mzdkplayer.ui.screen.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import org.mz.mzdkplayer.ui.screen.common.MyFileDialog
import org.mz.mzdkplayer.ui.screen.common.showToast
import org.mz.mzdkplayer.ui.screen.common.TvDialog
import org.mz.mzdkplayer.viewmodel.MediaLibraryViewModel
import org.mz.mzdkplayer.viewmodel.SettingsViewModel
import org.mz.mzdkplayer.ui.theme.myListItemCoverColor
import org.mz.mzdkplayer.tool.Tools.toBase64

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MovieLibraryScreen(
    viewModel: MediaLibraryViewModel,
    navController: NavController,
    homeNavController: NavController,
    settingsViewModel: SettingsViewModel = viewModel(),
    contentModifier: Modifier = Modifier
) {
    val movies = viewModel.pagedMovies.collectAsLazyPagingItems()
    val movieVersions by viewModel.selectedMovieVersions.collectAsState()

    val settingsState by settingsViewModel.uiState.collectAsState()
    val context = LocalContext.current
    var selectedMovie by remember { mutableStateOf<MediaCacheEntity?>(null) }
    var editing by remember(settingsState.scrapingEnabled) { mutableStateOf<MediaCacheEntity?>(null) }
    var isLongClick by remember { mutableStateOf(false) }

    fun select(movie: MediaCacheEntity, longClick: Boolean) {
        selectedMovie = movie
        isLongClick = longClick
        viewModel.clearSelectedMovieVersions()
        viewModel.loadMovieVersions(movie)
    }

    fun clearSelection() {
        selectedMovie = null
        viewModel.clearSelectedMovieVersions()
    }

    fun openVersion(version: MediaCacheEntity) {
        clearSelection()
        val uri = version.videoUri.toBase64()
        val fileName = version.fileName.toBase64()
        val connectionName = version.connectionName.toBase64()
        val path = "$uri/${version.dataSourceType}/$fileName/$connectionName"
        if (settingsState.hideDetails) {
            navController.navigate("VideoPlayer/$path")
        } else {
            navController.navigate("MovieDetails/$path/${version.tmdbId}")
        }
    }

    VideoLibraryBrowser(
        tab = MediaLibraryTab.MOVIE,
        videos = movies,
        homeNavController = homeNavController,
        contentModifier = contentModifier,
        onLongClick = if (settingsState.scrapingEnabled) {
            { select(it, longClick = true) }
        } else null,
        onClick = { select(it, longClick = false) }
    )

    val movie = selectedMovie
    // 忽略切换影片前尚未完成的版本查询。
    if (movie != null && movieVersions.any { it.videoUri == movie.videoUri }) {
        when {
            isLongClick -> LaunchedEffect(movieVersions) {
                if (settingsState.scrapingEnabled) {
                    editing = movieVersions.singleOrNull()
                    if (editing == null) {
                        showToast(context, context.getString(R.string.ui_label_multiple_versions_detected))
                    }
                }
                clearSelection()
            }
            movieVersions.size == 1 -> LaunchedEffect(movieVersions) {
                openVersion(movieVersions.first())
            }
            else -> MovieVersionSelectionDialog(
                title = movie.title,
                versions = movieVersions,
                onDismiss = ::clearSelection,
                onVersionClick = ::openVersion,
                onLongClick = if (settingsState.scrapingEnabled) {
                    { editing = it }
                } else null
            )
        }
    }

    editing?.let { version ->
        MyFileDialog(
            onDismiss = { editing = null },
            fileName = version.fileName,
            onEditClick = {
                editing = null
                clearSelection()
                navController.navigate("EditTMDBInfoScreen/${version.videoUri.toBase64()}")
            },
            onCloseClick = { editing = null }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MovieVersionSelectionDialog(
    title: String,
    versions: List<MediaCacheEntity>,
    onDismiss: () -> Unit,
    onVersionClick: (MediaCacheEntity) -> Unit,
    onLongClick: ((MediaCacheEntity) -> Unit)?,
) {
    TvDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(max = 560.dp).height(380.dp)
    ) {
        Column(modifier = Modifier.padding(28.dp)) {
            Text(
                text = stringResource(R.string.ui_label_select_version_for_title, title),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = FontWeight.Bold
            )
            if (onLongClick != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.ui_label_tip_modify_tmdb_info),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalContentColor.current.copy(alpha = 0.75f)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (versions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.ui_label_loading))
                }
            } else {
                val listFocus = remember { FocusRequester() }
                LaunchedEffect(Unit) { listFocus.requestFocus() }
                LazyColumn(
                    modifier = Modifier.weight(1f).focusRequester(listFocus),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(versions) { version ->
                        ListItem(
                            selected = false,
                            onClick = { onVersionClick(version) },
                            onLongClick = onLongClick?.let { edit -> { edit(version) } },
                            modifier = Modifier.fillMaxWidth(),
                            colors = myListItemCoverColor(),
                            overlineContent = {
                                Text(
                                    text = "[${version.dataSourceType}] ${version.connectionName}",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            headlineContent = {
                                Text(
                                    text = version.fileName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}
