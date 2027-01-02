package org.mz.mzdkplayer.ui.videoplayer.components

import com.kuaishou.akdanmaku.DanmakuConfig
import com.kuaishou.akdanmaku.data.DanmakuItem
import com.kuaishou.akdanmaku.data.DanmakuItemData
import com.kuaishou.akdanmaku.ecs.component.filter.DanmakuDataFilter
import com.kuaishou.akdanmaku.ecs.component.filter.DanmakuFilters
import com.kuaishou.akdanmaku.utils.DanmakuTimer
import org.mz.mzdkplayer.data.model.DanmakuSettings
import org.mz.mzdkplayer.data.model.DanmakuType

// seekTo 会截断负数。给原始弹幕和时钟加同一个起点，片头延后时仍能完整等待。
internal val danmakuOriginMs = DanmakuSettings.TIME_OFFSET_RANGE_MS.last.toLong()

internal fun danmakuClockMs(videoMs: Long, offsetMs: Int): Long =
    danmakuOriginMs + videoMs.coerceAtLeast(0L) - offsetMs

internal fun rollingDurationMs(normalDurationMs: Long, speedPercent: Int): Long =
    normalDurationMs * 100 / speedPercent.coerceIn(DanmakuSettings.SCROLL_SPEED_RANGE)

private const val REPEAT_WINDOW_MS = 10_000L

// 先屏蔽类型和词，再按出现时间保留首条。结果只取决于原始时间轴，回退重播时不会误屏蔽。
internal fun hiddenDanmaku(
    items: List<DanmakuItemData>,
    settings: DanmakuSettings,
): Set<DanmakuItemData> {
    if (settings.selectedTypes.isEmpty() && settings.blockedWords.isEmpty() && !settings.mergeDuplicates) {
        return emptySet()
    }
    val blockedTypes = DanmakuType.entries.filter { it.getDisplayName() in settings.selectedTypes }
    val hideColor = DanmakuType.COLORFUL in blockedTypes
    val modes = blockedTypes.filterNot { it == DanmakuType.COLORFUL }.map { it.getTypeValue() }
    val lastShown = if (settings.mergeDuplicates) mutableMapOf<String, Long>() else null
    val ordered = if (lastShown == null) items else items.sortedBy { it.position }
    return buildSet {
        for (item in ordered) {
            if (item.mode in modes ||
                (hideColor && (item.textColor and 0xFFFFFF) != 0xFFFFFF) ||
                settings.blockedWords.any { item.content.contains(it, ignoreCase = true) }
            ) {
                add(item)
            } else if (lastShown != null) {
                val text = item.content.trim()
                val previous = lastShown[text]
                if (previous != null && item.position - previous < REPEAT_WINDOW_MS) {
                    add(item)
                } else {
                    lastShown[text] = item.position
                }
            }
        }
    }
}

// 渲染线程只查集合，避免在绘制时反复做字符串匹配。
internal class TvDanmakuFilter : DanmakuDataFilter(DanmakuFilters.FILTER_TYPE_BLOCKED_TEXT) {
    // akdanmaku 只在过滤器数量改变时重读列表，必须复用同一个实例并整体替换匹配结果。
    @Volatile
    var hidden: Set<DanmakuItemData> = emptySet()

    override fun filter(item: DanmakuItem, timer: DanmakuTimer, config: DanmakuConfig): Boolean =
        item.data in hidden
}
