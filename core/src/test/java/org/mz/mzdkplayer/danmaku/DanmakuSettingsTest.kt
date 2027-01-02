package org.mz.mzdkplayer.danmaku

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mz.mzdkplayer.data.model.DanmakuSettings
import org.mz.mzdkplayer.data.model.parseDanmakuBlockedWords

class DanmakuSettingsTest {
    @Test
    fun `旧设置沿用原来的类型和区域且默认不改变弹幕内容与时间`() {
        val settings = DanmakuSettings(true, "全屏", 85, 70, setOf("底部", "彩色")).clamped()
        assertEquals("全屏", settings.selectedRatio)
        assertEquals(setOf("底部", "彩色"), settings.selectedTypes)
        assertEquals(100, settings.scrollSpeedPercent)
        assertEquals(0, settings.timeOffsetMs)
        assertEquals(0, settings.fixedDurationSeconds)
        assertEquals(false, settings.mergeDuplicates)
        assertEquals(emptyList<String>(), settings.blockedWords)
    }

    @Test
    fun `数值越界时限制在面板可调范围内`() {
        val low = DanmakuSettings(
            fontSize = -1, transparency = -1, scrollSpeedPercent = 0, timeOffsetMs = Int.MIN_VALUE,
            fixedDurationSeconds = -1,
        ).clamped()
        val high = DanmakuSettings(
            fontSize = 500, transparency = 200, scrollSpeedPercent = 300, timeOffsetMs = Int.MAX_VALUE,
            fixedDurationSeconds = 20,
        ).clamped()
        assertEquals(DanmakuSettings(false, "1/12", 10, 0, emptySet(), 50, -120_000), low)
        assertEquals(DanmakuSettings(false, "1/12", 200, 100, emptySet(), 200, 120_000, fixedDurationSeconds = 10), high)
    }

    @Test
    fun `屏蔽词兼容中英文分隔符并保留第一项的顺序与拼写`() {
        val words = parseDanmakuBlockedWords("  剧透， Spoiler;广告；spoiler\r\n ADS,剧透\rLong phrase\n.* ")
        assertEquals(listOf("剧透", "Spoiler", "广告", "ADS", "Long phrase", ".*"), words)
        assertEquals(words, parseDanmakuBlockedWords(words.joinToString("\n")))
    }

    @Test
    fun `清空屏蔽词和连续分隔符不会产生匹配所有弹幕的空词`() {
        assertEquals(emptyList<String>(), parseDanmakuBlockedWords(""))
        assertEquals(emptyList<String>(), parseDanmakuBlockedWords(" ,，　；;\n\t\r\n"))
    }
}
