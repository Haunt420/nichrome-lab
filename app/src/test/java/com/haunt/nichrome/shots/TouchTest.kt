package com.haunt.nichrome.shots

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.github.takahirom.roborazzi.captureRoboImage
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.ui.AppScreen
import com.haunt.nichrome.ui.Drive
import com.haunt.nichrome.ui.LabState
import com.haunt.nichrome.ui.NichromeTheme
import com.haunt.nichrome.ui.Tab
import com.haunt.nichrome.ui.TableView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w384dp-h774dp-xhdpi")
class TouchTest {
    @get:Rule
    val rule = createComposeRule()

    private val state = LabState()

    private fun start() {
        rule.mainClock.autoAdvance = false
        rule.setContent { NichromeTheme { AppScreen(state) } }
        settle()
    }

    private fun settle() = rule.mainClock.advanceTimeBy(600)

    private fun tap(text: String, substring: Boolean = false) {
        rule.onNodeWithText(text, substring = substring).performClick()
        settle()
    }

    @Test
    fun buttonsTabsAndSliders() {
        start()
        rule.onNodeWithContentDescription("More CURRENT").performClick(); settle()
        assertEquals(2.04, state.amps, 0.001)
        rule.onNodeWithContentDescription("Less VOLTAGE").performClick(); settle()
        assertEquals(Drive.VOLTS, state.drive)

        rule.onNodeWithContentDescription("TARGET HEAT").performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        settle()
        assertTrue("volts ${state.volts}", state.volts > 5.0)
    }

    @Test
    fun pickingASourceAndBack() {
        start()
        tap("Choose")
        assertEquals(Tab.TABLES, state.tab)
        assertEquals(TableView.SOURCES, state.tableView)
        tap("18650 Samsung 25R", substring = true)
        assertEquals("18650 Samsung 25R", state.sourceName)
        assertEquals(20.0, state.supplyMax, 0.0)
        tap("Power")
        assertEquals(Tab.POWER, state.tab)
    }

    @Test
    fun setupAndSafetySheet() {
        start()
        tap("Setup")
        tap("Coil")
        assertEquals(Setup.COIL, state.setup)
        rule.onNodeWithContentDescription("ROOM TEMP").performTouchInput { swipeLeft() }
        settle()
        assertTrue("ambient ${state.ambientC}", state.ambientC < 20.0)
        tap("notes", substring = true)
        assertTrue(state.showSafety)
        tap("Close")
        assertFalse(state.showSafety)
    }

    @Test
    fun meterDialog() {
        start()
        tap("Wire")
        tap("Use meter Ω")
        rule.onNode(isDialog()).captureRoboImage("build/shots/15-meter.png")
        rule.onNode(hasSetTextAction()).performTextReplacement("2.5")
        settle()
        tap("Use it")
        assertTrue(state.useMeasured)
        assertEquals(2.5 / 0.3048, state.measuredOhmsM, 0.001)
        tap("Ribbon")
        assertEquals(Shape.RIBBON, state.shape)
        assertFalse(state.useMeasured)
    }

    @Test
    fun typingAValue() {
        start()
        rule.onNodeWithText("2.00 A").performClick(); settle()
        rule.onNode(isDialog()).captureRoboImage("build/shots/16-type.png")
        rule.onNode(hasSetTextAction()).performTextReplacement("3,5")
        settle()
        tap("Set")
        assertEquals(3.5, state.amps, 0.001)
    }
}
