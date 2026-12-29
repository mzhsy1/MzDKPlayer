package org.mz.mzdkplayer.tool

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mz.mzdkplayer.tool.logic.VlcSubtitlePosition
import org.mz.mzdkplayer.viewmodel.SettingsUiState

class VlcSubtitlePositionTest {
    @Test
    fun `默认不移动字幕且不改变已有的自绘字幕间距`() {
        val state = SettingsUiState(subBottomPadding = -10f)
        assertEquals(0, state.vlcSubtitleMarginPx)
        assertEquals(-10f, state.subtitleOverlayPaddingDp(useVlc = true, density = 2f), 0f)
        val down = state.copy(vlcSubtitleMarginPx = -10)
        assertEquals(-10f, down.subtitleOverlayPaddingDp(useVlc = true, density = 2f), 0f)
    }

    @Test
    fun `偏移显示正负方向并限制范围`() {
        assertEquals("0 px", VlcSubtitlePosition.format(0))
        assertEquals("+80 px", VlcSubtitlePosition.format(80))
        assertEquals("-80 px", VlcSubtitlePosition.format(-80))
        assertEquals(200, VlcSubtitlePosition.clamp(Int.MAX_VALUE))
        assertEquals(-200, VlcSubtitlePosition.clamp(Int.MIN_VALUE))
    }

    @Test
    fun `M2TS 外挂按密度换算像素且不影响 ExoPlayer`() {
        val state = SettingsUiState(subBottomPadding = 30f, vlcSubtitleMarginPx = 80)
        assertEquals(70f, state.subtitleOverlayPaddingDp(useVlc = true, density = 2f), 0f)
        assertEquals(30f, state.subtitleOverlayPaddingDp(useVlc = false, density = 2f), 0f)
        val down = state.copy(vlcSubtitleMarginPx = -80)
        assertEquals(10f, down.subtitleOverlayPaddingDp(useVlc = true, density = 4f), 0f)
        assertEquals(0f, down.subtitleOverlayPaddingDp(useVlc = true, density = 2f), 0f)
    }
}
