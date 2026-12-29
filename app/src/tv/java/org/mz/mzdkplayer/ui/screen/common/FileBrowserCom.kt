package org.mz.mzdkplayer.ui.screen.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.common.MzToastManager
import org.mz.mzdkplayer.data.repository.Resource
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.ui.common.MediaArtwork
import org.mz.mzdkplayer.ui.common.VideoBigIcon
import org.mz.mzdkplayer.tool.Tools.formatFileSize
import org.mz.mzdkplayer.ui.common.RemoteMedia
import org.mz.mzdkplayer.ui.common.rememberRemoteMediaImageLoader
import org.mz.mzdkplayer.viewmodel.MovieViewModel
import org.mz.mzdkplayer.viewmodel.SettingsUiState

@Composable
fun FileSize(isDirectory: Boolean = true,fileSize: Long = 1L){

    if (!isDirectory) {
        Box(
            modifier = Modifier.widthIn(min = 72.dp), // 设置最小宽度，确保单位对齐
            contentAlignment = Alignment.CenterEnd    // 文字靠右对齐
        )
        {
            Text(
                text = formatFileSize(fileSize),
                maxLines = 1,
                style = TextStyle(
                    fontSize = 12.sp,
                    textAlign = TextAlign.End,
                    color = Color(0xFF9A96A6)
                )
            )
        }
    } else {
        // 目录项右侧只给一个淡箭头，和文件的体量文字区分开
        Icon(
            painter = painterResource(R.drawable.arrowright24dp),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = Color(0xFF6E6A78)
        )
    }
}

