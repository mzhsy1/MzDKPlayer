// File: HTTPLinkFileListScreen.kt

package org.mz.mzdkplayer.ui.screen.httplink

import org.mz.mzdkplayer.ui.screen.common.NoSearchResult
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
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
import org.mz.mzdkplayer.tool.Tools.toBase64
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.mz.mzdkplayer.MzDkPlayerApplication
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.tool.logic.FileSortLogic
import org.mz.mzdkplayer.ui.screen.common.FileSortEntry
import org.mz.mzdkplayer.data.repository.AudioPlaylistRepository
import org.mz.mzdkplayer.data.repository.VideoPlaylistRepository
import org.mz.mzdkplayer.data.model.AudioItem
import org.mz.mzdkplayer.data.model.VideoItem
import org.mz.mzdkplayer.data.model.FileConnectionStatus
import org.mz.mzdkplayer.di.RepositoryProvider
import org.mz.mzdkplayer.tool.metadata.MediaInfoExtractorFormFileName
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.ui.common.VideoBigIcon
import org.mz.mzdkplayer.di.viewModelWithFactory
import org.mz.mzdkplayer.ui.screen.common.CirCleIconButton
import org.mz.mzdkplayer.ui.screen.common.FileEmptyScreen
import org.mz.mzdkplayer.ui.screen.common.FileIcon
import org.mz.mzdkplayer.ui.screen.common.FileSize
import org.mz.mzdkplayer.ui.screen.common.LoadingScreen
import org.mz.mzdkplayer.ui.screen.common.MediaFocusedFileName
import org.mz.mzdkplayer.ui.screen.common.MediaInfoLoading
import org.mz.mzdkplayer.ui.screen.common.BrowserFileFocus
import org.mz.mzdkplayer.ui.screen.common.MediaPreviewSection
import org.mz.mzdkplayer.ui.screen.common.rememberSortedBrowserFiles
import org.mz.mzdkplayer.ui.screen.common.MediaReleaseDate
import org.mz.mzdkplayer.ui.screen.common.MediaTitle
import org.mz.mzdkplayer.ui.screen.common.MzToast
import org.mz.mzdkplayer.ui.screen.common.VAErrorScreen
import org.mz.mzdkplayer.ui.screen.common.rememberMzToastState
import org.mz.mzdkplayer.viewmodel.HTTPLinkConViewModel

import org.mz.mzdkplayer.ui.theme.MyFileListItemColor

import org.mz.mzdkplayer.ui.screen.common.TvTextField
import org.mz.mzdkplayer.viewmodel.AudioViewModel
import org.mz.mzdkplayer.viewmodel.MovieViewModel
import org.mz.mzdkplayer.viewmodel.SettingsViewModel
import java.net.URLEncoder


/**
 * HTTP 链接文件列表屏幕
 *
 * @param path HTTP 服务器地址和共享路径完整路径 w(e.g., "http://192.168.1.100:8080/nas/movies/")
 * @param navController 导航控制器
 */
