// File: HTTPLinkConListScreen.kt

package org.mz.mzdkplayer.ui.screen.httplink // 请根据你的实际包名修改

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
import org.mz.mzdkplayer.tool.Tools.toBase64
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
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
// --- 导入 HTTP 相关的模型和 ViewModel ---
import org.mz.mzdkplayer.ui.screen.common.ConnectionCard
import org.mz.mzdkplayer.ui.screen.common.ConnectionCardInfo
import org.mz.mzdkplayer.ui.screen.common.ConnectionListEmpty
import org.mz.mzdkplayer.ui.screen.common.ConnectionListTitle
import org.mz.mzdkplayer.ui.screen.common.DeleteConfirmDialog
import org.mz.mzdkplayer.ui.screen.common.FCLMainTitle
import org.mz.mzdkplayer.viewmodel.HTTPLinkListViewModel // 使用 HTTP ViewModel

import java.net.URLEncoder

/**
 * HTTP链接连接列表屏幕
 */
@SuppressLint("StateFlowValueCalledInComposition")
@Composable
fun HTTPLinkConListScreen(
    mainNavController: NavHostController,
    httpLinkListViewModel: HTTPLinkListViewModel
) {
    // 使用 HTTPLinkListViewModel
    //val httpLinkListViewModel: HTTPLinkListViewModel = viewModel()
    val connections by httpLinkListViewModel.connections.collectAsState()
    val isOPanelShow by httpLinkListViewModel.isOPanelShow.collectAsState()
    // isLongPressInProgress 可能未在此处直接使用，但保留以匹配原始逻辑结构
    val isLongPressInProgress by httpLinkListViewModel.isLongPressInProgress.collectAsState()

    LaunchedEffect(isOPanelShow) {
        Log.d("HTTPLinkList", "isOPanelShow changed: $isOPanelShow")
    }

    val panelFocusRequester = remember { FocusRequester() }
    val listFocusRequester = remember { FocusRequester() }
    val selectedIndex by httpLinkListViewModel.selectedIndex.collectAsState()
    val selectedId by httpLinkListViewModel.selectedId.collectAsState()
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
        httpLinkListViewModel.closeOPanel()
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
                titleText = stringResource(R.string.ui_label_nginx_file_sharing),
                addTargetRouter = "HTTPLinkConScreen",
                protocolIconRes = R.drawable.svghttp,
                accentColor = ConListAccent.http
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                if (connections.isEmpty()) {
                    // 空状态
                    ConnectionListEmpty(
                        poolText = "NGINX",
                        protocolIconRes = R.drawable.svghttp,
                        accentColor = ConListAccent.http,
                        onAddClick = { mainNavController.navigate("HTTPLinkConScreen") }
                    )
                } else {
                    // 连接列表标题
                    ConnectionListTitle(connections.size, ConListAccent.http)
                    // 链接卡片列表
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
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
                                            httpLinkListViewModel.openOPlane()
                                            httpLinkListViewModel.setSelectedIndex(index)
                                            httpLinkListViewModel.setSelectedId(conn.id)
                                        }
                                        true // 表示已处理
                                    } else {
                                        // 检查原生键码
                                        when (keyEvent.nativeKeyEvent.keyCode) {
                                            KeyEvent.KEYCODE_MENU -> {
                                                if (!isOPanelShow) {
                                                    httpLinkListViewModel.openOPlane()
                                                    httpLinkListViewModel.setSelectedIndex(index)
                                                    httpLinkListViewModel.setSelectedId(conn.id)
                                                }
                                                true // 消费事件
                                            }

                                            else -> false
                                        }
                                    }
                                },
                                index = index,
                                connectionCardInfo = ConnectionCardInfo(
                                    name = conn.name ?: "未知",
                                    address = conn.serverAddress ?: "未知",
                                    shareName = conn.shareName ?: "未知",
                                    username = "无",
                                ),
                                onClick = {
                                    // 构建用于导航到 HTTP 文件列表的参数
                                    try {
                                        val serverAddress = conn.serverAddress ?: ""
                                        val shareName = conn.shareName ?: ""
                                        val encodedSubPath = (serverAddress + shareName).toBase64()
                                        val encodedName = (conn.name ?: "").toBase64()

                                        Log.d(
                                            "HTTPLinkList",
                                            "Navigating to HTTPLinkFileListScreen with subPath: $encodedSubPath"
                                        )
                                        // 导航到 HTTP 文件列表屏幕，传递编码后的参数
                                        val route = "HTTPLinkFileListScreen/$encodedName/$encodedSubPath"
                                        // 记进主页的「最近访问的连接」
                                        RecentConnectionRepository.record(
                                            type = RecentConnection.TYPE_HTTP,
                                            name = conn.name.orEmpty(),
                                            route = route
                                        )
                                        mainNavController.navigate(route)
                                    } catch (e: Exception) {
                                        Log.e(
                                            "HTTPLinkList",
                                            "Error encoding navigation parameters: ${e.message}"
                                        )
                                        // 可以添加错误提示 UI
                                    }
                                },
                                onDelete = { /* 删除逻辑通常在 ViewModel 或操作面板中处理 */ },
                                onLogClick = {
                                    // 触发长按逻辑（尽管这里用的是 onClick，但可能是模拟长按或不同交互）
                                    httpLinkListViewModel.setIsLongPressInProgress(true)
                                    httpLinkListViewModel.openOPlane()
                                    httpLinkListViewModel.setSelectedIndex(index)
                                    httpLinkListViewModel.setSelectedId(conn.id)
                                    Log.d(
                                        "HTTPLinkList",
                                        "Operation panel opened for index: $index, id: ${conn.id}"
                                    )
                                    httpLinkListViewModel.setIsLongPressInProgress(false)
                                },
                                isSelected = httpLinkListViewModel.selectedIndex.value == index && !isOPanelShow,
                                isOPanelShow = isOPanelShow,
                                selectedIndex = httpLinkListViewModel.selectedIndex.value,
                                accentColor = ConListAccent.http,
                                protocolIconRes = R.drawable.svghttp,
                                protocolLabel = "HTTP"
                                )
                        }
                    }
                }
            }

        }

        // 半透明背景遮罩层，当操作面板显示时出现
        // （挪到外层 Box：原来嵌在内容 Column 里，一屏只盖得住标题栏以下的区域）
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
                showDeleteDialog = true
                Log.d("selectedId",selectedId)
                httpLinkListViewModel.closeOPanel()
            },
            onClickForEdit = {
                httpLinkListViewModel.closeOPanel()
                mainNavController.navigate("HTTPLinkConScreen?connId=$selectedId")
            },
            onClickForCancel = {
                httpLinkListViewModel.closeOPanel()
            },
            accentColor = ConListAccent.http,
            protocolLabel = "HTTP")

        // 把弹窗挂载在最外层，保证它不会随着面板的消失而消失
        if (showDeleteDialog) {
            DeleteConfirmDialog(
                title = stringResource(R.string.ui_label_delete_connection),
                message = stringResource(R.string.ui_label_delete_connection_confirm, "HTTP"),
                onConfirm = {
                    // 点击确认后，才真正执行删除操作
                    // 这里的 selectedId 需要根据你父组件的逻辑传过来
                    Log.d("selectedId",selectedId)
                    httpLinkListViewModel.deleteConnection(selectedId)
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




