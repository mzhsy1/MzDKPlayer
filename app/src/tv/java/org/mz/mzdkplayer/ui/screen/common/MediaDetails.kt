package org.mz.mzdkplayer.ui.screen.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.tool.Tools.formatImageUrl

// 首屏内切换焦点时保留完整画面，只有目标超出视口时才滚动。
private object DetailScrollSpec : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        // 为焦点边框和电视过扫描留白，卡片较高时优先显示完整内容。
        val inset = minOf(containerSize * 0.05f, (containerSize - size).coerceAtLeast(0f) / 2)
        return super.calculateScrollDistance(offset - inset, size, containerSize - 2 * inset)
    }
}

@Composable
internal fun MediaDetails(
    backdropPath: String?,
    title: String,
    rating: Double,
    year: String?,
    genres: String,
    overview: String,
    playLabel: String,
    onPlayClick: () -> Unit,
    originalTitle: String? = null,
    information: @Composable () -> Unit
) {
    val titleFocus = remember { FocusRequester() }
    val summaryFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val hasSummary = overview.isNotBlank()
    var showSummary by remember { mutableStateOf(false) }
    var playFocused by remember { mutableStateOf(false) }

    DetailLayout(backdropPath, playFocused, information) {
        DetailAction(
            onClick = onPlayClick,
            modifier = Modifier
                .offset(x = (-8).dp)
                .focusRequester(titleFocus)
                .focusProperties { down = if (hasSummary) summaryFocus else playFocus }
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall.copy(
                    shadow = Shadow(Color.Black.copy(alpha = 0.8f), Offset(2f, 2f), 6f)
                ),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                color = Color.White
            )
        }
        if (!originalTitle.isNullOrBlank() && originalTitle != title) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = originalTitle,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.7f),
                fontStyle = FontStyle.Italic,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(12.dp))
        DetailMetadata(rating, year, genres)
        Spacer(Modifier.height(16.dp))
        if (hasSummary) {
            DetailAction(
                onClick = { showSummary = true },
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .focusRequester(summaryFocus)
                    .focusProperties {
                        up = titleFocus
                        down = playFocus
                    }
            ) {
                SummaryPreview(overview)
            }
        } else {
            Text(
                text = stringResource(R.string.ui_label_no_introduction_yet),
                color = Color.White.copy(alpha = 0.7f)
            )
        }
        Spacer(Modifier.height(20.dp))
        DetailPlayButton(
            text = playLabel,
            onClick = onPlayClick,
            focusRequester = playFocus,
            modifier = Modifier
                .width(210.dp)
                .focusProperties { up = if (hasSummary) summaryFocus else titleFocus }
                .onFocusChanged { playFocused = it.isFocused }
        )
    }

    if (showSummary) {
        FullDescriptionDialog(title, overview) { showSummary = false }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetailLayout(
    backdropPath: String?,
    playFocused: Boolean,
    information: @Composable () -> Unit,
    header: @Composable () -> Unit
) {
    var themeColor by remember(backdropPath) { mutableStateOf(Color(0xFF121212)) }
    val scroll = rememberScrollState()
    var headerHeight by remember { mutableIntStateOf(0) }

    // 从卡片返回时展示首屏。大字号下首屏可能超高，此时对齐底部，确保播放按钮可见。
    LaunchedEffect(playFocused, headerHeight, scroll.viewportSize) {
        if (playFocused && headerHeight > 0 && scroll.viewportSize > 0) {
            scroll.animateScrollTo((headerHeight - scroll.viewportSize).coerceAtLeast(0))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(themeColor)) {
        val viewportHeight = maxHeight
        ImmersiveBackdrop(
            imageUrl = backdropPath?.takeIf { it.isNotEmpty() }?.let { formatImageUrl(it, "w1280") },
            themeColor = themeColor,
            onThemeColorExtracted = { themeColor = it }
        )

        // 仅有首屏和几张信息卡。让播放按钮始终在组合中，便于从下方或播放器返回。
        CompositionLocalProvider(LocalBringIntoViewSpec provides DetailScrollSpec) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Box(
                    Modifier.fillMaxWidth()
                        .heightIn(min = viewportHeight)
                        .onSizeChanged { headerHeight = it.height }
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .heightIn(min = 355.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, themeColor.copy(alpha = 0.8f), themeColor)
                                )
                            )
                            .padding(start = 56.dp, end = 56.dp, bottom = 32.dp)
                    ) {
                        header()
                    }
                    Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)) {
                        AnimatedDownArrow()
                    }
                }

                Column(
                    Modifier.fillMaxWidth()
                        .background(themeColor)
                        .padding(horizontal = 56.dp, vertical = 24.dp)
                ) {
                    information()
                    Spacer(Modifier.height(100.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailAction(
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(10.dp)),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            focusedContainerColor = Color.White.copy(alpha = 0.1f),
            pressedContainerColor = Color.White.copy(alpha = 0.18f)
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)))
        )
    ) { content() }
}

