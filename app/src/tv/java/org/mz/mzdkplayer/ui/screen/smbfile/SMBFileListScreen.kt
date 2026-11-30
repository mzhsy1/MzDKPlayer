package org.mz.mzdkplayer.ui.screen.smbfile

import org.mz.mzdkplayer.tool.metadata.MediaInfoExtractorFormFileName
import org.mz.mzdkplayer.ui.screen.common.NoSearchResult
import android.util.Log
import org.mz.mzdkplayer.common.MzToastManager
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation.NavHostController
import androidx.tv.material3.ListItem
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.mz.mzdkplayer.MzDkPlayerApplication
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.repository.AudioPlaylistRepository
import org.mz.mzdkplayer.tool.logic.FileSortLogic
import org.mz.mzdkplayer.ui.screen.common.FileSortEntry
import org.mz.mzdkplayer.data.repository.VideoPlaylistRepository
import org.mz.mzdkplayer.data.model.AudioItem
import org.mz.mzdkplayer.data.model.VideoItem
import org.mz.mzdkplayer.data.model.FileConnectionStatus
import org.mz.mzdkplayer.di.RepositoryProvider
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.ui.common.VideoBigIcon
import org.mz.mzdkplayer.tool.Tools.fromBase64
import org.mz.mzdkplayer.tool.Tools.toBase64
import org.mz.mzdkplayer.di.viewModelWithFactory
import org.mz.mzdkplayer.ui.screen.common.CirCleIconButton

import org.mz.mzdkplayer.ui.screen.common.FileEmptyScreen
import org.mz.mzdkplayer.ui.screen.common.FileIcon
import org.mz.mzdkplayer.ui.screen.common.FileName
import org.mz.mzdkplayer.ui.screen.common.FileSize
import org.mz.mzdkplayer.ui.screen.common.ISODialog

import org.mz.mzdkplayer.ui.screen.common.LoadingScreen
import org.mz.mzdkplayer.ui.screen.common.MediaFocusedFileName
import org.mz.mzdkplayer.ui.screen.common.MediaInfoLoading
import org.mz.mzdkplayer.ui.screen.common.BrowserFileFocus
import org.mz.mzdkplayer.ui.screen.common.MediaPreviewSection
import org.mz.mzdkplayer.ui.screen.common.rememberSortedBrowserFiles
import org.mz.mzdkplayer.ui.screen.common.MediaReleaseDate
import org.mz.mzdkplayer.ui.screen.common.MediaTitle
import org.mz.mzdkplayer.ui.screen.common.MyFileDialog
import org.mz.mzdkplayer.ui.screen.common.VAErrorScreen
import org.mz.mzdkplayer.viewmodel.SMBConViewModel

import org.mz.mzdkplayer.ui.theme.MyFileListItemColor
import org.mz.mzdkplayer.ui.screen.common.TvTextField
import org.mz.mzdkplayer.viewmodel.AudioViewModel
import org.mz.mzdkplayer.viewmodel.MovieViewModel
import org.mz.mzdkplayer.viewmodel.SettingsViewModel
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.time.Duration.Companion.milliseconds

