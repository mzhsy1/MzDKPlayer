package org.mz.mzdkplayer.ui.screen.localfile

import org.mz.mzdkplayer.ui.screen.common.NoSearchResult
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import org.mz.mzdkplayer.tool.Tools.toBase64
import androidx.navigation.NavHostController
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.MzDkPlayerApplication
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.repository.AudioPlaylistRepository
import org.mz.mzdkplayer.data.repository.VideoPlaylistRepository
import org.mz.mzdkplayer.data.model.AudioItem
import org.mz.mzdkplayer.data.model.VideoItem
import org.mz.mzdkplayer.data.model.LocalFileLoadStatus
import org.mz.mzdkplayer.di.RepositoryProvider
import org.mz.mzdkplayer.tool.metadata.MediaInfoExtractorFormFileName
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.logic.FileSortLogic
import org.mz.mzdkplayer.ui.common.VideoBigIcon
import org.mz.mzdkplayer.di.viewModelWithFactory
import org.mz.mzdkplayer.ui.screen.common.CirCleIconButton
import org.mz.mzdkplayer.ui.screen.common.FileEmptyScreen
import org.mz.mzdkplayer.ui.screen.common.FileIcon
import org.mz.mzdkplayer.ui.screen.common.FileSortEntry
import org.mz.mzdkplayer.ui.screen.common.FileName
import org.mz.mzdkplayer.ui.screen.common.FileSize
import org.mz.mzdkplayer.ui.screen.common.LoadingScreen
import org.mz.mzdkplayer.ui.screen.common.MediaFocusedFileName
import org.mz.mzdkplayer.ui.screen.common.MediaInfoLoading
import org.mz.mzdkplayer.ui.screen.common.BrowserFileFocus
import org.mz.mzdkplayer.ui.screen.common.MediaPreviewSection
import org.mz.mzdkplayer.ui.screen.common.rememberSortedBrowserFiles
import org.mz.mzdkplayer.ui.screen.common.MediaReleaseDate
import org.mz.mzdkplayer.ui.screen.common.MediaTitle
import org.mz.mzdkplayer.ui.screen.common.VAErrorScreen
import org.mz.mzdkplayer.ui.screen.common.showToast


import org.mz.mzdkplayer.ui.theme.MyFileListItemColor

import org.mz.mzdkplayer.ui.screen.common.TvTextField
import org.mz.mzdkplayer.viewmodel.AudioViewModel
import org.mz.mzdkplayer.viewmodel.MovieViewModel
import org.mz.mzdkplayer.viewmodel.SettingsViewModel
import java.io.File
import java.io.IOException
import java.net.URLDecoder
import java.net.URLEncoder