@Composable
private fun DetailMetadata(rating: Double, year: String?, genres: String) {
    DetailMetaRow {
        DetailRatingBadge(String.format(LocalLocale.current.platformLocale, "TMDB %.1f", rating))
        if (!year.isNullOrEmpty()) {
            Text(
                text = year,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (genres.isNotEmpty()) {
            Text(text = "•", color = Color.White.copy(alpha = 0.4f))
            Text(
                text = genres,
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SummaryPreview(overview: String) {
    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
        Text(
            text = overview,
            style = MaterialTheme.typography.bodyLarge.copy(
                shadow = Shadow(color = Color.Black.copy(alpha = 0.7f), blurRadius = 6f)
            ),
            color = Color.White.copy(alpha = 0.92f),
            lineHeight = 24.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(R.string.ui_label_press_ok_for_full_summary),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun DetailPlayButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() }
) {
    MyIconButton(
        text = text,
        icon = R.drawable.baseline_play_arrow_24,
        modifier = modifier.focusRequester(focusRequester),
        onClick = onClick
    )
    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
}

@Composable
internal fun DetailLoading(message: String, onPlayClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LoadingScreenWithSub(
            text = message,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.7f),
            subtitle = stringResource(R.string.ui_label_tip_hide_details_page_in_settings)
        )
        Spacer(Modifier.height(16.dp))
        DetailPlayButton(stringResource(R.string.ui_label_play_now), onPlayClick)
    }
}

@Composable
internal fun DetailError(message: String, onPlayClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message, color = Color.White, maxLines = 4, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(16.dp))
        DetailPlayButton(stringResource(R.string.ui_label_try_direct_play), onPlayClick)
    }
}

@Composable
private fun AnimatedDownArrow() {
    val infiniteTransition = rememberInfiniteTransition(label = "arrow")
    val dy by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ), label = "arrowOffset"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.offset(y = dy.dp)
    ) {
        Text(
            text = stringResource(R.string.ui_label_more_information),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.5f)
        )
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.5f),
            modifier = Modifier.size(32.dp)
        )
    }
}

@Composable
internal fun FileInformationSection(
    fileName: String,
    dataSourceType: String,
    connectionName: String
) {
    DetailPanel {
        DetailPanelTitle(text = stringResource(R.string.ui_label_media_source_file))
        Spacer(modifier = Modifier.height(20.dp))

        DetailInfoRow(
            label = stringResource(R.string.ui_label_file_name),
            value = fileName,
            labelWidth = 88.dp
        )
        Spacer(modifier = Modifier.height(12.dp))
        DetailInfoRow(
            label = stringResource(R.string.ui_label_data_source),
            value = dataSourceType,
            labelWidth = 88.dp
        )
        if (connectionName.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            DetailInfoRow(
                label = stringResource(R.string.ui_label_connection_name),
                value = connectionName,
                labelWidth = 88.dp
            )
        }
    }
}

@Composable
internal fun FullDescriptionDialog(
    title: String,
    overview: String,
    onDismiss: () -> Unit
) {
    TvDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.fillMaxSize().padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(36.dp)
                .fillMaxSize()
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            // 标题下的强调线
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(DetailAccentGold)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 滚动文本区域
            val scrollState = rememberScrollState()
            val coroutineScope = rememberCoroutineScope()
            val textFocus = remember { FocusRequester() }
            val closeFocus = remember { FocusRequester() }
            val scrollable = scrollState.maxValue > 0
            LaunchedEffect(scrollState.viewportSize, scrollable) {
                if (scrollState.viewportSize > 0) {
                    if (scrollable) textFocus.requestFocus() else closeFocus.requestFocus()
                }
            }
            var isFocused by remember { mutableStateOf(false) }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .border(
                        width = if (isFocused) 2.dp else 0.dp,
                        color = if (isFocused) Color.White.copy(alpha = 0.5f) else Color.Transparent,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .focusRequester(textFocus)
                    .focusProperties { down = closeFocus }
                    .onFocusChanged { isFocused = it.isFocused }
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val step = scrollState.viewportSize / 2f
                        val distance = when {
                            event.key == Key.DirectionDown && scrollState.canScrollForward -> step
                            event.key == Key.DirectionUp && scrollState.canScrollBackward -> -step
                            else -> return@onPreviewKeyEvent false
                        }
                        coroutineScope.launch { scrollState.animateScrollBy(distance) }
                        true
                    }
                    .focusable(enabled = scrollable)
                    .verticalScroll(scrollState)
                    .padding(8.dp)
            ) {
                Text(
                    text = overview,
                    style = MaterialTheme.typography.bodyLarge,
                    color = LocalContentColor.current.copy(alpha = 0.85f),
                    lineHeight = 34.sp,
                    fontSize = 18.sp
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                MyIconButton(
                    text = stringResource(R.string.ui_label_close),
                    icon = R.drawable.baseline_close_24,
                    modifier = Modifier
                        .width(140.dp)
                        .focusRequester(closeFocus)
                        .focusProperties { if (scrollable) up = textFocus },
                    onClick = onDismiss
                )
            }
        }
    }
}