@OptIn(UnstableApi::class)
@Composable
fun SMBFileListScreen(
    path: String?,
    navController: NavHostController,
    connectionName: String = "",
        settingsViewModel: SettingsViewModel = viewModel()
) {
    val context = LocalContext.current
    val viewModel: SMBConViewModel = viewModel()
    val files by viewModel.fileList.collectAsState()
    val connectionStatus by viewModel.connectionStatus.collectAsState()
    val focusedFile = remember(path) { mutableStateOf<BrowserFileFocus?>(null) }
    var exoPlayer: ExoPlayer? by remember { mutableStateOf(null) }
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
    val coroutineScope = rememberCoroutineScope()
    var seaText by remember { mutableStateOf("") }
    var showISODialog by remember { mutableStateOf(false) }
    var isoTitles by remember { mutableStateOf<List<String>>(emptyList()) }
    var currentISOUri by remember { mutableStateOf("") }
    var currentISOFileName by remember { mutableStateOf<String?>(null) }
    //  新增：过滤后的文件列表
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
        sizeOf = { it.fileSize },
    )
    // 控制弹窗显示
    var showEditDialog by remember { mutableStateOf(false) }
    // 处理路径变化和连接状态
    LaunchedEffect(path, connectionStatus) {
        // 🟢 进来的 path 已经在 MzDKPlayerAPP 路由层解密过了，直接用！
        val decodedPath = path ?: ""

        if (decodedPath.isEmpty()) {
            Log.w("SMBFileListScreen", "路径为空")
            return@LaunchedEffect
        }

        // 解析SMB路径
        val smbConfig = viewModel.parseSMBPath(decodedPath)
        if (smbConfig == null) {
            Log.e("SMBFileListScreen", "无效的SMB路径: $decodedPath")
            MzToastManager.show("无效的SMB路径")
            return@LaunchedEffect
        }

        when (connectionStatus) {
            is FileConnectionStatus.Disconnected -> {
                Log.d("SMBFileListScreen", "未连接，开始连接: ${smbConfig.server}")
                delay(300.milliseconds)
                viewModel.connectToSMB(smbConfig)
            }

            is FileConnectionStatus.Connected -> {
                Log.d("SMBFileListScreen", "已连接，列出文件: ${smbConfig.path}")
                viewModel.listSMBFiles(smbConfig)
            }

            is FileConnectionStatus.Error -> {
                val errorMessage = (connectionStatus as FileConnectionStatus.Error).message
                Log.e("SMBFileListScreen", "连接错误: $errorMessage")
                MzToastManager.show(context.getString(R.string.ui_label_smb_error,errorMessage))
            }

            else -> {}
        }
    }


    // 清理资源
    DisposableEffect(Unit) {
        onDispose {
            Log.d("SMBFileListScreen", "界面销毁，释放资源")
            exoPlayer?.release()
            // 新增：切断可能正在进行后台读取的电影搜索协程
            movieViewModel.clearFocusedMovie()
            viewModel.disconnectSMB()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    )
    {
        when (connectionStatus) {
            is FileConnectionStatus.Error -> {
                // 显示错误信息
                val errorMessage = (connectionStatus as FileConnectionStatus.Error).message
                VAErrorScreen(
                    stringResource(R.string.ui_label_loading_failed,errorMessage),
                )
            }
            is FileConnectionStatus.FilesLoaded -> {
                if (files.isEmpty()) {

                    FileEmptyScreen(stringResource(R.string.ui_label_directory_empty))
                } else if (sortedFiles == null) {
                    LoadingScreen(stringResource(R.string.ui_label_loading_in_progress), Modifier.fillMaxSize())
                } else {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(0.7f),
                        )
                        {

                            LazyColumn(
                                modifier = Modifier
                                    .padding(10.dp)
                                    .fillMaxHeight()
                                    .weight(0.7f)
                            )
                            {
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
                                            key = { file -> file.fullPath },
                                            contentType = { it.isDirectory },
                                        ) { file ->
                                            val fileExtension =
                                                Tools.extractFileExtension(file.name)
                                            ListItem(
                                                selected = false,

                                                onClick = {
                                                    // 1. 统一安全处理 connectionName 并转 Base64
                                                    val safeConnectionName = (if (connectionName.isBlank()) "unknown" else connectionName).toBase64()

                                                    // 2. 构造 SMB URI
                                                    val fullSmbUri = file.playbackUri()

                                                    // 3. 统一使用 Base64 编码，抛弃恶心的 try-catch
                                                    val encodedUri = fullSmbUri.toBase64()
                                                    val encodedFileName = file.name.toBase64()
                                                    // --- 核心逻辑分支 ---
                                                    when {
                                                        file.isDirectory -> {
                                                            // 导航到子目录
                                                            navController.navigate("SMBFileListScreen/$encodedUri/$safeConnectionName")
                                                        }

                                                        Tools.containsVideoFormat(fileExtension) -> {
                                                            // 构建视频播放列表
                                                            // 播放列表跟随界面顺序，播完下一个和眼睛看到的一致
                                                            val videoFiles = sortedFiles.filter { smbFile ->
                                                                !smbFile.isDirectory && Tools.containsVideoFormat(Tools.extractFileExtension(smbFile.name))
                                                            }
                                                            val videoItems = videoFiles.map { smbFile ->
                                                                VideoItem(
                                                                    uri = smbFile.playbackUri(),
                                                                    fileName = smbFile.name,
                                                                    dataSourceType = "SMB",
                                                                    connectionName = connectionName
                                                                )
                                                            }
                                                            VideoPlaylistRepository.setPlaylist(videoItems)

                                                            // 处理视频文件点击
                                                            Log.d(
                                                                "SMBFileListScreen",
                                                                "connectionName:$connectionName"
                                                            )
//                                                            Log.d(
//                                                                "SMBFileListScreen",
//                                                                "movieId:$mediaId"
//                                                            ) // 假设 mediaId 在外部作用域

                                                            // 检查是否有媒体信息（mediaId > 0, 且是焦点文件, 且未隐藏详情）
                                                            val currentMedia = movieViewModel.focusedMediaFor(fullSmbUri)
                                                            val mediaId = currentMedia?.id ?: -1
                                                            if (mediaId > 0 && !settingsState.hideDetails) {
                                                                if (currentMedia != null) {
                                                                    val route = if (currentMedia.isMovie) {
                                                                        "MovieDetails/$encodedUri/SMB/$encodedFileName/$safeConnectionName/$mediaId"
                                                                    } else {
                                                                        val s = currentMedia.seasonNumber
                                                                        val e = currentMedia.episodeNumber
                                                                        "TVSeriesDetails/$encodedUri/SMB/$encodedFileName/$safeConnectionName/$mediaId/$s/$e"
                                                                    }
                                                                    navController.navigate(route)
                                                                } else {
                                                                    navController.navigate("VideoPlayer/$encodedUri/SMB/$encodedFileName/$safeConnectionName")
                                                                }
                                                            } else {
                                                                navController.navigate("VideoPlayer/$encodedUri/SMB/$encodedFileName/$safeConnectionName")
                                                            }
                                                        }

                                                        Tools.containsAudioFormat(fileExtension) -> {
                                                            // 处理音频文件点击
                                                            val audioFiles =
                                                                files.filter { smbFile ->
                                                                    Tools.containsAudioFormat(
                                                                        Tools.extractFileExtension(
                                                                            smbFile.name
                                                                        )
                                                                    )
                                                                }

                                                            // 构建文件名到索引的映射（一次构建）
                                                            val currentAudioIndex =
                                                                audioFiles.withIndex()
                                                                    .firstOrNull { it.value.name == file.name }
                                                                    ?.index ?: -1

                                                            if (currentAudioIndex == -1) {
                                                                Log.e(
                                                                    "SMBFileListScreen",
                                                                    "未找到文件在音频列表中: ${file.name}"
                                                                )
                                                                return@ListItem
                                                            }

                                                            // 构建播放列表数据
                                                            val audioItems =
                                                                audioFiles.map { smbFile ->
                                                                    AudioItem(
                                                                        uri = smbFile.playbackUri(),
                                                                        fileName = smbFile.name,
                                                                        dataSourceType = "SMB"
                                                                    )
                                                                }

                                                            // 设置全局播放列表
                                                            AudioPlaylistRepository.setPlaylist(
                                                                audioItems
                                                            )

                                                            // 传递当前音频项在播放列表中的索引并导航
                                                            // 🟢 音频跳转
                                                            navController.navigate("AudioPlayer/$encodedUri/SMB/$encodedFileName/$safeConnectionName/$currentAudioIndex")
                                                        }

                                                        Tools.containsImageFileExtension(
                                                            fileExtension
                                                        ) -> {
                                                            // 处理图片文件点击
                                                            // 🟢 图片跳转
                                                            navController.navigate("PicViewer/$encodedUri/SMB/$encodedFileName/$safeConnectionName")
                                                        }

                                                        else -> {
                                                            // 不支持的文件格式
                                                            MzToastManager.show(
                                                                context.getString(R.string.ui_label_unsupported_file_format,fileExtension)
                                                            )
                                                        }
                                                    }
                                                },
                                                onLongClick = {
                                                    if (Tools.containsVideoFormat(
                                                            fileExtension
                                                        )
                                                    ) showEditDialog = true
                                                },
                                                colors = MyFileListItemColor(),
                                                modifier = Modifier
                                                    .padding(end = 10.dp)
                                                    .height(52.dp)
                                                    .onFocusChanged { focusState ->
                                                        if (focusState.isFocused) {
                                                            focusedFile.value = BrowserFileFocus(file.name, file.playbackUri(), file.isDirectory)
                                                        }
                                                    },
                                                scale = ListItemDefaults.scale(
                                                    scale = 1.0f,
                                                    focusedScale = 1.01f
                                                ),
                                                leadingContent = {
                                                    FileIcon(file.isDirectory, fileExtension)
                                                },
                                                headlineContent = {
                                                    FileName(file.name)
                                                },
                                                trailingContent = {
                                                    // 只有文件才显示大小，目录可以留空或显示项数
                                                    FileSize(file.isDirectory, file.fileSize)
                                                }
                                            )


                                        }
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
                        )
                        {
                            // 排序入口与搜索框放在最上面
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
                            // --- 关键修改：添加弹簧 1 ---
                           // Spacer()
                            // 2. 中间的海报和文字区域（包裹在一个 Column 里）
                            MediaPreviewSection(
                                focus = focusedFile,
                                movieViewModel = movieViewModel,
                                autoScrape = settingsState.smb,
                                dataSourceType = "SMB",
                                connectionName = connectionName,
                                modifier = Modifier.weight(1f),
                            )
                            // --- 关键修改：添加弹簧 2 ---
                            //Spacer(modifier = Modifier.weight(1f))
                            // 3. 底部的进度和按钮区域
                            // 不再嵌套在上面的 Column 里，而是直接放在最外层 Column 的底部
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp), // 距离底部边缘一点间距
                                horizontalAlignment = Alignment.CenterHorizontally
                            )
                            {
                                // 进度显示区：固定高度 30.dp 左右，避免布局跳动

                                        // 进度显示区：固定高度 30.dp 左右，避免布局跳动
                                        Box(
                                            modifier = Modifier.heightIn(0.dp,30.dp).padding(bottom = 5.dp),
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
                                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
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
                                                if (!settingsState.smb) {
                                                    MzToastManager.show(
                                                        context.getString(R.string.ui_label_scraping_not_enabled)
                                                    )
                                                } else {
                                                    // 1. 获取要扫描的视频文件列表
                                                    coroutineScope.launch {
                                                        val scanList = if (settingsState.recursiveScanLevel > 0) {
                                                            viewModel.parseSMBPath(path.orEmpty())?.let { config ->
                                                                viewModel.scanVideosRecursive(config, settingsState.recursiveScanLevel)
                                                            }.orEmpty()
                                                        } else {
                                                            // 非递归，只取当前层级
                                                            files.filter { file ->
                                                                !file.isDirectory &&
                                                                        Tools.containsVideoFormat(
                                                                            Tools.extractFileExtension(
                                                                                file.name
                                                                            )
                                                                        )
                                                            }.map { file ->
                                                                file.name to file.playbackUri()
                                                            }
                                                        }

                                                        if (scanList.isEmpty()) {
                                                            MzToastManager.show(
                                                                context.getString(R.string.ui_label_no_video_files_in_directory)
                                                            )
                                                        } else {
                                                            // 3. 调用 ViewModel 开始后台任务
                                                            MzToastManager.show(
                                                                context.getString(R.string.ui_label_start_background_info_retrieval)
                                                            )
                                                            movieViewModel.batchScrapeVideoInfo(
                                                                videoList = scanList,
                                                                dataSourceType = "SMB",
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
                                                val audioFiles = files.filter {
                                                    !it.isDirectory && Tools.containsAudioFormat(
                                                        Tools.extractFileExtension(
                                                            it.name
                                                        )
                                                    )
                                                }

                                                if (audioFiles.isEmpty()) {
                                                    MzToastManager.show(
                                                        context.getString(R.string.ui_label_no_audio_files_found)
                                                    )
                                                    return@CirCleIconButton
                                                }

                                                // 2. 只有文件名和URI是必须的
                                                val list = audioFiles.map {
                                                    it.name to it.playbackUri()
                                                }

                                                // 3. 直接调用，瞬间完成
                                                audioViewModel.batchScrapeAudioInfo(
                                                    audioList = list,
                                                    dataSourceType = "SMB",
                                                    connectionName = connectionName
                                                )
                                                MzToastManager.show(
                                                    context.getString(R.string.ui_label_added_music_in_background,list.size)
                                                )
                                            }
                                        )
                                    }

                                }
                            }}
                        }


            }


            else -> {
                LoadingScreen(
                    stringResource(R.string.ui_label_connecting_to_smb_server),
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                )
            }
        }
    }

}


