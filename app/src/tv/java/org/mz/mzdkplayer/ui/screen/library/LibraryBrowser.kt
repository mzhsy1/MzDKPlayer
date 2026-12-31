package org.mz.mzdkplayer.ui.screen.library

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale
import androidx.navigation.NavController
import androidx.palette.graphics.Palette
import androidx.tv.material3.*
import coil3.BitmapImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.ui.common.MediaArtwork
import org.mz.mzdkplayer.ui.screen.common.ClassicCoverBackdrop
import org.mz.mzdkplayer.ui.screen.common.LibraryEmpty
import org.mz.mzdkplayer.ui.screen.common.LoadingScreen
import org.mz.mzdkplayer.ui.theme.LocalAdvancedVisualEffects
import org.mz.mzdkplayer.ui.theme.MyFileListItemColor

// 列表行只有文字，提前准备约两行并保留上一行，焦点移动后才加载左侧封面。
private val LibraryRowCache = LazyLayoutCacheWindow(ahead = 112.dp, behind = 56.dp)

/** 封面和背景复用同一次解码。只给前景留出侧栏和顶部标签的位置。 */
@Composable
internal fun <T> LibraryBrowser(
    tab: MediaLibraryTab,
    items: List<T>,
    itemUri: (T) -> String,
    artworkFor: (T) -> Any?,
    contentModifier: Modifier,
    homeNavController: NavController,
    loading: Boolean = false,
    preview: @Composable (T) -> Unit,
    row: @Composable (index: Int, modifier: Modifier) -> Unit
) {
    var focusedUri by rememberSaveable { mutableStateOf<String?>(null) }
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize()) {
            LibraryBackdrop(null, tab.accent)
            Box(contentModifier) {
                if (loading) {
                    LoadingScreen(text = stringResource(R.string.ui_label_loading), modifier = Modifier.fillMaxSize())
                } else {
                    LibraryEmpty(type = tab.key, navController = homeNavController)
                }
            }
        }
        return
    }

    // 只在数据更新或返回页面时按 URI 找回位置，遥控器滚动时直接用下标。
    var focusedIndex by remember(items) {
        val index = focusedUri?.let { uri -> items.indexOfFirst { itemUri(it) == uri } } ?: 0
        mutableIntStateOf(index.coerceAtLeast(0))
    }
    val focusedItem = items[focusedIndex]
    val artwork = artworkFor(focusedItem)
    val music = tab == MediaLibraryTab.MUSIC
    var cover by remember(artwork) { mutableStateOf<Bitmap?>(null) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = focusedIndex)
    val rowFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // 从详情或播放页返回时，焦点可能在当前可见范围之外。
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == focusedIndex }) {
            listState.scrollToItem(focusedIndex)
        }
        rowFocus.requestFocus()
    }

    Box(Modifier.fillMaxSize()) {
        LibraryBackdrop(cover, tab.accent)
        Row(
            modifier = contentModifier.fillMaxSize().padding(horizontal = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(0.4f)
                    .padding(top = 68.dp, bottom = 32.dp, end = if (music) 64.dp else 44.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (music) 0.9f else 1f)
                        .aspectRatio(if (music) 1f else 16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.07f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (cover == null) {
                        Icon(
                            painter = painterResource(if (music) R.drawable.baseline_music_note_24 else tab.iconRes),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxSize(0.42f)
                        )
                    }
                    MediaArtwork(
                        model = artwork,
                        allowHardware = false,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = { state ->
                            cover = (state.result.image as? BitmapImage)?.bitmap
                        }
                    )
                }
                Spacer(Modifier.height(if (music) 28.dp else 18.dp))
                preview(focusedItem)
            }

            LazyColumn(
                state = listState,
                cacheWindow = LibraryRowCache,
                modifier = Modifier.weight(0.6f).padding(top = 64.dp, bottom = 28.dp)
                    .focusRestorer(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(count = items.size, key = { itemUri(items[it]) }, contentType = { tab }) { index ->
                    val modifier = if (index == focusedIndex) Modifier.focusRequester(rowFocus) else Modifier
                    row(index, modifier.onFocusChanged {
                        if (it.isFocused) {
                            focusedIndex = index
                            focusedUri = itemUri(items[index])
                        }
                    })
                }
            }
        }
    }
}

