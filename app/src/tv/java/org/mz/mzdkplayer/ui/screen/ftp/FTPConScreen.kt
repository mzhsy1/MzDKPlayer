// 文件路径: org/mz/mzdkplayer/ui/screen/ftpfile/FTPConScreen.kt
// (请根据你的实际项目结构调整包名和文件路径)
package org.mz.mzdkplayer.ui.screen.ftp

import android.annotation.SuppressLint
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.FTPConnection // 引入 FTP 数据模型
import org.mz.mzdkplayer.data.model.FileConnectionStatus
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.viewmodel.FTPConViewModel // 引入 FTP ViewModel

import org.mz.mzdkplayer.viewmodel.FTPListViewModel // 引入 FTP List ViewModel
import org.mz.mzdkplayer.ui.screen.common.MyIconButton
import org.mz.mzdkplayer.ui.screen.common.MzToast
import org.mz.mzdkplayer.ui.screen.common.RemoteInputQRPanel
import org.mz.mzdkplayer.ui.screen.common.fillFromRemote
import org.mz.mzdkplayer.ui.screen.common.PortInput
import org.mz.mzdkplayer.ui.screen.common.TvTextField
import org.mz.mzdkplayer.ui.screen.common.ConnectionFormCard
import org.mz.mzdkplayer.ui.screen.common.ConnectionStatusPill
import org.mz.mzdkplayer.ui.screen.common.connectionStatusColor
import org.mz.mzdkplayer.ui.screen.common.rememberMzToastState
import java.util.Locale

import java.util.UUID

