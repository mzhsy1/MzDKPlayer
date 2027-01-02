package org.mz.mzdkplayer.ui.screen.common

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItem
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.FileConnectionStatus
import org.mz.mzdkplayer.tool.Tools
import org.mz.mzdkplayer.tool.logic.FileBrowserLogic
import org.mz.mzdkplayer.tool.server.RemoteConfig
import org.mz.mzdkplayer.tool.server.RemoteProtocol
import org.mz.mzdkplayer.ui.theme.TvListItemPalette
import org.mz.mzdkplayer.ui.theme.mySideListItemColor

/** 直接使用各协议页面的编辑状态，扫码和遥控器输入共用同一份值。 */
internal class ConnectionFields(
    val server: TextFieldState,
    val alias: TextFieldState,
    val port: TextFieldState? = null,
    val share: TextFieldState? = null,
    val username: TextFieldState? = null,
    val password: TextFieldState? = null,
) {
    fun fill(protocol: RemoteProtocol, config: RemoteConfig) {
        server.fillFromRemote(config.ip)
        if (protocol == RemoteProtocol.SMB) {
            config.port?.let { port?.setTextAndPlaceCursorAtEnd(it) }
        } else {
            port?.fillFromRemote(config.port)
        }
        share?.fillFromRemote(config.shareName)
        username?.fillFromRemote(config.username)
        password?.fillFromRemote(config.password)
        alias.fillFromRemote(config.aliasName)
    }
}

private val RemoteProtocol.accent: Color
    get() = when (this) {
        RemoteProtocol.SMB -> ConListAccent.smb
        RemoteProtocol.FTP -> ConListAccent.ftp
        RemoteProtocol.NFS -> ConListAccent.nfs
        RemoteProtocol.WebDAV -> ConListAccent.webDav
        RemoteProtocol.HTTP -> ConListAccent.http
    }

private val RemoteProtocol.icon: Int
    get() = when (this) {
        RemoteProtocol.SMB -> R.drawable.smb
        RemoteProtocol.FTP -> R.drawable.ftp
        RemoteProtocol.NFS -> R.drawable.svgnfs
        RemoteProtocol.WebDAV -> R.drawable.svgwebdavsvg
        RemoteProtocol.HTTP -> R.drawable.svghttp
    }

private val panelShape = RoundedCornerShape(22.dp)
private val muted = Color(0xFFB3B3C2)
private val errorColor = Color(0xFFFF9A92)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ConnectionForm(
    protocol: RemoteProtocol,
    editing: Boolean,
    status: FileConnectionStatus,
    fields: ConnectionFields,
    onTest: () -> Unit,
    onSave: () -> Unit,
    onDisconnect: () -> Unit,
    files: List<T>,
    currentPath: String = "",
    file: @Composable (T) -> Unit,
) {
    val accent = protocol.accent
    val tint = lerp(accent, Color.White, 0.2f)
    val connected = status.isConnected
    // TV 悬浮键盘有时不报告底部高度，输入时把当前字段固定在面板顶部。
    val typing = WindowInsets.isImeVisible
    val backgroundAlpha = if (typing) 0.22f else 1f
    val firstField = remember { FocusRequester() }
    val testButton = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstField.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.085f).compositeOver(Color(0xFF121217)),
                        Color(0xFF101015),
                        Color(0xFF0C0C10),
                    )
                )
            )
            .padding(horizontal = 32.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ConnectionHeader(protocol, editing, status, typing)
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(
                modifier = Modifier
                    .weight(0.61f)
                    .fillMaxHeight()
                    .background(Color(0xFF191920), panelShape)
                    .border(1.dp, Color.White.copy(alpha = 0.085f), panelShape)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = if (typing) Arrangement.Top else Arrangement.spacedBy(
                        if (fields.port != null) 10.dp else 14.dp,
                        Alignment.CenterVertically,
                    ),
                ) {
                    ConnectionInputs(protocol, fields, firstField, testButton, tint, typing)
                    if (!typing && fields.port == null) {
                        val hint = when {
                            protocol == RemoteProtocol.WebDAV -> R.string.ui_hint_http_only_lan
                            !editing && !connected -> R.string.connection_test_hint
                            else -> null
                        }
                        if (hint != null) {
                            Row(
                                modifier = Modifier.padding(start = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(painterResource(R.drawable.info24dp), null, Modifier.size(16.dp), tint)
                                Text(stringResource(hint), color = muted, fontSize = 13.sp)
                            }
                        }
                    }
                }
                ConnectionActions(
                    status = status,
                    accent = accent,
                    primarySave = connected || editing,
                    testButton = testButton,
                    onTest = onTest,
                    onSave = onSave,
                    onDisconnect = onDisconnect,
                    modifier = Modifier.alpha(backgroundAlpha),
                )
            }
            ConnectionPreview(
                protocol = protocol,
                status = status,
                tint = tint,
                files = files,
                currentPath = currentPath,
                onReceive = { fields.fill(protocol, it) },
                modifier = Modifier.weight(0.39f).alpha(backgroundAlpha),
                file = file,
            )
        }
    }
}

