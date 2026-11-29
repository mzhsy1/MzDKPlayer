package org.mz.mzdkplayer.ui.screen.webdavfile

import android.annotation.SuppressLint
import android.util.Log
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import org.mz.mzdkplayer.tool.Tools.toBase64
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.RecentConnection
import org.mz.mzdkplayer.data.repository.RecentConnectionRepository
import org.mz.mzdkplayer.ui.screen.common.ConListAccent
import org.mz.mzdkplayer.ui.screen.common.ConOpPanel
import org.mz.mzdkplayer.ui.screen.common.ConnectionCard
import org.mz.mzdkplayer.ui.screen.common.ConnectionCardInfo
import org.mz.mzdkplayer.ui.screen.common.ConnectionListEmpty
import org.mz.mzdkplayer.ui.screen.common.ConnectionListTitle
import org.mz.mzdkplayer.ui.screen.common.DeleteConfirmDialog
import org.mz.mzdkplayer.ui.screen.common.FCLMainTitle
import org.mz.mzdkplayer.viewmodel.WebDavListViewModel // 使用新的 ViewModel
import java.net.URLEncoder

/**
 * WebDav连接列表屏幕
 */
@SuppressLint("StateFlowValueCalledInComposition")
@Composable
fun WebDavConListScreen(
    mainNavController: NavHostController,
    webDavListViewModel: WebDavListViewModel
) {
    // 使用 WebDavListViewModel
    //val webDavListViewModel: WebDavListViewModel = viewModel()
    val connections by webDavListViewModel.connections.collectAsState()
    val isOPanelShow by webDavListViewModel.isOPanelShow.collectAsState()
    LaunchedEffect(isOPanelShow) {
        Log.d("WebDavList", "isOPanelShow changed: $isOPanelShow")
    }
    val panelFocusRequester = remember { FocusRequester() }
    val listFocusRequester = remember { FocusRequester() }
    val selectedIndex by webDavListViewModel.selectedIndex.collectAsState()
    val selectedId by webDavListViewModel.selectedId.collectAsState()
    val listState = rememberLazyListState()
    // 专门用来控制删除弹窗的状态
    var showDeleteDialog by remember { mutableStateOf(false) }
    // 焦点管理：面板显示/隐藏时切换焦点
    LaunchedEffect(isOPanelShow) {
        if (isOPanelShow) {
            panelFocusRequester.requestFocus()
        } else {
            listFocusRequester.requestFocus()
        }
    }
    // 当操作面板显示时，按下返回键隐藏面板
    BackHandler(enabled = isOPanelShow) {
        webDavListViewModel.closeOPanel()
    }
    // 面板关闭时，如果之前有选中项，则滚动到该项并请求焦点
    LaunchedEffect(isOPanelShow) {
        if (!isOPanelShow && selectedIndex != -1) {
            listState.animateScrollToItem(selectedIndex)
            // ConnectionCard 内部的 LaunchedEffect 会处理焦点请求
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .padding()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF141419), Color(0xFF0E0E12))
                    )
                )
        ) {
            // 标题
            FCLMainTitle(
                mainNavController = mainNavController,
                titleText = stringResource(R.string.ui_label_webdav_file_sharing),
                addTargetRouter = "WebDavConScreen",
                protocolIconRes = R.drawable.svgwebdavsvg,
                accentColor = ConListAccent.webDav
            )
            // ====== 内容区域m ======
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                if (connections.isEmpty()) {
                    // 空状态
                    ConnectionListEmpty(
                        poolText = "WebDav",
                        protocolIconRes = R.drawable.svgwebdavsvg,
                        accentColor = ConListAccent.webDav,
                        onAddClick = { mainNavController.navigate("WebDavConScreen") }
                    )
                } else {
                    // 连接列表标题
                    ConnectionListTitle(connections.size, ConListAccent.webDav)
                    // 连接卡片列表
                    LazyColumn(
                        state = listState,
                        modifier  = Modifier
                            .weight(1f)
                            .padding(top = 16.dp)
                            .focusRequester(listFocusRequester),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(connections) { index, conn ->
                            ConnectionCard(
                                modifier = Modifier.onKeyEvent { keyEvent ->
                                    // 检查是否是菜单键 (Key.Menu)
                                    if (keyEvent.key == Key.Menu) {
                                        if (!isOPanelShow) {
                                            webDavListViewModel.openOPlane()
                                            webDavListViewModel.setSelectedIndex(index)
                                            webDavListViewModel.setSelectedId(conn.id)
                                        }
                                        true // 表示已处理
                                    } else {
                                        // 检查原生键码
                                        when (keyEvent.nativeKeyEvent.keyCode) {
                                            KeyEvent.KEYCODE_MENU -> {
                                                if (!isOPanelShow) {
                                                    webDavListViewModel.openOPlane()
                                                    webDavListViewModel.setSelectedIndex(index)
                                                    webDavListViewModel.setSelectedId(conn.id)
                                                }
                                                true // 消费事件
                                            }

                                            else -> false
                                        }
                                    }
                                },
                                index = index,
                                connectionCardInfo = ConnectionCardInfo(
                                    name = conn.name ?: "--",
                                    address = conn.baseUrl ?: "--",
                                    shareName = "--",
                                    username = conn.username ?: "--",
                                ),
                                onClick = {
                                    // 构建带认证信息的 URL 用于导航
                                    // 注意：在实际应用中，直接在 URL 中暴露密码可能不安全。
                                    val authPart =
                                        if (conn.username?.isNotBlank() == true && conn.password?.isNotBlank() == true) {
                                            "${conn.username}:${conn.password}@"
                                        } else {
                                            ""
                                        }
                                    // 假设 baseUrl 已经是完整的路径 (e.g., https://example.com/webdav/)
                                    // 如果 baseUrl 不包含协议，需要预先添加
                                    val fullUrl = if (conn.baseUrl?.startsWith("http") ?: true) {
                                        conn.baseUrl
                                    } else {
                                        "http://$authPart${conn.baseUrl}" // 或 https，根据实际情况
                                    }

                                    try {
                                        val encodedUrl = (fullUrl ?: "").toBase64()
                                        val encodedUsername = (conn.username ?: "").toBase64()
                                        val encodedPassword = (conn.password ?: "").toBase64()
                                        val encodedName = (conn.name ?: "").toBase64()
                                        Log.d(
                                            "WebDavList",
                                            "Navigating to WebDavFileListScreen with URL: $encodedUrl"
                                        )
                                        val route =
                                            "WebDavFileListScreen/$encodedUrl/$encodedUsername/$encodedPassword/$encodedName"
                                        // 记进主页的「最近访问的连接」
                                        RecentConnectionRepository.record(
                                            type = RecentConnection.TYPE_WEBDAV,
                                            name = conn.name.orEmpty(),
                                            route = route
                                        )
                                        mainNavController.navigate(route)
                                    } catch (e: Exception) {
                                        Log.e("WebDavList", "Error encoding URL: ${e.message}")

                                    }
                                },
                                onDelete = { /* 删除逻辑通常在 ViewModel 或操作面板中处理 */ },
                                onLogClick = {
                                    webDavListViewModel.openOPlane()
                                    webDavListViewModel.setSelectedIndex(index)
                                    webDavListViewModel.setSelectedId(conn.id)
                                    Log.d(
                                        "WebDavList",
                                        "Operation panel opened for index: $index, id: ${conn.id}"
                                    )
                                },
                                isSelected = webDavListViewModel.selectedIndex.value == index && !isOPanelShow,
                                isOPanelShow = isOPanelShow,
                                selectedIndex = webDavListViewModel.selectedIndex.value,
                                accentColor = ConListAccent.webDav,
                                protocolIconRes = R.drawable.svgwebdavsvg,
                                protocolLabel = "WebDAV"
                            )
                        }
                    }
                }
            }
        }
        // 半透明背景遮罩层，当操作面板显示时出现
        if (isOPanelShow) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color = Color.Black.copy(alpha = 0.35f))
                    .clickable(enabled = false) {} // 拦截背景点击
            )
        }
        // 操作面板（右侧弹出）
        ConOpPanel(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 30.dp),
            isOPanelShow,
            panelFocusRequester,
            onClickForDel = {
                Log.d("selectedId",selectedId)
                showDeleteDialog = true
                webDavListViewModel.closeOPanel()
            },
            onClickForEdit = {
                webDavListViewModel.closeOPanel()
                mainNavController.navigate("WebDavConScreen?connId=$selectedId")
            },
            onClickForCancel = {
                webDavListViewModel.closeOPanel()
            },
            accentColor = ConListAccent.webDav,
            protocolLabel = "WebDAV")

        // 把弹窗挂载在最外层，保证它不会随着面板的消失而消失
        if (showDeleteDialog) {
            DeleteConfirmDialog(
                title = stringResource(R.string.ui_label_delete_connection),
                message = stringResource(R.string.ui_label_delete_connection_confirm, "WebDAV"),
                onConfirm = {
                    // 点击确认后，才真正执行删除操作
                    // 这里的 selectedId 需要根据你父组件的逻辑传过来
                    Log.d("selectedId",selectedId)
                    webDavListViewModel.deleteConnection(selectedId)
                    showDeleteDialog = false


                },
                onDismiss = {
                    // 关闭弹窗
                    showDeleteDialog = false
                }
            )
        }
    }
}
