package com.haunt.nichrome.shots

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.core.app.ApplicationProvider
import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.ui.AppScreen
import com.haunt.nichrome.ui.Drive
import com.haunt.nichrome.ui.LabState
import com.haunt.nichrome.ui.NichromeTheme
import com.haunt.nichrome.ui.Settings
import com.haunt.nichrome.ui.Sheet
import com.haunt.nichrome.ui.Tab
import com.haunt.nichrome.ui.computeReading
import com.haunt.nichrome.ui.settingsPrefs
import com.haunt.nichrome.ui.write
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

    private fun press(description: String) {
        rule.onNodeWithContentDescription(description).performClick()
        settle()
    }

    private fun reading() =
        computeReading(state.config, state.drive, state.amps, state.volts, state.targetC, state.supplyMax)

    @Test
    fun tabsAndWire() {
        start()
        press("More Gauge")
        assertEquals(25, state.awg)
        press("Less Gauge")
        press("More Length")
        assertEquals(12.5 * 0.0254, state.lengthM, 1e-9)
        rule.onNodeWithText("12.5 in").assertExists()
        rule.onNodeWithContentDescription("Length").performSemanticsAction(SemanticsActions.SetProgress) { it(0.45f) }
        settle()
        val inches = state.lengthM / 0.0254
        assertEquals("$inches is on a half inch", Math.round(inches * 2).toDouble(), inches * 2, 1e-6)
        tap("A1")
        assertEquals(Alloy.KANTHAL_A1, state.alloy)
        for ((label, tab) in listOf("Mount" to Tab.MOUNT, "Power" to Tab.POWER, "Chart" to Tab.CHART, "Wire" to Tab.WIRE)) {
            tap(label)
            assertEquals(tab, state.tab)
        }
        tap("Mount")
        tap("A1 · 24 AWG", substring = true)
        assertEquals("the chip goes to the wire", Tab.WIRE, state.tab)
    }

    @Test
    fun holdingPlusKeepsStepping() {
        start()
        rule.onNodeWithContentDescription("More Gauge").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(1200)
        val held = state.awg
        assertTrue("held to $held", held >= 27)
        rule.onNodeWithContentDescription("More Gauge").performTouchInput { up() }
        settle()
        assertEquals("letting go adds nothing", held, state.awg)
    }

    @Test
    fun allSizesSheet() {
        start()
        tap("Compare all sizes")
        assertEquals(Sheet.SIZES, state.sheet)
        tap("26")
        assertEquals(26, state.awg)
        assertEquals(Sheet.NONE, state.sheet)
        tap("Compare all sizes")
        press("Close")
        assertEquals(Sheet.NONE, state.sheet)
    }

    @Test
    fun powerModesAndCutLength() {
        start()
        tap("Power")
        press("More Voltage")
        val before = reading().op.tempC
        tap("Set temp")
        assertEquals(Drive.TEMP, state.drive)
        assertEquals("switching doesn't move anything", before, reading().op.tempC, 0.5)
        repeat(8) { press("More Target temperature") }
        assertTrue(reading().op.tempC > before + 30)
        tap("Use length")
        assertEquals("the new length runs on the same volts", state.volts, reading().op.volts, state.volts * 0.02)
        rule.onNodeWithText("is right", substring = true).assertExists()

        val amps = reading().op.amps
        tap("Set amps")
        assertEquals(amps, state.amps, 0.001)
        rule.onNodeWithContentDescription("Current").performSemanticsAction(SemanticsActions.SetProgress) { it(0.6f) }
        settle()
        assertTrue(state.amps > amps)
    }

    @Test
    fun pickingASource() {
        start()
        tap("Power")
        tap("Pick a power source")
        assertEquals(Sheet.SOURCES, state.sheet)
        tap("18650 Samsung 25R", substring = true)
        assertEquals("18650 Samsung 25R", state.sourceName)
        assertEquals(20.0, state.supplyMax, 0.0)
        assertEquals(Sheet.NONE, state.sheet)
        assertEquals(Tab.POWER, state.tab)
        // Scrubbing volts keeps the source, and says when it can't give that many.
        rule.onNodeWithContentDescription("Voltage").performSemanticsAction(SemanticsActions.SetProgress) { it(0.9f) }
        settle()
        assertEquals("18650 Samsung 25R", state.sourceName)
        rule.onNodeWithText("this gives 3.6 V", substring = true).assertExists()
    }

    @Test
    fun mountUnitsAndNotes() {
        start()
        tap("Mount")
        tap("Coil")
        assertEquals(Setup.COIL, state.setup)
        rule.onNodeWithContentDescription("Room temperature").performTouchInput { swipeLeft() }
        settle()
        assertTrue("ambient ${state.ambientC}", state.ambientC < 20.0)
        tap("metric")
        assertFalse(state.imperial)
        tap("°C")
        assertFalse(state.fahrenheit)
        tap("Notes ›", substring = false)
        assertEquals(Sheet.SAFETY, state.sheet)
        tap("Copy summary")
        rule.onNodeWithText("Copied").assertExists()
        tap("Done")
        assertEquals(Sheet.NONE, state.sheet)
        tap("Reset")
        rule.onAllNodesWithText("Reset")[1].performClick()
        settle()
        assertEquals(Setup.STRAIGHT, state.setup)
        assertFalse("units stay", state.imperial)
    }

    @Test
    fun settingsAreKeptBetweenLaunches() {
        val prefs = settingsPrefs(ApplicationProvider.getApplicationContext<Context>())
        prefs.write(Settings(awg = 30, tab = Tab.WIRE))
        rule.mainClock.autoAdvance = false
        rule.setContent { NichromeTheme { AppScreen() } }
        settle()
        rule.onNodeWithText("80/20 · 30 AWG · 12 in").assertExists()
        press("More Gauge")
        settle()
        assertEquals("31", prefs.getString("awg", null))
    }
}
