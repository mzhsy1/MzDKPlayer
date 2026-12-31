package org.mz.mzdkplayer.ui.screen.smbfile


import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.FileConnectionStatus

import org.mz.mzdkplayer.data.model.SMBConnection
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.logic.FileBrowserLogic
import org.mz.mzdkplayer.ui.screen.common.showToast

import org.mz.mzdkplayer.ui.screen.common.PortInput
import org.mz.mzdkplayer.ui.screen.common.TvTextField
import org.mz.mzdkplayer.ui.screen.common.ConnectionFormCard
import org.mz.mzdkplayer.ui.screen.common.ConnectionStatusPill
import org.mz.mzdkplayer.ui.screen.common.connectionStatusColor

import org.mz.mzdkplayer.viewmodel.SMBConViewModel
import org.mz.mzdkplayer.viewmodel.SMBConfig

import org.mz.mzdkplayer.viewmodel.SMBListViewModel
import org.mz.mzdkplayer.ui.screen.common.MyIconButton
import org.mz.mzdkplayer.ui.screen.common.RemoteInputQRPanel
import org.mz.mzdkplayer.ui.screen.common.fillFromRemote
import java.util.UUID

/**
 * SMB连接界面
 */
@Composable

fun SMBConScreen(
    mainNavController: NavHostController,
    connectionId: String? = null,
    smbListViewModel: SMBListViewModel = viewModel()
) {
    val viewModel: SMBConViewModel = viewModel()
    // 编辑模式：连接列表带 connId 进入时，用已有连接回填表单
    val editingConnection = remember(connectionId) {
        connectionId?.let { smbListViewModel.getConnectionById(it) }
    }
    val ipField = remember(connectionId) { TextFieldState(editingConnection?.ip ?: "192.168.1.2") }
    val portField = remember(connectionId) { TextFieldState(editingConnection?.port?.toString().orEmpty()) }
    val usernameField = remember(connectionId) { TextFieldState(editingConnection?.username ?: "") }
    val passwordField = remember(connectionId) { TextFieldState(editingConnection?.password ?: "") }
    val shareNameField = remember(connectionId) { TextFieldState(editingConnection?.shareName ?: "") }
    val aliasNameField = remember(connectionId) { TextFieldState(editingConnection?.name ?: "电影") }
    val keyboardController = LocalSoftwareKeyboardController.current
    val connectionStatus by viewModel.connectionStatus.collectAsState()
    val fileList by viewModel.fileList.collectAsState()
    //val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current

    fun readConfig(): SMBConfig? {
        val smbPort = FileBrowserLogic.parseSmbPort(portField.text.toString())
        if (smbPort == null) {
            showToast(context, context.getString(R.string.ui_label_smb_port_invalid))
            return null
        }
        val server = ipField.text.toString().trim()
        val share = FileBrowserLogic.normalizeSmbShareName(shareNameField.text.toString())
        if (!Tools.validateSMBConnectionParams(server, share, aliasNameField.text.toString())) return null
        return SMBConfig(server, share, "/", usernameField.text.toString(), passwordField.text.toString(), smbPort)
    }

    // 检查是否已连接
    val isConnected = connectionStatus is FileConnectionStatus.Connected ||
            connectionStatus is FileConnectionStatus.FilesLoaded ||
            connectionStatus is FileConnectionStatus.LoadingFile

    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxHeight()
                .fillMaxWidth(0.5f) // 明确指定占一半宽度
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        )
        {
            ConnectionStatusPill(
                text = stringResource(R.string.ui_label_smb_connection_status, connectionStatus.toString()),
                color = connectionStatusColor(connectionStatus),
            )

            ConnectionFormCard(title = stringResource(R.string.ui_label_smb_file_sharing)) {
                TvTextField(
                    state = ipField,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.ui_label_server_address),
                    placeholder = stringResource(R.string.ui_label_ip_address_example),
                )

                TvTextField(
                    state = portField,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.ui_label_smb_port),
                    isError = FileBrowserLogic.parseSmbPort(portField.text.toString()) == null,
                    inputTransformation = PortInput,
                )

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
                    state = shareNameField,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.ui_label_smb_share_name),
                )

                TvTextField(
                    state = aliasNameField,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.ui_label_connection_alias),
                    placeholder = stringResource(R.string.ui_label_unnamed_smb_connection),
                )
            }

            // 测试与保存并排一行：矮屏（960×540dp）下少占一行高度
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MyIconButton(
                    text = stringResource(R.string.ui_label_test_connection),
                    icon = R.drawable.check24dp,
                    modifier = Modifier.weight(1f),
                    enabled = true,
                    onClick = {
                        val connectionConfig = readConfig() ?: return@MyIconButton
                        viewModel.connectToSMB(connectionConfig, test = true)
                    },
                )

                MyIconButton(
                    text = stringResource(R.string.ui_label_save_connection),
                    icon = R.drawable.save24dp,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val connectionConfig = readConfig() ?: return@MyIconButton

                        val connection = SMBConnection(
                            id = editingConnection?.id ?: UUID.randomUUID().toString(),
                            name = aliasNameField.text.toString().ifBlank { context.getString(R.string.ui_label_unnamed_smb_connection) },
                            ip = connectionConfig.server,
                            username = connectionConfig.username,
                            password = connectionConfig.password,
                            shareName = connectionConfig.share,
                            port = connectionConfig.port,
                        )

                        val tested = connectionStatus is FileConnectionStatus.FilesLoaded &&
                            viewModel.isConnectedTo(connectionConfig)
                        val editing = editingConnection
                        if (editing != null) {
                            // 编辑模式：只改了别名这类非连接信息时，不必重新测试连接
                            val networkChanged = connectionConfig.server != editing.ip ||
                                    connectionConfig.port != editing.effectivePort ||
                                    connectionConfig.username != editing.username ||
                                    connectionConfig.password != editing.password ||
                                    connectionConfig.share != editing.shareName
                            if (networkChanged && !tested) {
                                showToast(context, context.getString(R.string.ui_label_save_after_successful_connection))
                                return@MyIconButton
                            }
                            smbListViewModel.updateConnection(connection)
                            showToast(context, context.getString(R.string.ui_label_connection_saved))
                            mainNavController.popBackStack()
                        } else if (tested) {
                            if (smbListViewModel.addConnection(connection)) {
                                showToast(context, context.getString(R.string.ui_label_added_successfully))
                            } else {
                                showToast(
                                    context,
                                    context.getString(R.string.ui_label_save_failed_connection_exists)
                                )
                            }
                        } else {
                            showToast(context, context.getString(R.string.ui_label_save_after_successful_connection))
                        }
                    },
                )
            }

            MyIconButton(
                text = stringResource(R.string.ui_label_disconnect),
                icon = R.drawable.linkoff24dp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    keyboardController?.hide()
                    Log.i("SMBCON", "断开连接")
                    viewModel.disconnectSMB()
                },
            )


        }
        Column(
            modifier = Modifier.weight(1f),
        ) {
            if (isConnected && fileList.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                ) {

                    itemsIndexed(fileList) { index, fileName ->
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clickable {

                                }
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = fileName.name,
                                modifier = Modifier.fillMaxWidth(),
                                color = Color.White,
                                fontSize = 20.sp,

                                )

                        }
                    }
                }
            } else {
                // 2. 未连接：显示扫码组件
                RemoteInputQRPanel(includePort = true) { config ->
                    ipField.fillFromRemote(config.ip)
                    config.port?.let { portField.setTextAndPlaceCursorAtEnd(it) }
                    usernameField.fillFromRemote(config.username)
                    passwordField.fillFromRemote(config.password)
                    shareNameField.fillFromRemote(config.shareName)
                    aliasNameField.fillFromRemote(config.aliasName)
                }
            }
        }
    }
}