/** 三个分页的列表共用编号、标题、补充信息和焦点样式。 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun LibraryListItem(
    index: Int,
    title: String,
    subtitle: String?,
    trailing: String?,
    modifier: Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    ListItem(
        selected = false,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.fillMaxWidth(),
        colors = MyFileListItemColor(),
        shape = ListItemDefaults.shape(RoundedCornerShape(8.dp)),
        leadingContent = {
            Text(
                text = String.format(LocalLocale.current.platformLocale, "%02d", index + 1),
                style = MaterialTheme.typography.labelMedium,
                color = LocalContentColor.current.copy(alpha = 0.58f)
            )
        },
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalContentColor.current.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp).widthIn(max = 132.dp)
                    )
                }
            }
        },
        trailingContent = {
            if (!trailing.isNullOrBlank()) {
                Text(text = trailing, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    )
}

@Composable
internal fun LibraryBackdrop(cover: Bitmap?, accent: Color) {
    if (!LocalAdvancedVisualEffects.current) {
        ClassicCoverBackdrop(cover)
        return
    }
    val thumbnail = remember(cover) { cover?.scale(48, 48) }
    Box(
        Modifier.fillMaxSize().background(
            Brush.linearGradient(listOf(Color(0xFF473840), Color(0xFF262637), Color(0xFF17232C)))
        )
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            LibraryColorGradient(thumbnail, accent)
        } else {
            // 沿用音乐库的逐级缩小、插值放大效果，不需要额外的全屏模糊层。
            val backdrop = remember(thumbnail) { thumbnail?.scale(24, 24)?.scale(12, 12)?.asImageBitmap() }
            val tint = remember {
                ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.35f) })
            }
            Crossfade(backdrop, animationSpec = tween(550), label = "Library cover") { bitmap ->
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High,
                        colorFilter = tint,
                        alpha = 0.68f,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        // 边缘压暗以衬托侧栏和列表，底部保留封面色。
        Box(
            Modifier.matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color(0x800B0910), 0.26f to Color.Transparent,
                        0.62f to Color(0x330B0910), 1f to Color(0x6B0B0910)
                    )
                )
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x700B0910), 0.3f to Color(0x260B0910),
                        0.68f to Color(0x8C0B0910), 1f to Color(0xC90B0910)
                    )
                )
        )
    }
}

/** Android 12 以下只画两层柔光渐变，避免放大封面的细节干扰文字。 */
@Composable
private fun LibraryColorGradient(cover: Bitmap?, accent: Color) {
    val palette by produceState<Palette?>(null, cover) {
        value = cover?.let {
            withContext(Dispatchers.Default) { Palette.from(it).maximumColorCount(8).generate() }
        }
    }
    val vibrant = palette?.vibrantSwatch ?: palette?.lightVibrantSwatch
    val primary = vibrant?.let { Color(it.rgb) }
        ?: palette?.dominantSwatch?.let { lerp(accent, Color(it.rgb), 0.55f) }
        ?: accent
    val secondary = palette?.mutedSwatch ?: palette?.darkVibrantSwatch
    val left by animateColorAsState(primary, tween(550), label = "Preview glow")
    val right by animateColorAsState(
        secondary?.let { Color(it.rgb) } ?: Color(0xFF7587BA), tween(550), label = "List glow"
    )
    Spacer(Modifier.fillMaxSize().drawWithCache {
        val glow = Brush.radialGradient(
            listOf(left.copy(alpha = 0.72f), Color.Transparent),
            center = Offset(size.width * 0.26f, size.height * 0.32f),
            radius = size.width * 0.56f
        )
        val edge = Brush.radialGradient(
            listOf(right.copy(alpha = 0.48f), Color.Transparent),
            center = Offset(size.width * 0.93f, size.height * 0.15f),
            radius = size.width * 0.62f
        )
        onDrawBehind {
            drawRect(glow)
            drawRect(edge)
        }
    })
}