@Composable
fun FileName(fileName: String=""){
    Text(
        fileName,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium
    )
}
@Composable
fun MediaInfoLoading(){
    Box(
        modifier = Modifier
            .widthIn(200.dp)
            .fillMaxHeight(0.6f)
            .background(Color(0xFF1A1A21))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.06f),
                shape = RoundedCornerShape(20.dp)
            )
            .clip(RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            stringResource(R.string.ui_label_loading_in_progress),
            color = Color(0xFF918D9C),
            fontSize = 13.sp
        )
    }
}
@Composable
fun MediaTitle(title: String?){
    Text(
        title?: stringResource(R.string.ui_label_unknown_title),
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )

}
@Composable
fun MediaReleaseDate(releaseDate: String?){
    Text(
        text = releaseDate?.takeIf { it.length >= 4 }?.take(4) ?: "N/A",
        color = Color(0xFF9A96A6),
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}

@Composable
fun MediaFocusedFileName(focusedFileName: String?){
    Text(
        focusedFileName?:stringResource(R.string.ui_label_unknown_filename),
        color = Color(0xFFF4F1EA),
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}
@Composable
fun FileIcon(isDirectory: Boolean = true,fileExtension: String="mp4"){
    Icon(
        painter = when {
            isDirectory -> painterResource(R.drawable.baseline_folder_24)
            Tools.containsVideoFormat(fileExtension) -> painterResource(R.drawable.moviefileicon)
            Tools.containsAudioFormat(fileExtension) -> painterResource(R.drawable.baseline_music_note_24)
            Tools.containsImageFileExtension(fileExtension) -> painterResource(R.drawable.image24dp)
            else -> painterResource(R.drawable.baseline_insert_drive_file_24)
        },
        contentDescription = null,
    )
}

@Composable
fun CirCleIconButton(
    modifier: Modifier = Modifier,
    icon: Painter,
    tooltip: String = "",
    contentDescription: String? = null,
    onClick: () -> Unit = {}
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    // 1. 外层 Box 仅作为容器，不包裹 Popup 逻辑
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // 2. 这里的 Surface 必须强制固定 size
        Surface(
            modifier = Modifier.size(36.dp), // 显式声明 36dp，防止被拉伸成条状
            onClick = onClick,
            interactionSource = interactionSource,
            shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = Color.DarkGray,
                contentColor = Color.White,
                focusedContainerColor = Color.White,
                focusedContentColor = Color.Black
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
        ) {
            Icon(
                painter = icon,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                contentDescription = contentDescription,
            )
        }

        // 3. Popup 逻辑独立出来
        if (isFocused && tooltip.isNotEmpty()) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = androidx.compose.ui.unit.IntOffset(0, -70)
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            color = Color(0xFF2D2D2D).copy(alpha = 0.9f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = tooltip,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/** 先检查总开关和数据源，再允许列出子目录。关闭总开关时，目录遍历和入库都要停止。 */
@Composable
internal fun VideoScanButton(
    movieViewModel: MovieViewModel,
    settings: SettingsUiState,
    sourceEnabled: Boolean,
    dataSourceType: String,
    connectionName: String,
    collectVideos: suspend (depth: Int) -> List<Pair<String, String>>,
) {
    if (!settings.scrapingEnabled) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preparing by remember { mutableStateOf(false) }
    val progress by movieViewModel.scan.collectAsState()
    val label = when {
        preparing -> stringResource(R.string.ui_label_preparing_video_scan)
        progress.scanning -> "${stringResource(R.string.ui_label_getting_info)} ${progress.completed}/${progress.total}"
        else -> stringResource(R.string.ui_label_bulk_add_to_video_library)
    }
    CirCleIconButton(
        icon = painterResource(R.drawable.videoadd24dp),
        tooltip = label,
        contentDescription = label,
        onClick = {
            if (!sourceEnabled) {
                MzToastManager.show(context.getString(R.string.ui_label_scraping_not_enabled))
            } else if (!preparing && !progress.scanning) {
                movieViewModel.launchVideoScan(scope) {
                    preparing = true
                    try {
                        val videos = collectVideos(settings.recursiveScanLevel)
                        ensureActive()
                        if (videos.isEmpty()) {
                            MzToastManager.show(context.getString(R.string.ui_label_no_video_files_in_directory))
                        } else if (movieViewModel.batchScrapeVideoInfo(videos, dataSourceType, connectionName)) {
                            MzToastManager.show(context.getString(R.string.ui_label_start_background_info_retrieval))
                        }
                    } finally {
                        preparing = false
                    }
                }
            }
        },
    )
}

internal data class BrowserFileFocus(val name: String, val uri: String, val isDirectory: Boolean)

@Composable
internal fun MediaPreviewSection(
    focus: State<BrowserFileFocus?>,
    movieViewModel: MovieViewModel,
    autoScrape: Boolean,
    dataSourceType: String,
    connectionName: String,
    modifier: Modifier = Modifier,
) {
    val focusedFile = focus.value
    val preview by movieViewModel.focusedMovie.collectAsState()
    LaunchedEffect(focusedFile, autoScrape, movieViewModel, dataSourceType, connectionName) {
        movieViewModel.clearFocusedMovie()
        if (focusedFile == null || focusedFile.isDirectory ||
            !Tools.containsVideoFormat(Tools.extractFileExtension(focusedFile.name))
        ) {
            return@LaunchedEffect
        }
        // 连按方向键时只查询停留的文件，文件名仍随焦点立即更新。
        delay(120)
        movieViewModel.observeFocusedMovie(
            focusedFile.name, focusedFile.uri, dataSourceType, connectionName, autoScrape,
        )
    }

    val name = focusedFile?.name
    val isDirectory = focusedFile?.isDirectory == true
    val extension = Tools.extractFileExtension(name.orEmpty())
    val imageUri = focusedFile?.uri?.takeIf {
        !isDirectory && it.isNotBlank() && Tools.containsImageFileExtension(extension)
    }
    val result = preview?.takeIf { it.uri == focusedFile?.uri }?.result
    val movie = (result as? Resource.Success)?.data

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = 16.dp, start = 8.dp, end = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            when {
                imageUri != null -> ImagePreview(imageUri, name, dataSourceType)
                movie?.posterPath != null -> MediaArtwork(
                    model = Tools.formatImageUrl(movie.posterPath, "w500"),
                    contentDescription = movie.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                result is Resource.Loading -> MediaInfoLoading()
                else -> VideoBigIcon(isDirectory, name, Modifier.fillMaxWidth().height(200.dp))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (movie != null) {
                MediaTitle(movie.title)
                Spacer(modifier = Modifier.height(6.dp))
                MediaReleaseDate(movie.releaseDate)
            } else {
                MediaFocusedFileName(name)
                if (!isDirectory && extension.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = extension.uppercase(),
                        color = Color(0xFF8C88A0),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ImagePreview(uri: String, fileName: String?, dataSourceType: String = "LOCAL") {
    val context = LocalContext.current
    // 必须使用带 RemoteMediaFetcher 的 ImageLoader，否则 SMB/FTP/NFS/WEBDAV 等
    // 自定义 scheme 的 URI 无法被 Coil 解析，预览会一直空白
    val imageLoader = rememberRemoteMediaImageLoader()

    val request = remember(context, uri, dataSourceType) {
        ImageRequest.Builder(context)
            .data(RemoteMedia(uri, dataSourceType))
            .crossfade(true)
            .build()
    }
    AsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = fileName,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .clip(RoundedCornerShape(14.dp))
    )
}