private val FileConnectionStatus.isConnected: Boolean
    get() = this == FileConnectionStatus.FilesLoaded || this == FileConnectionStatus.Connected

@Composable
private fun ConnectionActions(
    status: FileConnectionStatus,
    accent: Color,
    primarySave: Boolean,
    testButton: FocusRequester,
    onTest: () -> Unit,
    onSave: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val action = Modifier.weight(1f).heightIn(min = 46.dp)
        MyIconButton(
            text = stringResource(R.string.ui_label_test_connection),
            icon = R.drawable.check24dp,
            modifier = action.focusRequester(testButton),
            accentColor = if (!primarySave) accent else null,
            enabled = status != FileConnectionStatus.Connecting,
            fillWidth = true,
            onClick = onTest,
        )
        MyIconButton(
            text = stringResource(R.string.ui_label_save_connection),
            icon = R.drawable.save24dp,
            modifier = action,
            accentColor = if (primarySave) accent else null,
            fillWidth = true,
            onClick = onSave,
        )
        if (status != FileConnectionStatus.Disconnected) {
            MyIconButton(
                text = stringResource(R.string.ui_label_disconnect),
                icon = R.drawable.linkoff24dp,
                modifier = action,
                destructive = true,
                fillWidth = true,
                onClick = {
                    testButton.requestFocus()
                    onDisconnect()
                },
            )
        }
    }
}