@OptIn(UnstableApi::class)
@Composable
fun HTTPLinkFileListScreen(
    path: String?,
    navController: NavHostController,
    connectionName: String = "",
    settingsViewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val toastState = rememberMzToastState()
    // 使用 ViewModel
    val viewModel: HTTPLinkConViewModel = viewModel()

    // 收集 ViewModel 中的状态
    val fileList by viewModel.fileList.collectAsState()
    val connectionStatus by viewModel.connectionStatus.collectAsState()


    val focusedFile = remember(path) { mutableStateOf<BrowserFileFocus?>(null) }
    // 当传入的 serverAddressAndShare, effectiveSubPath 参数变化时，或者首次进入时，尝试加载文件列表
    var seaText by remember { mutableStateOf("") }
    val movieViewModel: MovieViewModel = viewModelWithFactory {
        RepositoryProvider.createMovieViewModel()
    }// 新增：获取MovieViewModel
    // 新增：电影信息状态
    val settingsState by settingsViewModel.uiState.collectAsState()
    val isScanning by movieViewModel.isScanning.collectAsState()
    val currentScanIndex by movieViewModel.currentScanIndex.collectAsState() // 新增：引入当前进度
    val totalScanCount by movieViewModel.totalScanCount.collectAsState() // 新增：引入总数
    // 获取 AudioViewModel
    val audioViewModel: AudioViewModel = viewModelWithFactory {
        RepositoryProvider.createAudioViewModel() // 不需要 context 了
    }
    val isAudioScanning by audioViewModel.isScanning.collectAsState()
    //  新增：过滤后的文件列表
    // 排序：设置里存一条，六个协议页面共用；先过滤再排序
    val sortOption = remember(settingsState.fileBrowserSort) {
        FileSortLogic.decode(settingsState.fileBrowserSort)
    }
    val sortedFiles = rememberSortedBrowserFiles(
        files = fileList,
        option = sortOption,
        query = seaText,
        nameOf = { it.name },
        isDirectoryOf = { it.isDirectory },
        // HTML 目录页通常只有「名称 + 大小」两列，没有时间列：按时间排序时全部为 0，
        // 会退化成名称顺序，不会乱跳；大小排序真实可用
        modifiedOf = { 0L },
        sizeOf = { it.fileSize },
    )
    // 标准化 path：确保非空时以 "/" 结尾
    val normalizedPath = path?.let { p ->
        if (p.endsWith("/")) p else "$p/"
    }

    // 如果 normalizedPath 为 null，可以提前返回或显示错误
    if (normalizedPath == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.ui_label_invalid_path), color = Color.Red)
        }
        return
    }

    // 专门监听连接状态变化，连接成功后检查是否需要导航到初始子路径
    LaunchedEffect(path, connectionStatus) {
        when (connectionStatus) {
            is FileConnectionStatus.Connected -> {
                // 连接成功后，检查当前路径是否与目标路径一致

                viewModel.listFiles(normalizedPath)

            }

            is FileConnectionStatus.Disconnected -> {
                delay(300)
                viewModel.connectToHTTPLink(normalizedPath)

            }

            is FileConnectionStatus.Error -> {
                // 如果连接或加载出错，不再自动重试，等待用户操作或导航离开
                Log.e(
                    "HTTPLinkFileListScreen",
                    "Connection or listing failed: ${(connectionStatus as FileConnectionStatus.Error).message}"
                )
            }

            else -> {
                // 其他状态，如 Connecting 或 Disconnected，不做特殊处理
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // 可选：在离开屏幕时断开连接或清理资源
            // ViewModel 的 onCleared 会处理清理，通常不需要在此处手动断开
            Log.d("HTTPLinkFileListScreen", "Screen disposed")
        }
    }

    // 根据连接状态渲染 UI
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        when (connectionStatus) {


            is FileConnectionStatus.Error -> {
                // 显示错误信息
                val errorMessage = (connectionStatus as FileConnectionStatus.Error).message
                VAErrorScreen(
                    "${stringResource(R.string.ui_label_loading_failed,errorMessage)}",
                )
            }

            is FileConnectionStatus.FilesLoaded -> {
                if (fileList.isEmpty()) {
                    FileEmptyScreen(stringResource(R.string.ui_label_directory_empty))
                } else if (sortedFiles == null) {
                    LoadingScreen(stringResource(R.string.ui_label_loading_in_progress), Modifier.fillMaxSize())
                } else {
                    // 已连接，显示文件列表
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        LazyColumn(
                            modifier = Modifier
                                .padding(10.dp)
                                .fillMaxHeight()
                                .weight(0.7f)
                        ) {

                            // Log.d("HTTPLinkFileListScreen", "Displaying fileList: $fileList")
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
                                        key = { resource -> resource.path },
                                        contentType = { it.isDirectory },
                                    ) { resource ->
                                        val isDirectory = resource.isDirectory
                                        val resourceName = resource.name
                                        val fileExtension = Tools.extractFileExtension(resourceName)
                                        ListItem(
                                            selected = false,
                                            onClick = {
                                                coroutineScope.launch {
                                                    val fullFileUrl = viewModel.getResourceFullUrl(resourceName)
                                                    val encodedFileUrl = fullFileUrl.toBase64()
                                                    val encodedResourceName = resourceName.toBase64()
                                                    val encodedConnectionName = connectionName.toBase64()

                                                    // 目录和文件需要不同的处理方式
                                                    if (isDirectory) {
                                                        // 导航到子目录
                                                        // normalizedPath 已带 /，所以直接拼接 resourceName 即可
                                                        val newFullPath =
                                                            "${normalizedPath}${resourceName}"
                                                        val encodedNewSubPath = newFullPath.toBase64()
                                                        val encodedConnName = connectionName.toBase64()

                                                        // 注意：导航路由参数顺序是 connectionName 在前，encodedNewSubPath 在后
                                                        navController.navigate("HTTPLinkFileListScreen/$encodedConnName/$encodedNewSubPath")

                                                    } else {
                                                        // --- 文件点击处理：提取公共编码变量 ---


                                                        when {
                                                            Tools.containsVideoFormat(fileExtension) -> {
                                                                // 构建视频播放列表
                                                                // 播放列表跟随界面顺序，播完下一个和眼睛看到的一致
                                                                val videoFiles = sortedFiles.filter { httpFile ->
                                                                    !httpFile.isDirectory && Tools.containsVideoFormat(Tools.extractFileExtension(httpFile.name))
                                                                }
                                                                val videoItems = videoFiles.map { httpFile ->
                                                                    VideoItem(
                                                                        uri = viewModel.getResourceFullUrl(httpFile.name),
                                                                        fileName = httpFile.name,
                                                                        dataSourceType = "HTTP",
                                                                        connectionName = connectionName
                                                                    )
                                                                }
                                                                VideoPlaylistRepository.setPlaylist(videoItems)

                                                                // 检查是否有媒体信息（mediaId > 0, 且是焦点文件, 且未隐藏详情）
                                                                val mediaId = movieViewModel.focusedMediaFor(fullFileUrl)?.id ?: -1
                                                                if (mediaId > 0 && !settingsState.hideDetails) {
                                                                    val mediaInfoFN =
                                                                        MediaInfoExtractorFormFileName.extract(
                                                                            resourceName
                                                                        )
                                                                    val route =
                                                                        if (mediaInfoFN.mediaType == "movie") {
                                                                            "MovieDetails/$encodedFileUrl/HTTP/$encodedResourceName/${encodedConnectionName}/$mediaId"
                                                                        } else {
                                                                            // 注意：这里假设 season/episode 可以安全地转换为 Int
                                                                            "TVSeriesDetails/$encodedFileUrl/HTTP/$encodedResourceName/${encodedConnectionName}/$mediaId/${mediaInfoFN.season.toInt()}/${mediaInfoFN.episode.toInt()}"
                                                                        }
                                                                    navController.navigate(route)
                                                                } else {
                                                                    // 导航到视频播放器
                                                                    navController.navigate(
                                                                        "VideoPlayer/$encodedFileUrl/HTTP/$encodedResourceName/$encodedConnectionName"
                                                                    )
                                                                }
                                                            }

                                                            Tools.containsAudioFormat(fileExtension) -> {
                                                                //  构建音频文件列表（只包含文件）
                                                                val audioFiles =
                                                                    fileList.filter { httpFile ->
                                                                        !httpFile.isDirectory && Tools.containsAudioFormat(
                                                                            Tools.extractFileExtension(
                                                                                httpFile.name
                                                                            )
                                                                        )
                                                                    }

                                                                // 快速查找索引（O(N) 一次查找）
                                                                val currentAudioIndex =
                                                                    audioFiles.withIndex()
                                                                        .firstOrNull { it.value.name == resource.name }
                                                                        ?.index ?: -1

                                                                if (currentAudioIndex == -1) {
                                                                    Log.e(
                                                                        "HTTPFileListScreen",
                                                                        "未找到文件在音频列表中: ${resource.name}"
                                                                    )
                                                                    return@launch
                                                                }

                                                                //  构建播放列表
                                                                val audioItems =
                                                                    audioFiles.map { httpFile ->
                                                                        AudioItem(
                                                                            uri = viewModel.getResourceFullUrl(
                                                                                httpFile.name
                                                                            ),
                                                                            fileName = httpFile.name,
                                                                            dataSourceType = "HTTP"
                                                                        )
                                                                    }

                                                                // 设置数据到 Repository
                                                                AudioPlaylistRepository.setPlaylist(
                                                                    audioItems
                                                                )

                                                                // 导航到音频播放器，带上播放列表索引
                                                                navController.navigate(
                                                                    "AudioPlayer/$encodedFileUrl/HTTP/$encodedResourceName/$encodedConnectionName/$currentAudioIndex"
                                                                )
                                                            }

                                                            Tools.containsImageFileExtension(
                                                                fileExtension
                                                            ) -> {
                                                                navController.navigate(
                                                                    "PicViewer/$encodedFileUrl/HTTP/$encodedResourceName/$encodedConnectionName"
                                                                )
                                                            }

                                                            else -> {
                                                                toastState.show(
                                                                    context.getString(R.string.ui_label_unsupported_file_format,fileExtension),
                                                                    coroutineScope
                                                                )
                                                            }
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
                                                        focusedFile.value = BrowserFileFocus(resourceName, viewModel.getResourceFullUrl(resourceName), isDirectory)
                                                    }
                                                },
                                            scale = ListItemDefaults.scale(
                                                scale = 1.0f,
                                                focusedScale = 1.01f
                                            ),
                                            leadingContent = {
                                                FileIcon(isDirectory, fileExtension)
                                            },
                                            headlineContent = {
                                                // 显示完整的文件名
                                                Text(
                                                    resourceName,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    fontSize = 10.sp
                                                )
                                            },
                                            trailingContent = {
                                                // 只有文件才显示大小，目录可以留空或显示项数
                                                FileSize(isDirectory, resource.fileSize)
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
                            verticalArrangement = Arrangement.Center
                        ) {
                            FileSortEntry(
                                current = sortOption,
                                onSortChange = {
                                    settingsViewModel.setFileBrowserSort(FileSortLogic.encode(it))
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(8.dp))
                            TvTextField(
                                value = seaText,
                                onValueChange = { seaText = it },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = stringResource(R.string.ui_label_please_enter_filename),
                                textStyle = TextStyle(color = Color.White),
                            )
                            // 2. 中间的海报和文字区域（包裹在一个 Column 里）
                            MediaPreviewSection(
                                focus = focusedFile,
                                movieViewModel = movieViewModel,
                                autoScrape = settingsState.http,
                                dataSourceType = "HTTP",
                                connectionName = connectionName,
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
                                        enable = settingsState.http,
                                        onClick = {
                                            if (!settingsState.http) {
                                                toastState.show(
                                                    context.getString(R.string.ui_label_scraping_not_enabled),
                                                    coroutineScope
                                                )
                                            } else {
                                                // 1. 获取要扫描的视频文件列表
                                                coroutineScope.launch {
                                                    val scanList = if (settingsState.recursiveScanLevel > 0) {
                                                        viewModel.scanVideosRecursive(
                                                            fullUrl = normalizedPath,
                                                            maxDepth = settingsState.recursiveScanLevel
                                                        )
                                                    } else {
                                                        // 非递归，只取当前层级
                                                        fileList.filter { file ->
                                                            !file.isDirectory &&
                                                                    Tools.containsVideoFormat(
                                                                        Tools.extractFileExtension(
                                                                            file.name
                                                                        )
                                                                    )
                                                        }.map { file ->
                                                            file.name to viewModel.getResourceFullUrl(file.name)
                                                        }
                                                    }

                                                    if (scanList.isEmpty()) {
                                                        toastState.show(
                                                            context.getString(R.string.ui_label_no_video_files_in_directory),
                                                            coroutineScope
                                                        )
                                                    } else {
                                                        // 3. 调用 ViewModel 开始后台任务
                                                        toastState.show(
                                                            context.getString(R.string.ui_label_start_background_info_retrieval),
                                                            coroutineScope
                                                        )
                                                        movieViewModel.batchScrapeVideoInfo(
                                                            videoList = scanList,
                                                            dataSourceType = "HTTP",
                                                            connectionName = connectionName
                                                        )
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
                                            val audioFiles = fileList.filter {
                                                !it.isDirectory && Tools.containsAudioFormat(
                                                    Tools.extractFileExtension(
                                                        it.name
                                                    )
                                                )
                                            }

                                            if (audioFiles.isEmpty()) {
                                                toastState.show(
                                                    context.getString(R.string.ui_label_no_audio_files_found),
                                                    coroutineScope
                                                )
                                                return@CirCleIconButton
                                            }

                                            // 2. 只有文件名和URI是必须的
                                            val list = audioFiles.map {
                                                it.name to viewModel.getResourceFullUrl(it.name)
                                            }

                                            // 3. 直接调用，瞬间完成
                                            audioViewModel.batchScrapeAudioInfo(
                                                audioList = list,
                                                dataSourceType = "HTTP",
                                                connectionName = connectionName
                                            )
                                            toastState.show(
                                                context.getString(R.string.ui_label_added_music_in_background,list.size),
                                                coroutineScope
                                            )
                                        }
                                    )
                                }

                            }
                        }
                    }
                }
            }


            else -> {
                LoadingScreen(
                    stringResource(R.string.ui_label_loading_http_files), Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                )
            }

        }
    }
    MzToast(state = toastState)
}