@OptIn(UnstableApi::class)
@Composable
fun LocalFileListScreen(path: String?, navController: NavHostController, settingsViewModel: SettingsViewModel = viewModel()) {
    val context = LocalContext.current
    var files by remember(path) { mutableStateOf(emptyList<LocalBrowserFile>()) }
    var status by remember(path) { mutableStateOf<LocalFileLoadStatus>(LocalFileLoadStatus.LoadingFile) }
    val focusedFile = remember(path) { mutableStateOf<BrowserFileFocus?>(null) }
    var seaText by remember { mutableStateOf("") }
    val coroutineScope = rememberCoroutineScope()
    val movieViewModel: MovieViewModel = viewModelWithFactory {
        RepositoryProvider.createMovieViewModel()
    }// 新增：获取MovieViewModel
    // 新增：电影信息状态
    val settingsState by settingsViewModel.uiState.collectAsState()

    // 排序：设置里存一条，六个协议页面共用；先过滤再排序
    val sortOption = remember(settingsState.fileBrowserSort) {
        FileSortLogic.decode(settingsState.fileBrowserSort)
    }
    val sortedFiles = rememberSortedBrowserFiles(
        files = files,
        option = sortOption,
        query = seaText,
        nameOf = { it.name },
        isDirectoryOf = { it.isDirectory },
        modifiedOf = { it.modified },
        sizeOf = { it.size },
    )
    val isScanning by movieViewModel.isScanning.collectAsState()
    val currentScanIndex by movieViewModel.currentScanIndex.collectAsState() // 新增：引入当前进度
    val totalScanCount by movieViewModel.totalScanCount.collectAsState() // 新增：引入总数
    // 获取 AudioViewModel
    val audioViewModel: AudioViewModel = viewModelWithFactory {
        RepositoryProvider.createAudioViewModel() // 不需要 context 了
    }
    val decodedPath = path ?: ""
    val isAudioScanning by audioViewModel.isScanning.collectAsState()
    LaunchedEffect(context, decodedPath) {
        if (decodedPath.isEmpty()) {
            status = LocalFileLoadStatus.Error(context.getString(R.string.ui_label_path_is_empty))
            return@LaunchedEffect
        }

        try {
            files = withContext(Dispatchers.IO) {
                val mediaStoreFiles = queryMediaStore(context, decodedPath)
                val directoryFiles = mediaStoreFiles.ifEmpty {
                    val directory = File(decodedPath)
                    if (!directory.isDirectory) {
                        throw IOException(context.getString(R.string.ui_label_directory_not_exist_or_unaccessible))
                    }
                    directory.listFiles()?.asList()
                        ?: throw IOException(context.getString(R.string.ui_label_failed_to_read_directory_content))
                }
                directoryFiles.map { file ->
                    ensureActive()
                    LocalBrowserFile(file.name, file.absolutePath, file.isDirectory, file.length(), file.lastModified())
                }
            }
            status = LocalFileLoadStatus.FilesLoaded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("LocalFileListScreen", "加载文件失败", e)
            status = LocalFileLoadStatus.Error(e.message ?: context.getString(R.string.ui_label_unknown_error))
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    )
    {
        // 根据状态显示不同 UI
        when (status) {
            is LocalFileLoadStatus.LoadingFile -> {
                LoadingScreen(
                    stringResource(R.string.ui_label_loading_local_files), Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                )
            }

            is LocalFileLoadStatus.Error -> {
                val error = status as LocalFileLoadStatus.Error
                VAErrorScreen("${stringResource(R.string.ui_label_loading_failed)} ${error.message}",)
            }

            LocalFileLoadStatus.FilesLoaded -> {
                if (files.isEmpty()) {
                    FileEmptyScreen(stringResource(R.string.ui_label_directory_empty))
                } else if (sortedFiles == null) {
                    LoadingScreen(stringResource(R.string.ui_label_loading_local_files), Modifier.fillMaxSize())
                } else {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        LazyColumn(
                            modifier = Modifier
                                .padding(10.dp)
                                .fillMaxHeight()
                                .weight(0.7f)
                        ) {
                            when {
                                // 搜索无结果
                                sortedFiles.isEmpty() && seaText.isNotBlank() -> {
                                    item {
                                        NoSearchResult(text = "${stringResource(R.string.ui_label_no_match_truncated)} \"$seaText\" ${
                                            stringResource(
                                                R.string.ui_label_files_suffix
                                            )
                                        }")
                                    }
                                }
                                // 目录本身为空（未搜索时）
                                else -> {
                                    items(
                                        items = sortedFiles,
                                        key = { file -> file.absolutePath },
                                        contentType = { it.isDirectory },
                                    ) { file ->
                                        val isDirectory = file.isDirectory
                                        val fileName = file.name
                                        val fullPath = file.absolutePath // 获取文件的绝对路径
                                        val extension = Tools.extractFileExtension(fileName)
                                        ListItem(
                                            selected = false,
                                            onClick = {
                                                coroutineScope.launch {
                                                    val fullFileUri = "file://$fullPath"
                                                    val encodedFileUri = fullFileUri.toBase64()
                                                    val encodedFileName = fileName.toBase64()
                                                    val encodedLocalFile = "本地文件".toBase64()

                                                    when {
                                                        isDirectory -> {
                                                            // --- 目录点击处理 ---
                                                            // 对新的路径（完整路径）进行编码，用于导航
                                                            val encodedNewPath = fullPath.toBase64()

                                                            Log.d(
                                                                "LocalFileListScreen",
                                                                "Navigating to subdirectory: $fullPath"
                                                            )
                                                            // 导航到子目录
                                                            navController.navigate("LocalFileListScreen/$encodedNewPath")
                                                        }

                                                        Tools.containsVideoFormat(extension) -> {
                                                            // 构建视频播放列表
                                                            // 播放列表跟随界面顺序，播完下一个和眼睛看到的一致
                                                            val videoFiles = sortedFiles.filter { localFile ->
                                                                !localFile.isDirectory && Tools.containsVideoFormat(Tools.extractFileExtension(localFile.name))
                                                            }
                                                            val videoItems = videoFiles.map { localFile ->
                                                                VideoItem(
                                                                    uri = "file://${localFile.absolutePath}",
                                                                    fileName = localFile.name,
                                                                    dataSourceType = "LOCAL",
                                                                    connectionName = "本地文件"
                                                                )
                                                            }
                                                            VideoPlaylistRepository.setPlaylist(videoItems)

                                                            // 检查是否有媒体信息（mediaId > 0, 且是焦点文件, 且未隐藏详情）
                                                            val mediaId = movieViewModel.focusedMediaFor(fullFileUri)?.id ?: -1
                                                            if (mediaId > 0 && !settingsState.hideDetails) {
                                                                val mediaInfoFN =
                                                                    MediaInfoExtractorFormFileName.extract(
                                                                        file.name
                                                                    )
                                                                val route =
                                                                    if (mediaInfoFN.mediaType == "movie") {
                                                                        "MovieDetails/$encodedFileUri/LOCAL/$encodedFileName/$encodedLocalFile/$mediaId"
                                                                    } else {
                                                                        // 注意：这里假设 season/episode 可以安全地转换为 Int
                                                                        "TVSeriesDetails/$encodedFileUri/LOCAL/$encodedFileName/$encodedLocalFile/$mediaId/${mediaInfoFN.season.toInt()}/${mediaInfoFN.episode.toInt()}"
                                                                    }
                                                                navController.navigate(route)
                                                            } else {
                                                                navController.navigate(
                                                                    "VideoPlayer/$encodedFileUri/LOCAL/$encodedFileName/$encodedLocalFile" // connectionName 留空
                                                                )
                                                            }
                                                        }

                                                        Tools.containsAudioFormat(extension) -> {
                                                            // 构建音频文件列表（只包含音频文件）
                                                            // 注意：这里使用 fileList 而不是 filteredFiles，以获取完整列表
                                                            val audioFiles =
                                                                files.filter { localFile ->
                                                                    !localFile.isDirectory && Tools.containsAudioFormat(
                                                                        Tools.extractFileExtension(
                                                                            localFile.name
                                                                        )
                                                                    )
                                                                }

                                                            // 快速查找索引
                                                            val currentAudioIndex =
                                                                audioFiles.withIndex()
                                                                    .firstOrNull { it.value.absolutePath == fullPath }?.index
                                                                    ?: -1

                                                            if (currentAudioIndex == -1) {
                                                                Log.e(
                                                                    "LocalFileListScreen",
                                                                    "未找到文件在音频列表中: $fileName"
                                                                )
                                                                return@launch
                                                            }

                                                            // 构建播放列表
                                                            val audioItems =
                                                                audioFiles.map { localFile ->
                                                                    AudioItem(
                                                                        uri = "file://${localFile.absolutePath}",
                                                                        fileName = localFile.name,
                                                                        dataSourceType = "LOCAL"
                                                                    )
                                                                }

                                                            // 设置数据
                                                            AudioPlaylistRepository.setPlaylist(
                                                                audioItems
                                                            )

                                                            // 导航到音频播放器
                                                            navController.navigate(
                                                                "AudioPlayer/$encodedFileUri/LOCAL/$encodedFileName/$encodedLocalFile/$currentAudioIndex" // connectionName 留空
                                                            )
                                                        }

                                                        Tools.containsImageFileExtension(
                                                            extension
                                                        ) -> {
                                                            navController.navigate(
                                                                "PicViewer/$encodedFileUri/LOCAL/$encodedFileName/$encodedLocalFile" // connectionName 留空
                                                            )
                                                        }

                                                        else -> {
                                                            showToast(
                                                                context,
                                                                context.getString(R.string.ui_label_unsupported_format_with_extension,extension)
                                                            )
                                                        }
                                                    }
                                                }


                                            },
                                            colors = MyFileListItemColor(),
                                            modifier = Modifier
                                                .padding(end = 10.dp)
                                                .height(52.dp)
                                                .onFocusChanged {
                                                    if (it.isFocused) {
                                                        focusedFile.value = BrowserFileFocus(fileName, "file://$fullPath", isDirectory)
                                                    }
                                                },
                                            scale = ListItemDefaults.scale(
                                                scale = 1.0f,
                                                focusedScale = 1.02f
                                            ),
                                            leadingContent = {
                                                FileIcon(isDirectory, extension)
                                            },
                                            headlineContent = {
                                                FileName(fileName)
                                            },
                                            trailingContent = {
                                                // 只有文件才显示大小，目录可以留空或显示项数
                                                FileSize(isDirectory, file.size)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(0.3f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Top
                        ) {
                            FileSortEntry(
                                current = sortOption,
                                onSortChange = {
                                    settingsViewModel.setFileBrowserSort(FileSortLogic.encode(it))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            TvTextField(
                                value = seaText,
                                onValueChange = { seaText = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                placeholder = stringResource(R.string.ui_label_please_enter_filename),
                                textStyle = TextStyle(color = Color.White),
                            )
                            // 2. 中间的海报和文字区域（包裹在一个 Column 里）
                            MediaPreviewSection(
                                focus = focusedFile,
                                movieViewModel = movieViewModel,
                                autoScrape = settingsState.local,
                                dataSourceType = "LOCAL",
                                connectionName = "本地文件",
                                modifier = Modifier.weight(1f),
                            )
                            // 3. 底部的进度和按钮区域
                            // 不再嵌套在上面的 Column 里，而是直接放在最外层 Column 的底部
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp), // 距离底部边缘一点间距
                                horizontalAlignment = Alignment.CenterHorizontally
                            )
                            {
                                // 进度显示区：固定高度 30.dp 左右，避免布局跳动

                                // 进度显示区：固定高度 30.dp 左右，避免布局跳动
                                Box(
                                    modifier = Modifier.height(30.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val progressText = when {
                                        isScanning -> if (totalScanCount > 0) "${stringResource(R.string.ui_label_getting_video_info)} $currentScanIndex/$totalScanCount" else stringResource(R.string.ui_label_preparing_video_scan)
                                        isAudioScanning -> stringResource(R.string.ui_label_parsing_music_filename)
                                        else -> null // 返回 null 不显示
                                    }
                                    progressText?.let {
                                        Text(text = it, color = Color.Gray, fontSize = 12.sp)
                                    }
                                }
                                // 按钮行
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(
                                        16.dp,
                                        Alignment.CenterHorizontally
                                    ),
                                )
                                {
                                    // 按钮行
                                    // --- 视频扫描按钮 ---
                                    CirCleIconButton(
                                        icon = painterResource(R.drawable.videoadd24dp),
                                        // 动态显示 tooltip 内容
                                        tooltip = if (isScanning && totalScanCount > 0)
                                            "${stringResource(R.string.ui_label_getting_info)} $currentScanIndex/$totalScanCount"
                                        else stringResource(R.string.ui_label_bulk_add_to_video_library),
                                        onClick = {
                                            if (!settingsState.local) {
                                                showToast(
                                                    context,
                                                    context.getString(R.string.ui_label_scraping_not_enabled)
                                                )
                                            } else {
                                                // 1. 获取要扫描的视频文件列表
                                                coroutineScope.launch(Dispatchers.IO) {
                                                    val scanList = if (settingsState.recursiveScanLevel > 0) {
                                                        // 递归扫描
                                                        val dir = File(decodedPath)
                                                        dir.walkTopDown()
                                                            .maxDepth(settingsState.recursiveScanLevel)
                                                            .filter { file ->
                                                                !file.isDirectory && Tools.containsVideoFormat(Tools.extractFileExtension(file.name))
                                                            }
                                                            .map { file ->
                                                                file.name to "file://${file.absolutePath}"
                                                            }
                                                            .toList()
                                                    } else {
                                                        // 非递归，只取当前层级
                                                        files.filter { file ->
                                                            !file.isDirectory && Tools.containsVideoFormat(Tools.extractFileExtension(file.name))
                                                        }.map { file ->
                                                            file.name to "file://${file.absolutePath}"
                                                        }
                                                    }

                                                    withContext(Dispatchers.Main) {
                                                        if (scanList.isEmpty()) {
                                                            showToast(
                                                                context,
                                                                context.getString(R.string.ui_label_no_video_files_in_directory)
                                                            )
                                                        } else {
                                                            // 3. 调用 ViewModel 开始后台任务
                                                            showToast(
                                                                context,
                                                                context.getString(R.string.ui_label_start_background_info_retrieval)
                                                            )
                                                            movieViewModel.batchScrapeVideoInfo(
                                                                videoList = scanList,
                                                                dataSourceType = "LOCAL",
                                                                connectionName = "本地文件"
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    )
                                    // --- 音乐扫描按钮 ---
                                    CirCleIconButton(
                                        icon = painterResource(R.drawable.musicnoteadd_24dp),
                                        tooltip = if (isAudioScanning) stringResource(R.string.ui_label_parsing_filename) else  stringResource(R.string.ui_label_bulk_add_to_music_library),
                                        onClick = {
                                            // 音乐入库只解析文件名，不联网刮削，因此不受「自动刮削数据源」开关约束
                                            // 1. 过滤音频文件
                                            val audioFiles = files.filter {
                                                !it.isDirectory && Tools.containsAudioFormat(
                                                    Tools.extractFileExtension(
                                                        it.name
                                                    )
                                                )
                                            }

                                            if (audioFiles.isEmpty()) {
                                                showToast(
                                                    context,
                                                    context.getString(R.string.ui_label_no_audio_files_found)
                                                )
                                                return@CirCleIconButton
                                            }

                                            // 2. 只有文件名和URI是必须的
                                            val list = audioFiles.map {
                                                it.name to "file://${it.absolutePath}"
                                            }

                                            // 3. 直接调用，瞬间完成
                                            audioViewModel.batchScrapeAudioInfo(
                                                audioList = list,
                                                dataSourceType = "LOCAL",
                                                connectionName = "本地文件"
                                            )
                                            showToast(
                                                context,
                                                context.getString(R.string.ui_label_added_music_in_background,list.size)
                                            )
                                        }
                                    )
                                }

                            }
                        }
                    }
                }
            }
        }
    }
}

private data class LocalBrowserFile(
    val name: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long,
)

private fun queryMediaStore(context: Context, path: String): List<File> {
    val normalizedPath = if (path.endsWith("/")) path else "$path/"
    val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
    } else {
        MediaStore.Files.getContentUri("external")
    }
    val selection = """
        ${MediaStore.Files.FileColumns.DATA} LIKE ? 
        AND ${MediaStore.Files.FileColumns.DATA} NOT LIKE ?
    """.trimIndent()
    val selectionArgs = arrayOf("$normalizedPath%", "$normalizedPath%/%")

    return context.contentResolver.query(
        collection,
        arrayOf(MediaStore.Files.FileColumns.DATA),
        selection,
        selectionArgs,
        null
    )?.use { cursor ->
        generateSequence { if (cursor.moveToNext()) cursor.getString(0) else null }
            .mapNotNull { it -> File(it).takeIf { it.exists() } }
            .toList()
    } ?: emptyList()
}
//navOptions {
//                        popUpTo("FilePage/${URLEncoder.encode(pathUri, "UTF-8")}") {
//                            inclusive = true
//                            saveState = false
//                        }
//                        launchSingleTop = true
//                        restoreState = false
//                    }
