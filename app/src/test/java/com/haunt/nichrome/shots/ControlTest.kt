package com.haunt.nichrome.shots

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.window.Dialog
import androidx.test.espresso.IdlingPolicies
import com.haunt.nichrome.ui.NichromeTheme
import com.haunt.nichrome.ui.NumberDialog
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.TimeUnit

/** Is the stall ours, or does any focused text field in a dialog do it under Robolectric? */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w384dp-h774dp-xhdpi")
class ControlTest {
    @get:Rule
    val rule = createComposeRule()

    @Before
    fun shortTimeout() = IdlingPolicies.setMasterPolicyTimeout(15, TimeUnit.SECONDS)

    private fun plain(focused: Boolean) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            Dialog(onDismissRequest = {}) {
                var text by remember { mutableStateOf("") }
                val focus = remember { FocusRequester() }
                if (focused) LaunchedEffect(Unit) { focus.requestFocus() }
                BasicTextField(text, { text = it }, Modifier.fillMaxWidth().focusRequester(focus))
            }
        }
        rule.mainClock.advanceTimeBy(600)
        rule.onNode(hasSetTextAction()).performTextReplacement("1")
        rule.mainClock.advanceTimeBy(600)
        rule.waitForIdle()
    }

    @Test fun plainFieldInDialogNotFocused() = plain(false)

    @Test fun plainFieldInDialogFocused() = plain(true)

    @Test
    fun ourNumberDialogDoesNotKeepRecomposing() {
        var compositions = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NichromeTheme {
                SideEffect { compositions++ }
                NumberDialog("CURRENT", "2", "A", onDismiss = {}, onValue = {})
            }
        }
        repeat(200) { rule.mainClock.advanceTimeByFrame() }
        println("CONTROL compositions after 200 frames: $compositions")
    }
}
