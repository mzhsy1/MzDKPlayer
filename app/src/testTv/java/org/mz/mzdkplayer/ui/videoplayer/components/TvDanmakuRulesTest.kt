package org.mz.mzdkplayer.ui.videoplayer.components

import com.kuaishou.akdanmaku.data.DanmakuItemData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mz.mzdkplayer.danmaku.DanmakuData
import org.mz.mzdkplayer.danmaku.toDanmakuItems
import org.mz.mzdkplayer.data.model.DanmakuSettings
import org.mz.mzdkplayer.data.model.DanmakuType
import org.mz.mzdkplayer.data.model.parseDanmakuBlockedWords

class TvDanmakuRulesTest {
    private fun item(
        text: String,
        time: Long = 0L,
        color: Int = 0xFFFFFF,
        mode: Int = DanmakuItemData.DANMAKU_MODE_ROLLING,
    ) = DanmakuItemData(
        danmakuId = time + 1,
        content = text,
        position = time,
        textSize = 25,
        textColor = color,
        mode = mode,
    )

    @Test
    fun `正值延后负值提前且片头不会截短等待时间`() {
        val data = listOf(DanmakuData.fromString("3.5,1,25,16777215,1,0,u,1", "test"))
        assertEquals(3_500L, data.toDanmakuItems().single().position)
        val time = data.toDanmakuItems(danmakuOriginMs).single().position
        assertEquals(time, danmakuClockMs(3_500, 0))
        assertEquals(time, danmakuClockMs(4_000, 500))
        assertEquals(time, danmakuClockMs(3_000, -500))
        assertEquals(0L, danmakuClockMs(0, 120_000))
        assertEquals(time, danmakuClockMs(123_500, 120_000))
    }

    @Test
    fun `滚动速度只控制过屏时长且基于同一个屏宽基准`() {
        assertEquals(16_000L, rollingDurationMs(8_000, 50))
        assertEquals(8_000L, rollingDurationMs(8_000, 100))
        assertEquals(4_000L, rollingDurationMs(8_000, 200))
    }

    @Test
    fun `按字面子串忽略大小写并支持清空屏蔽词`() {
        val comments = listOf(item("含有剧透"), item("No SpOiLeR!"), item(".*"), item("普通弹幕"))
        val settings = DanmakuSettings(blockedWords = parseDanmakuBlockedWords("剧透，spoiler；.*"))
        assertEquals(comments.take(3).toSet(), hiddenDanmaku(comments, settings))
        assertTrue(hiddenDanmaku(comments, settings.copy(blockedWords = emptyList())).isEmpty())
    }

    @Test
    fun `电视按 XML 位置屏蔽固定弹幕且不改变手机端历史映射`() {
        val data = listOf(
            DanmakuData.fromString("1,4,25,16777215,1,0,u,1", "底部"),
            DanmakuData.fromString("1,5,25,16777215,1,0,u,2", "顶部"),
        )
        val tv = data.toDanmakuItems(danmakuOriginMs, legacyFixedModes = false)
        val hidden = hiddenDanmaku(tv, DanmakuSettings(selectedTypes = setOf("顶部")))
        assertEquals("顶部", hidden.single().content)
        assertEquals(DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM, tv.first().mode)
        assertEquals(DanmakuItemData.DANMAKU_MODE_CENTER_TOP, data.toDanmakuItems().first().mode)
    }

    @Test
    fun `屏蔽彩色与位置可叠加并保留 RGB 和 ARGB 白色`() {
        val color = item("red", color = 0xFF0000)
        val top = item("top", mode = DanmakuItemData.DANMAKU_MODE_CENTER_TOP)
        val bottom = item("bottom", mode = DanmakuItemData.DANMAKU_MODE_CENTER_BOTTOM)
        val all = listOf(item("white"), item("white alpha", color = -1), color, top, bottom)
        val settings = DanmakuSettings(selectedTypes = setOf("彩色", "顶部"))
        assertEquals(setOf(color, top), hiddenDanmaku(all, settings))
        assertEquals(setOf(bottom), hiddenDanmaku(all, settings.copy(selectedTypes = setOf("底部"))))
        assertEquals(all.take(3).toSet(), hiddenDanmaku(all, settings.copy(selectedTypes = setOf("滚动"))))
    }

    @Test
    fun `乱序 XML 按首次可见弹幕计时且十秒边界可再显示`() {
        val blocked = item("同一句", 0, color = 0xFF0000)
        val first = item("同一句", 1_000)
        val repeat = item(" 同一句 ", 10_999)
        val later = item("同一句", 11_000)
        val comments = listOf(later, repeat, blocked, first)
        val settings = DanmakuSettings(
            mergeDuplicates = true,
            selectedTypes = setOf(DanmakuType.COLORFUL.getDisplayName()),
        )
        assertEquals(setOf(blocked, repeat), hiddenDanmaku(comments, settings))
        assertEquals(setOf(blocked), hiddenDanmaku(comments, settings.copy(mergeDuplicates = false)))
    }
}
