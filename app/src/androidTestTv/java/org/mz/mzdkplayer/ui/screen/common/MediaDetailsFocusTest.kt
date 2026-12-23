package org.mz.mzdkplayer.ui.screen.common

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.tv.material3.Text
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mz.mzdkplayer.R

class MediaDetailsFocusTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun playIsDefaultAndReachableFromBothDirections() {
        var plays = 0
        compose.setContent { Details(onPlay = { plays++ }) }

        focused("Play")
        press(Key.DirectionUp)
        focused("Synopsis")
        press(Key.DirectionUp)
        focused("Title")
        press(Key.DirectionCenter)
        press(Key.DirectionDown)
        focused("Synopsis")
        press(Key.DirectionDown)
        focused("Play")
        press(Key.DirectionDown)
        compose.onNode(isFocused() and hasAnyDescendant(hasText("Info"))).assertIsDisplayed()
        press(Key.DirectionUp)
        focused("Play")
        press(Key.DirectionCenter)
        compose.runOnIdle { assertEquals(2, plays) }
    }

    @Test
    fun emptySynopsisIsSkipped() {
        compose.setContent { Details(overview = "  ") }
        press(Key.DirectionUp)
        focused("Title")
        press(Key.DirectionDown)
        focused("Play")
    }

    @Test
    fun closingShortSynopsisReturnsToThePreview() {
        compose.setContent { Details() }
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        focused(compose.activity.getString(R.string.ui_label_close))
        pressInDialog(Key.DirectionCenter)
        focused("Synopsis")
        press(Key.DirectionDown)
        focused("Play")
    }

    @Test
    fun scrollingLongSynopsisReachesCloseAndCanReturnToText() {
        val close = compose.activity.getString(R.string.ui_label_close)
        compose.setContent { Details(overview = "Line\n".repeat(24)) }
        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        pressInDialog(Key.DirectionDown)
        compose.onNodeWithText(close).assertIsNotFocused()
        repeat(12) { pressInDialog(Key.DirectionDown) }
        focused(close)
        pressInDialog(Key.DirectionUp)
        compose.onNodeWithText(close).assertIsNotFocused()
    }

    @Test
    fun playIsAvailableWhileLoadingAndAfterFailure() {
        val failed = mutableStateOf(false)
        compose.setContent {
            if (failed.value) DetailError("Failed") {} else DetailLoading("Loading") {}
        }
        focused(compose.activity.getString(R.string.ui_label_play_now))
        compose.runOnIdle { failed.value = true }
        focused(compose.activity.getString(R.string.ui_label_try_direct_play))
    }

    @Test
    fun restoredPageBringsPlayBackIntoView() {
        val state = StateRestorationTester(compose)
        state.setContent { Details() }
        press(Key.DirectionDown)
        state.emulateSavedInstanceStateRestore()
        focused("Play")
    }

    private fun press(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
    }

    // 弹窗与下层详情页各有一个焦点，按键只发给弹窗所在的窗口。
    private fun pressInDialog(key: Key) {
        compose.onNode(isFocused() and hasAnyAncestor(isDialog())).performKeyInput { pressKey(key) }
    }

    private fun focused(text: String) {
        compose.onNodeWithText(text).assertIsFocused().assertIsDisplayed()
    }

    @Composable
    private fun Details(overview: String = "Synopsis", onPlay: () -> Unit = {}) {
        MediaDetails(
            backdropPath = null,
            title = "Title",
            rating = 7.5,
            year = "2024",
            genres = "Drama",
            overview = overview,
            playLabel = "Play",
            onPlayClick = onPlay
        ) {
            DetailPanel { Text("Info") }
        }
    }
}