@Composable
private fun <T> ConnectionPreview(
    protocol: RemoteProtocol,
    status: FileConnectionStatus,
    tint: Color,
    files: List<T>,
    currentPath: String,
    onReceive: (RemoteConfig) -> Unit,
    modifier: Modifier = Modifier,
    file: @Composable (T) -> Unit,
) {
    val accent = protocol.accent
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(panelShape)
            .background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.115f).compositeOver(Color(0xFF1A1A20)), Color(0xFF191920))
                )
            )
            .border(1.dp, accent.copy(alpha = 0.22f), panelShape),
        contentAlignment = Alignment.Center,
    ) {
        // SMB 原有行为是在没有预览文件时保持扫码服务运行，方便修改后重试。
        when {
            status == FileConnectionStatus.Disconnected ||
                (protocol == RemoteProtocol.SMB && (!status.isConnected || files.isEmpty())) -> {
                RemoteInputQRPanel(
                    protocol = protocol,
                    accent = tint,
                    error = (status as? FileConnectionStatus.Error)?.message,
                    onReceiveConfig = onReceive,
                )
            }
            status is FileConnectionStatus.Error -> EmptyStateView(
                iconRes = R.drawable.error24,
                title = stringResource(R.string.connection_failed),
                description = status.message,
                accent = errorColor,
                compact = true,
            )
            !status.isConnected -> LoadingScreen(
                text = stringResource(
                    if (status == FileConnectionStatus.Connecting) R.string.ui_label_connecting
                    else R.string.ui_label_loading_in_progress
                ),
                modifier = Modifier.fillMaxWidth(),
                fontSize = 16,
                arcSize = 40,
                contentColor = tint,
            )
            else -> Column(Modifier.fillMaxSize().padding(16.dp)) {
                if (currentPath.isNotBlank()) {
                    Text(
                        stringResource(R.string.ui_label_current_path, currentPath),
                        style = MaterialTheme.typography.bodyMedium,
                        color = tint,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                if (files.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyStateView(
                            iconRes = R.drawable.baseline_folder_24,
                            title = stringResource(R.string.ui_label_directory_empty),
                            accent = tint,
                            compact = true,
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(files) { file(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionHeader(
    protocol: RemoteProtocol,
    editing: Boolean,
    status: FileConnectionStatus,
    typing: Boolean,
) {
    val accent = protocol.accent
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val tile = RoundedCornerShape(16.dp)
        Box(
            modifier = Modifier.size(52.dp)
                .background(accent.copy(alpha = 0.14f), tile)
                .border(1.dp, accent.copy(alpha = 0.38f), tile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(protocol.icon), null, Modifier.size(30.dp), accent)
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(if (editing) R.string.connection_edit else R.string.connection_new, protocol.name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = TvListItemPalette.content,
            )
            Text(
                stringResource(if (typing) R.string.connection_ime_hint else R.string.connection_controls),
                color = muted,
                fontSize = 13.sp,
            )
        }
        val (label, color) = when (status) {
            FileConnectionStatus.Disconnected -> R.string.connection_offline to Color(0xFFC1C1CE)
            FileConnectionStatus.Connecting -> R.string.ui_label_connecting to Color(0xFFFFCD80)
            FileConnectionStatus.LoadingFile -> R.string.ui_label_loading_in_progress to Color(0xFFFFCD80)
            FileConnectionStatus.Connected, FileConnectionStatus.FilesLoaded -> R.string.connection_online to Color(0xFF7BDCB0)
            is FileConnectionStatus.Error -> R.string.connection_failed to errorColor
        }
        Row(
            modifier = Modifier
                .background(color.copy(alpha = 0.1f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(7.dp).background(color, CircleShape))
            Text(stringResource(label), color = color, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun ConnectionInputs(
    protocol: RemoteProtocol,
    fields: ConnectionFields,
    firstField: FocusRequester,
    testButton: FocusRequester,
    accent: Color,
    typing: Boolean,
) {
    var activeField by remember { mutableStateOf<TextFieldState?>(null) }

    @Composable
    fun Field(
        state: TextFieldState,
        @StringRes label: Int,
        @DrawableRes icon: Int,
        example: String,
        modifier: Modifier = Modifier,
        invalid: Boolean = false,
    ) {
        // 正在编辑的 BasicTextField 保留在原来的组合位置，不切换焦点或复制密码。
        if (typing && activeField != null && activeField !== state) return
        TvTextField(
            state = state,
            modifier = modifier.onFocusChanged { if (it.isFocused) activeField = state },
            label = stringResource(label),
            leadingIcon = icon,
            placeholder = example,
            compact = fields.port != null && !typing,
            accentColor = accent,
            isError = invalid,
            isPassword = state === fields.password,
            inputTransformation = if (state === fields.port) PortInput else null,
        )
    }

    Field(
        state = fields.server,
        label = R.string.ui_label_server_address,
        icon = R.drawable.connection_server,
        modifier = Modifier.focusRequester(firstField),
        example = stringResource(R.string.connection_example, protocol.addressExample),
    )
    fields.port?.let { port ->
        val smb = protocol == RemoteProtocol.SMB
        val value = port.text.toString()
        val invalid = if (smb) FileBrowserLogic.parseSmbPort(value) == null
            else value.isNotEmpty() && value.toIntOrNull() !in 1..65535
        Field(
            state = port,
            label = R.string.connection_port,
            example = stringResource(R.string.connection_default_port, if (smb) FileBrowserLogic.DEFAULT_SMB_PORT else 21),
            icon = R.drawable.connection_port,
            invalid = invalid,
        )
    }
    fields.share?.let {
        val (label, example) = when (protocol) {
            RemoteProtocol.SMB -> R.string.ui_label_smb_share_name to "Movies"
            RemoteProtocol.NFS -> R.string.connection_export_path to "/volume1/media"
            RemoteProtocol.FTP -> R.string.connection_start_directory to "/movies"
            else -> R.string.ui_label_shared_directory to "/movies"
        }
        Field(it, label, R.drawable.connection_folder, stringResource(R.string.connection_example, example))
    }
    fields.username?.let {
        Field(it, R.string.ui_label_username, R.drawable.connection_user, stringResource(R.string.connection_user_hint))
    }
    fields.password?.let {
        Field(it, R.string.ui_label_password, R.drawable.connection_lock, stringResource(R.string.connection_password_hint))
    }
    Field(
        state = fields.alias,
        modifier = Modifier.focusProperties { down = testButton },
        label = R.string.ui_label_connection_alias,
        example = stringResource(R.string.connection_example, stringResource(R.string.connection_alias_example)),
        icon = R.drawable.connection_tag,
    )
}

@Composable
internal fun ConnectionFileRow(
    name: String,
    directory: Boolean,
    size: Long? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    ListItem(
        selected = false,
        enabled = enabled,
        onClick = onClick,
        colors = mySideListItemColor(),
        leadingContent = {
            Icon(
                painterResource(if (directory) R.drawable.connection_folder else R.drawable.baseline_insert_drive_file_24),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
        headlineContent = {
            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        trailingContent = if (!directory && size != null && size >= 0) {
            { Text(Tools.formatFileSize(size), fontSize = 12.sp) }
        } else null,
    )
}
