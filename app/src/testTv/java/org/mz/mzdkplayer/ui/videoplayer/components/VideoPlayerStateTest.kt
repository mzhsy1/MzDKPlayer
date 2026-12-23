package org.mz.mzdkplayer.ui.videoplayer.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mz.mzdkplayer.tool.logic.DpadActionPolicy
import org.mz.mzdkplayer.tool.logic.SeekDirection

class VideoPlayerStateTest {
    private fun newState(controls: Boolean = false) =
        VideoPlayerState(hideSeconds = 6, initiallyVisible = controls)

    private fun assertPlayback(state: VideoPlayerState) {
        assertFalse(state.panelVisible)
        assertFalse(state.controlsVisible)
        assertFalse(state.historyTipVisible)
        assertFalse(state.exitPending)
    }

    @Test
    fun backClosesEveryMenuWithoutRevealingThePreviousLayer() {
        for (page in VideoPanel.entries) {
            val state = newState(controls = true)
            state.showHistoryTip()
            state.onMenu()
            if (page != VideoPanel.Settings) state.openPanel(page)
            assertTrue(state.panelVisible)
            assertFalse(state.controlsVisible)
            assertFalse(state.historyTipVisible)
            state.onBack()
            assertPlayback(state)
        }
    }

    @Test
    fun shortcutsOpenTheRequestedPanelAndBackGoesStraightToPlayback() {
        val targets = mapOf(
            DpadActionPolicy.AUDIO to VideoPanel.Audio,
            DpadActionPolicy.SUBTITLE to VideoPanel.Subtitle,
            DpadActionPolicy.DANMAKU to VideoPanel.Danmaku,
            DpadActionPolicy.VIDEO to VideoPanel.Video,
            DpadActionPolicy.SPEED to VideoPanel.Speed,
            DpadActionPolicy.ASPECT_RATIO to VideoPanel.AspectRatio,
            DpadActionPolicy.PLAYLIST to VideoPanel.Playlist,
            "unknown" to VideoPanel.Settings
        )
        val state = newState()
        for ((shortcut, page) in targets) {
            state.activateShortcut(shortcut)
            assertTrue(state.panelVisible)
            assertEquals(page, state.panel.page)
            state.onBack()
            assertPlayback(state)
        }
        state.activateShortcut(DpadActionPolicy.CONTROLS)
        assertTrue(state.controlsVisible)
        state.onBack()
        assertPlayback(state)
    }

    @Test
    fun menuReturnsToTheSameSettingAndReopeningStartsWithFreshFocus() {
        val state = newState()
        state.openPanel(VideoPanel.Speed)
        val first = state.panel
        state.onMenu()
        assertEquals(VideoPanel.Settings, state.panel.page)
        assertEquals(VideoPanel.Speed, state.panel.returnTo)
        state.onMenu()
        assertPlayback(state)
        state.openPanel(VideoPanel.Speed)
        assertNotSame(first, state.panel)
    }

    @Test
    fun controlsTimerAndLateResumeCannotTakeFocusFromThePanel() {
        val state = newState(controls = true)
        state.openPanel(VideoPanel.Playlist)
        state.hideControls()
        state.showHistoryTip()
        state.showControls()
        state.activateShortcut(DpadActionPolicy.AUDIO)
        assertTrue(state.panelVisible)
        assertEquals(VideoPanel.Playlist, state.panel.page)
        assertFalse(state.historyTipVisible)
        assertFalse(state.controlsVisible)
    }

    @Test
    fun dismissingAnOverlayNeverCountsTowardsDoubleBackExit() {
        val state = newState()
        state.onBack()
        assertTrue(state.exitPending)
        state.activateShortcut(DpadActionPolicy.AUDIO)
        assertFalse(state.exitPending)
        state.onBack()
        assertPlayback(state)
        state.onBack()
        assertTrue(state.exitPending)
        state.showControls()
        state.showHistoryTip()
        state.onBack()
        assertPlayback(state)
        state.onBack()
        state.cancelExit()
        assertPlayback(state)
    }

    @Test
    fun seekKeyReleaseAndHudVisibilityAreIndependent() {
        val hold = SeekHoldState()
        hold.begin(SeekDirection.FORWARD, 15, 0, 0L, 120_000L)
        hold.onTick(0, 15)
        assertTrue(hold.isHeld)
        assertFalse(hold.visible)
        hold.onTick(1, 30)
        hold.release()
        assertFalse(hold.isHeld)
        assertTrue(hold.visible)
        hold.begin(SeekDirection.BACK, 15, 0, 30_000L, 120_000L)
        hold.hide()
        assertFalse(hold.isHeld)
        assertFalse(hold.visible)
    }
}