/**
 * FTP 连接界面
 */
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun FTPConScreen(
    mainNavController: NavHostController,
    connectionId: String? = null,
    ftpListViewModel: FTPListViewModel
) {
    // 使用 FTP 的 ViewModel
    val ftpConViewModel: FTPConViewModel = viewModel()
    //val ftpListViewModel: FTPListViewModel = viewModel()

    // UI 状态由 ViewModel 管理
    val connectionStatus by ftpConViewModel.connectionStatus.collectAsState()
    val fileList by ftpConViewModel.fileList.collectAsState()
    val currentPath by ftpConViewModel.currentPath.collectAsState()

    val toastState = rememberMzToastState()
    val coroutineScope = rememberCoroutineScope()

    // 编辑模式：连接列表带 connId 进入时，用已有连接回填表单
    val editingConnection = remember(connectionId) {
        connectionId?.let { ftpListViewModel.getConnectionById(it) }
    }

    // 用户输入状态 - 注意 FTP 需要服务器地址和端口
    val serverField = remember(connectionId) { TextFieldState(editingConnection?.ip ?: "") } // 服务器地址
    val portField = remember(connectionId) { TextFieldState((editingConnection?.port ?: 21).toString()) } // FTP 端口，默认 21
    val usernameField = remember(connectionId) { TextFieldState(editingConnection?.username ?: "") }
    val passwordField = remember(connectionId) { TextFieldState(editingConnection?.password ?: "") }
    val aliasNameField = remember(connectionId) { TextFieldState(editingConnection?.name ?: "") } // 连接别名
    val shareNameField = remember(connectionId) { TextFieldState(editingConnection?.shareName ?: "") } // FTP 共享文件夹名称

    // 用于控制键盘
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current

    fun readConnection(): FTPConnection? {
        keyboardController?.hide()
        val server = serverField.text.toString()
        val shareName = shareNameField.text.toString()
        val aliasName = aliasNameField.text.toString()
        if (!Tools.validateConnectionParams(server, shareName, aliasName)) return null
        val port = portField.text.toString().ifEmpty { "21" }.toIntOrNull()
        if (port == null || port !in 1..65535) {
            toastState.show(context.getString(R.string.ui_label_smb_port_invalid), coroutineScope)
            return null
        }
        return FTPConnection(
            id = editingConnection?.id ?: UUID.randomUUID().toString(),
            name = aliasName.ifBlank { context.getString(R.string.ui_label_unnamed_ftp_connection) },
            ip = server,
            username = usernameField.text.toString(),
            password = passwordField.text.toString(),
            shareName = shareName,
            port = port
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
        // 左侧：连接配置和控制面板
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxHeight().fillMaxWidth(0.5f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ConnectionStatusPill(
                text = stringResource(R.string.ui_label_ftp_status),
                color = connectionStatusColor(connectionStatus),
            )

            ConnectionFormCard(title = stringResource(R.string.ui_label_ftp_file_sharing)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TvTextField(
                        state = serverField,
                        modifier = Modifier.weight(0.65f),
                        label = stringResource(R.string.ui_label_server_address),
                        placeholder = stringResource(R.string.ui_label_ip_address_example),
                    )

                    TvTextField(
                        state = portField,
                        inputTransformation = PortInput,
                        modifier = Modifier.weight(0.35f),
                        label = stringResource(R.string.ui_label_port_example),
                    )
                }

                TvTextField(
                    state = usernameField,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.ui_label_username),
                )

                TvTextField(
                    state = passwordField,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.ui_label_password),
                    isPassword = true,
                )

                TvTextField(
                    state = aliasNameField,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.ui_label_connection_alias),
                )

                TvTextField(
                    state = shareNameField,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.ui_label_initial_shared_folder_name),
                )
            }
            Row(
                horizontalArrangement = Arrangement.SpaceBetween, // 可选：让两个按钮之间有间距
                modifier = Modifier.fillMaxWidth(),
            ) {
                // 操作按钮
                MyIconButton(
                    text = stringResource(R.string.ui_label_test_connection),
                    icon = R.drawable.check24dp,
                    modifier = Modifier.weight(1f) .padding(end = 8.dp), // 可选：加点右边距，避免贴太紧,//  平分宽度,
                    enabled = connectionStatus != FileConnectionStatus.Connecting, // 连接中时禁用
                    onClick = {
                        val connection = readConnection() ?: return@MyIconButton
                        ftpConViewModel.connectToFTP(
                            connection.ip, connection.port, connection.username, connection.password, connection.shareName
                        )
                    },
                )

                MyIconButton(
                    text = stringResource(R.string.ui_label_save_connection),
                    icon = R.drawable.save24dp,
                    modifier = Modifier.weight(1f).padding(start = 8.dp), // 可选：加点右边距，避免贴太紧 ,// ⬅️ 平分宽度,
                    // 只有在已连接时才允许保存
                    // enabled = connectionStatus is FileConnectionStatus.Connected,
                    onClick = {
                        val newConnection = readConnection() ?: return@MyIconButton
                        val editing = editingConnection
                        if (editing != null) {
                            // 别名以外的连接参数有变化才需要重新测试。
                            val networkChanged = newConnection.copy(name = editing.name) != editing
                            if (networkChanged && !ftpConViewModel.isConnected()) {
                                toastState.show(context.getString(R.string.ui_label_save_after_successful_connection), coroutineScope)
                                return@MyIconButton
                            }
                            ftpListViewModel.updateConnection(newConnection)
                            toastState.show(context.getString(R.string.ui_label_ftp_connection_saved), coroutineScope)
                            mainNavController.popBackStack()
                        } else if (ftpConViewModel.isConnected()) {
                            if (ftpListViewModel.addConnection(newConnection)) {
                                toastState.show(context.getString(R.string.ui_label_ftp_connection_saved), coroutineScope)
                            } else {
                                toastState.show(context.getString(R.string.ui_label_save_failed_connection_exists), coroutineScope)
                            }
                        } else {
                            toastState.show(context.getString(R.string.ui_label_save_after_successful_connection), coroutineScope)
                        }
                        Log.d("FtpConScreen", "保存连接: ${newConnection.name}")
                    },
                )
            }
            MyIconButton(
                text = stringResource(R.string.ui_label_disconnect),
                icon = R.drawable.linkoff24dp,
                modifier = Modifier.fillMaxWidth(),
                // 只有在已连接或连接出错时才允许断开
//                enabled = connectionStatus is FileConnectionStatus.Connected ||
//                        connectionStatus is FileConnectionStatus.Error ||
//                        connectionStatus is FileConnectionStatus.Connecting,
                onClick = {
                    keyboardController?.hide()
                    ftpConViewModel.disconnectFTP()
                },
            )

            // 显示当前路径 (可选)
            Text(
                "${stringResource(R.string.ui_label_current_path_truncated)} ${if (currentPath.startsWith("/")) currentPath else "/$currentPath"}",
                color = Color.LightGray,

                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        // 右侧：文件列表
        // 只有在已连接且有文件时才显示列表
        when (connectionStatus) {
            is FileConnectionStatus.FilesLoaded if fileList.isNotEmpty() -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight().fillMaxWidth(0.5f)
                        .weight(1f) // 占据剩余空间
                ) {
                    // 文件/文件夹列表项
                    itemsIndexed(fileList) { index, ftpFile ->
                        val resourceName = ftpFile.name ?: "Unknown"
                        // FTPFile 使用 isDirectory 方法判断
                        val isDirectory = ftpFile.isDirectory

                        // 过滤掉 "." 和 ".." 目录项 (如果 FTP 服务器返回了它们)
                        if (resourceName != "." && resourceName != "..") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = ftpConViewModel.isConnected()) { // 只有连接时才能点击
                                        if (isDirectory) {
                                            // 点击文件夹：进入子目录
                                            // FTPConViewModel 的 listFiles 方法期望相对路径 (不带开头的 /)
                                            val newPath = if (currentPath.isEmpty()) {
                                                resourceName
                                            } else {
                                                "${currentPath}/$resourceName"
                                            }
                                            Log.d("FtpConScreen", "进入目录: $newPath")
                                            ftpConViewModel.listFiles(newPath)
                                        } else {
                                            // 点击文件：可以触发下载或其他操作
                                            toastState.show(
                                                context.getString(R.string.ui_label_current_path_truncated,resourceName),
                                                coroutineScope
                                            )

                                        }
                                    }
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 图标 (简单区分文件夹和文件)
                                Icon(
                                    modifier = Modifier.size(30.dp),
                                    painter = painterResource(
                                        if (isDirectory) R.drawable.localfile else R.drawable.baseline_insert_drive_file_24 // 替换为您的图标资源
                                    ),
                                    contentDescription = if (isDirectory) "Folder" else "File",
                                    tint = if (isDirectory) Color.White else Color.White
                                )
                                // 名称
                                Text(
                                    text = resourceName,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 8.dp),
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                // 大小 (可选) - FTPFile 使用 getSize()
                                val size = ftpFile.size

                                if (size >= 0) { // getSize() 返回 -1 表示大小未知
                                    val sizeText = when {
                                        size >= 1024 * 1024 * 1024 -> {
                                            // GB
                                            String.format(
                                                Locale.US,
                                                "%.1f GB",
                                                size.toDouble() / (1024 * 1024 * 1024)
                                            )
                                        }

                                        size >= 1024 * 1024 -> {
                                            // MB
                                            String.format(
                                                Locale.US,
                                                "%.1f MB",
                                                size.toDouble() / (1024 * 1024)
                                            )
                                        }

                                        size >= 1024 -> {
                                            // KB
                                            String.format(Locale.US, "%.1f KB", size.toDouble() / 1024)
                                        }

                                        else -> {
                                            // Bytes
                                            "$size B"
                                        }
                                    }
                                    Text(
                                        text = sizeText, // 简单转换为 KB
                                        color = Color.Gray,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            is FileConnectionStatus.Connecting -> {
                // 显示连接中提示
                Text(
                    text = stringResource(R.string.ui_label_connecting),
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                        .padding(16.dp),
                    color = Color.Gray
                )
            }

            is FileConnectionStatus.Error -> {
                // 显示错误信息
                Text(
                    text = (connectionStatus as FileConnectionStatus.Error).message,
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                        .padding(16.dp),
                    color = Color.Red
                )
            }
            is FileConnectionStatus.Disconnected -> {
                // 未连接时显示
                RemoteInputQRPanel { config ->
                    serverField.fillFromRemote(config.ip)
                    usernameField.fillFromRemote(config.username)
                    passwordField.fillFromRemote(config.password)
                    aliasNameField.fillFromRemote(config.aliasName)
                    shareNameField.fillFromRemote(config.shareName)
                }
            }
            else -> {
                // Disconnected 或 Connected 但列表为空
                Text(
                    text = stringResource(R.string.ui_label_no_files),
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(1f)
                        .padding(16.dp),
                    color = Color.Gray
                )
            }
        }
    }
    MzToast(state = toastState)
}
}



