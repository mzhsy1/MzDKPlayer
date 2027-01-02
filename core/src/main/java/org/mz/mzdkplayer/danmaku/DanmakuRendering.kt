package org.mz.mzdkplayer.danmaku

import com.kuaishou.akdanmaku.DanmakuConfig
import com.kuaishou.akdanmaku.data.DanmakuItemData
import com.kuaishou.akdanmaku.ext.RETAINER_BILIBILI
import com.kuaishou.akdanmaku.ui.DanmakuPlayer
import org.mz.mzdkplayer.data.model.DanmakuScreenRatio
import org.mz.mzdkplayer.data.model.DanmakuSettings
import org.mz.mzdkplayer.viewmodel.VideoPlayerViewModel

/** 手机面板沿用 ViewModel 中的类型过滤器。电视端使用自己的实时屏蔽规则。 */
fun VideoPlayerViewModel.danmakuConfigFor(
    settings: DanmakuSettings,
    visibility: Boolean = danmakuVisibility,
): DanmakuConfig = danmakuConfig.copy(
    retainerPolicy = RETAINER_BILIBILI,
    visibility = visibility,
    screenPart = DanmakuScreenRatio.fromDisplayName(settings.selectedRatio).ratioValue,
    textSizeScale = settings.fontSize.toFloat() / 100,
    alpha = settings.transparency.toFloat() / 100,
    // 过滤器是「按类型隐藏」，空集合表示不隐藏任何类型
    dataFilter = listOf(createDanmakuTypeFilter(settings.selectedTypes)),
)

/**
 * 把 [config] 推给渲染器，让改动立刻生效。
 *
 * [previousScreenPart] 是上一次推下去的占用比例：比例变了必须额外刷新排版与保留策略，
 * 否则弹幕仍然按旧的行数排布（电视端踩过这个坑）。返回这次生效的比例，供下次比较。
 */
fun DanmakuPlayer.pushDanmakuConfig(
    config: DanmakuConfig,
    previousScreenPart: Float? = null,
): Float {
    // 顺序与电视端播放页原来的写法一致：先通知过滤器重算，再换配置，最后刷可见性
    config.updateFilter()
    updateConfig(config)
    config.updateVisibility()

    val screenPart = config.screenPart
    if (previousScreenPart == null || previousScreenPart != screenPart) {
        config.updateLayout()
        config.updateRetainer()
    }
    return screenPart
}

/**
 * 弹幕 XML 的解析结果 → 渲染数据。
 *
 * [timelineOriginMs] 给支持延后的播放时钟预留片头时间，默认为原始 XML 时间轴。
 *
 * 手机端继续使用 [legacyFixedModes]，电视端按 XML 的 4 底部、5 顶部显示和过滤。
 * 行 ID 为 0 时给出独立 ID，避免渲染器把它们当成同一条。
 */
fun List<DanmakuData>.toDanmakuItems(
    timelineOriginMs: Long = 0L,
    legacyFixedModes: Boolean = true,
): List<DanmakuItemData> {
    val topMode = if (legacyFixedModes) 4 else 5
    val bottomMode = if (legacyFixedModes) 5 else 4
    return map { data ->
        DanmakuItemData(
            danmakuId = if (data.rowId != 0L) data.rowId else (Math.random() * 100_000_000).toLong(),
            position = timelineOriginMs + (data.time * 1000).toLong(),
            content = data.content,
            mode = when (data.mode) {
                topMode -> DanmakuItemData.DANMAKU_MODE_CENTER_TOP
                bottomMode -> DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM
                else -> DanmakuItemData.DANMAKU_MODE_ROLLING
            },
            textSize = data.size,
            textColor = data.color,
        )
    }
}
