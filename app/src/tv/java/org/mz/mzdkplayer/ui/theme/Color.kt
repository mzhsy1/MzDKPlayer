package org.mz.mzdkplayer.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ButtonColors
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChipDefaults
import androidx.tv.material3.ListItemColors
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.SelectableChipColors
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.TabColors
import androidx.tv.material3.TabDefaults

/** 侧栏列表项、筛选标签和播放控件共用的 TV 状态色。 */
internal object TvListItemPalette {
    val container = Color(38, 38, 42)
    val content = Color(255, 248, 240)
    val selectedContainer = Color(220, 220, 220)
    val selectedContent = Color(80, 70, 60)
    val focusedContainer = Color(255, 250, 245)
    val focusedContent = selectedContent
    val focusedSelectedContainer = Color(255, 240, 200)
    val focusedSelectedContent = selectedContent
}

@Composable
internal fun tvDialogColors() = SurfaceDefaults.colors(
    containerColor = Color(0xFF1B1B21),
    contentColor = TvListItemPalette.content
)

@Composable
fun myIconButtonColor(accentColor: Color? = null, destructive: Boolean = false): ButtonColors {
    val foreground = Color(0xFF19181D)
    return ButtonDefaults.colors(
        containerColor = when {
            destructive -> Color(0xFF3B282D)
            accentColor != null -> accentColor
            else -> Color(0xFF303039)
        },
        contentColor = when {
            destructive -> Color(0xFFFFAEA9)
            accentColor != null -> foreground
            else -> TvListItemPalette.content
        },
        focusedContainerColor = TvListItemPalette.focusedContainer,
        focusedContentColor = if (destructive) Color(0xFFA22E32) else foreground,
        pressedContainerColor = if (destructive) Color(0xFFFFB6B2) else Color(0xFFDED9D3),
        pressedContentColor = foreground,
        disabledContainerColor = Color(0xFF26262E),
        disabledContentColor = Color(0xFF9797A3),
    )
}

/**
 * Home等ListItem颜色 OperationListItem
 */
@Composable
fun myListItemCoverColor(): ListItemColors {
    return ListItemDefaults.colors(
        containerColor = Color(32, 32, 32), // 保持深色背景
        contentColor = Color(255, 248, 240), // 暖白色替代纯白
        selectedContainerColor = Color(32, 32, 32), // 保持深色背景
        selectedContentColor = Color(255, 248, 240), // 暖白色
        focusedSelectedContentColor = Color(255, 248, 240), // 暖白色
        focusedSelectedContainerColor = Color(32, 32, 32), // 保持深色背景
        focusedContainerColor = Color(255, 250, 245), // 米白色替代纯白
        focusedContentColor = Color(0, 0, 0) // 纯黑
    )
}
/**
 * FileListScreen ListItem 颜色
 */
@Composable
fun MyFileListItemColor(): ListItemColors {
    return ListItemDefaults.colors(
        containerColor = Color(0xFF16161B), // 比纯黑略亮一档，行与行之间有边界
        contentColor = Color(255, 248, 240), // 暖白色替代纯白
        selectedContainerColor = Color(32, 32, 32), // 保持深色背景
        selectedContentColor = Color(255, 248, 240), // 暖白色
        focusedSelectedContentColor = Color(255, 248, 240), // 暖白色
        focusedSelectedContainerColor = Color(32, 32, 32), // 保持深色背景
        focusedContainerColor = Color(0xFFFFF6E5), // 与主页卡片、侧边栏一致的暖白
        focusedContentColor = Color(0xFF16151A) // 暖深灰替代纯黑
    )
}

/**
 * 主页侧边栏 ListItem 颜色
 */
@Composable
fun mySideListItemColor(): ListItemColors = ListItemDefaults.colors(
    containerColor = TvListItemPalette.container,
    contentColor = TvListItemPalette.content,
    selectedContainerColor = TvListItemPalette.selectedContainer,
    selectedContentColor = TvListItemPalette.selectedContent,
    focusedContainerColor = TvListItemPalette.focusedContainer,
    focusedContentColor = TvListItemPalette.focusedContent,
    focusedSelectedContainerColor = TvListItemPalette.focusedSelectedContainer,
    focusedSelectedContentColor = TvListItemPalette.focusedSelectedContent
)

/**
 * 创建与 mySideListItemColor 颜色风格一致的 SelectableChipColors。
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun mySideFilterChipColor(): SelectableChipColors {
    // 使用 FilterChipDefaults.colors() 构造器，并覆盖默认值
    return FilterChipDefaults.colors(
        // --- 1. 默认状态 (Default/Unselected) ---
        // 对应 ListItem 的 containerColor 和 contentColor
        containerColor = TvListItemPalette.container,
        contentColor = TvListItemPalette.content,

        // --- 2. 获得焦点状态 (Focused) ---
        // 对应 ListItem 的 focusedContainerColor 和 focusedContentColor
        focusedContainerColor = TvListItemPalette.focusedContainer,
        focusedContentColor = TvListItemPalette.focusedContent,

        // --- 3. 选中状态 (Selected/Unfocused) ---
        // 对应 ListItem 的 selectedContainerColor 和 selectedContentColor
        selectedContainerColor = TvListItemPalette.selectedContainer,
        selectedContentColor = TvListItemPalette.selectedContent,

        // --- 4. 获得焦点且选中状态 (FocusedSelected) ---
        // 对应 ListItem 的 focusedSelectedContainerColor 和 focusedSelectedContentColor
        focusedSelectedContainerColor = TvListItemPalette.focusedSelectedContainer,
        focusedSelectedContentColor = TvListItemPalette.focusedSelectedContent,

        // 按下时降低当前背景的不透明度
        pressedContainerColor = TvListItemPalette.container.copy(alpha = 0.8f),
        pressedContentColor = TvListItemPalette.content,

        pressedSelectedContainerColor = TvListItemPalette.selectedContainer.copy(alpha = 0.8f),
        pressedSelectedContentColor = TvListItemPalette.selectedContent,

        // --- 6. 禁用状态 (Disabled) ---
        // 通常遵循 Material Design 规范，使用更低的透明度
        disabledContainerColor = TvListItemPalette.container.copy(alpha = 0.4f),
        disabledContentColor = TvListItemPalette.content.copy(alpha = 0.4f),
    )
}
@Composable
fun MyTabColors(): TabColors {
    return TabDefaults.pillIndicatorTabColors(
        contentColor = Color(255, 248, 240),
        inactiveContentColor = Color(255, 248, 240),
        selectedContentColor = Color(255, 248, 240),
        focusedContentColor = Color(255, 248, 240),
        focusedSelectedContentColor = Color(255, 250, 245),

    )
}
