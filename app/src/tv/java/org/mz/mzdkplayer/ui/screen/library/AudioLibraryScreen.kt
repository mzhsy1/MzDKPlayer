package org.mz.mzdkplayer.ui.screen.library

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.AudioItem
import org.mz.mzdkplayer.data.repository.AudioPlaylistRepository
import org.mz.mzdkplayer.tool.Tools.toBase64
import org.mz.mzdkplayer.ui.theme.TvListItemPalette
import org.mz.mzdkplayer.viewmodel.AudioViewModel
import java.io.File
import java.util.Locale

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun AudioLibraryScreen(
    viewModel: AudioViewModel,
    homeNavController: NavController,
    mainNavController: NavHostController,
    contentModifier: Modifier = Modifier
) {
    val audioList by viewModel.allAudio.collectAsState()

    val textColor = TvListItemPalette.content
    val unknownSong = stringResource(R.string.ui_label_unknown_song)
    LibraryBrowser(
        tab = MediaLibraryTab.MUSIC,
        items = audioList,
        itemUri = { it.audioUri },
        artworkFor = { audio -> audio.localCoverPath?.takeIf { it.isNotBlank() }?.let(::File) },
        contentModifier = contentModifier,
        homeNavController = homeNavController,
        preview = { audio ->
            Text(
                text = audio.title.ifBlank { unknownSong },
                style = MaterialTheme.typography.displaySmall,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = audio.artist.ifBlank { stringResource(R.string.ui_label_unknown_artist) },
                style = MaterialTheme.typography.headlineSmall,
                color = textColor.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (audio.album.isNotBlank()) {
                Text(
                    text = audio.album,
                    style = MaterialTheme.typography.bodyLarge,
                    color = textColor.copy(alpha = 0.58f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    ) { index, modifier ->
        val track = audioList[index]
        LibraryListItem(
            index = index,
            title = track.title.ifBlank { unknownSong },
            subtitle = track.artist.takeIf { it.isNotBlank() }?.let { "- $it" },
            trailing = track.duration.takeIf { it > 0 }?.let(::formatMillis),
            modifier = modifier
        ) {
            val encodedUri = track.audioUri.toBase64()
            val encodedFn = track.fileName.toBase64()
            val encodedConn = track.connectionName.toBase64()
            val audioItems = audioList.map { AudioItem(it.audioUri, it.fileName, it.dataSourceType) }
            AudioPlaylistRepository.setPlaylist(audioItems)
            mainNavController.navigate("AudioPlayer/$encodedUri/${track.dataSourceType}/$encodedFn/$encodedConn/$index")
        }
    }
}

private fun formatMillis(millis: Long): String {
    val totalSeconds = millis / 1000
    return String.format(Locale.getDefault(), "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
}
