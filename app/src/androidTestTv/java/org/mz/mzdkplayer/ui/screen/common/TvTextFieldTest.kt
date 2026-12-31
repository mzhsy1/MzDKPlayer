package org.mz.mzdkplayer.ui.screen.common

import androidx.activity.ComponentActivity
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextRange
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TvTextFieldTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun portRejectsInvalidEditsAndAcceptsRemoteReplacement() {
        val state = TextFieldState("21")
        compose.setContent { TvTextField(state = state, inputTransformation = PortInput) }
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("a")
        field.assertTextEquals("21")
        field.performTextReplacement("123456")
        field.assertTextEquals("21")
        field.performTextClearance()
        field.assertTextEquals("")
        field.performTextInput("65535")
        field.assertTextEquals("65535")
        compose.runOnIdle { state.setTextAndPlaceCursorAtEnd("445") }
        field.assertTextEquals("445")
        compose.runOnIdle { assertEquals(TextRange(3), state.selection) }
    }

    @Test
    fun passwordFieldKeepsSpecialCharactersAndPasswordSemantics() {
        val state = TextFieldState()
        compose.setContent { TvTextField(state = state, isPassword = true) }
        val field = compose.onNode(hasSetTextAction())
        field.assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        field.performTextInput("a@:7%")
        compose.runOnIdle { assertEquals("a@:7%", state.text.toString()) }
    }
}
