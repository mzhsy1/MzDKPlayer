package org.mz.mzdkplayer.ui.screen.common

import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.FileConnectionStatus
import org.mz.mzdkplayer.tool.server.RemoteConfig
import org.mz.mzdkplayer.tool.server.RemoteProtocol

class ConnectionFormTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val fields = ConnectionFields(
        server = TextFieldState("127.0.0.1"),
        port = TextFieldState("2121"),
        share = TextFieldState("/video"),
        username = TextFieldState(),
        password = TextFieldState(),
        alias = TextFieldState("Cinema"),
    )

    @Test
    fun remoteEntryPreservesBlankFieldsAndOnlyClearsSmbPort() {
        fields.fill(RemoteProtocol.FTP, RemoteConfig(port = "", shareName = "", password = "a@:7%"))
        assertEquals("2121", fields.port?.text.toString())
        assertEquals("/video", fields.share?.text.toString())
        fields.fill(RemoteProtocol.FTP, RemoteConfig(port = "2123"))
        assertEquals("2123", fields.port?.text.toString())
        fields.fill(RemoteProtocol.SMB, RemoteConfig(port = "", username = "name"))
        assertEquals("", fields.port?.text.toString())
        assertEquals("name", fields.username?.text.toString())
        assertEquals("a@:7%", fields.password?.text.toString())
    }

    @Test
    fun dPadMovesThroughInputsAndActionsAndReturnsAfterDisconnect() {
        val calls = mutableListOf<String>()
        compose.setContent {
            ConnectionForm(
                protocol = RemoteProtocol.FTP,
                editing = true,
                status = FileConnectionStatus.FilesLoaded,
                fields = fields,
                onTest = { calls.add("test") },
                onSave = { calls.add("save") },
                onDisconnect = { calls.add("disconnect") },
                files = emptyList<String>(),
            ) {}
        }
        val editors = compose.onAllNodes(hasSetTextAction())
        repeat(6) { index ->
            editors[index].assertIsFocused().assertIsDisplayed()
            if (index == 4) editors[index].assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
            press(Key.DirectionDown)
        }
        val test = compose.activity.getString(R.string.ui_label_test_connection)
        compose.onNodeWithText(test).assertIsFocused().assertIsDisplayed()
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        compose.onNodeWithText(compose.activity.getString(R.string.ui_label_save_connection)).assertIsFocused()
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        compose.onNodeWithText(compose.activity.getString(R.string.ui_label_disconnect)).assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithText(test).assertIsFocused()
        press(Key.DirectionUp)
        editors[5].assertIsFocused()
        compose.runOnIdle { assertEquals(listOf("test", "save", "disconnect"), calls) }
    }

    private fun press(key: Key) {
        compose.onNode(isFocused()).performKeyInput { pressKey(key) }
    }
}
