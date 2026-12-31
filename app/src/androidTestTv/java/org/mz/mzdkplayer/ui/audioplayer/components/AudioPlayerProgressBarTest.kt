package org.mz.mzdkplayer.ui.audioplayer.components

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test

class AudioPlayerProgressBarTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun progressUpdatesWithinASecondAndClampsToTrackLength() {
        val position = mutableLongStateOf(1_200)
        val duration = mutableLongStateOf(0)
        compose.setContent {
            AudioPlayerProgressBar({ position.longValue }, duration.longValue, {}, {})
        }
        val progress = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        compose.onNodeWithText("--:--").assertIsDisplayed()
        compose.runOnIdle { duration.longValue = 10_000 }
        compose.onNodeWithText("00:01").assertIsDisplayed()
        compose.onNodeWithText("−00:08").assertIsDisplayed()
        progress.assertRangeInfoEquals(ProgressBarRangeInfo(0.12f, 0f..1f))
        compose.runOnIdle { position.longValue = 1_500 }
        progress.assertRangeInfoEquals(ProgressBarRangeInfo(0.15f, 0f..1f))
        compose.runOnIdle { position.longValue = 15_000 }
        compose.onNodeWithText("00:10").assertIsDisplayed()
        compose.onNodeWithText("−00:00").assertIsDisplayed()
        progress.assertRangeInfoEquals(ProgressBarRangeInfo(1f, 0f..1f))
    }
}
