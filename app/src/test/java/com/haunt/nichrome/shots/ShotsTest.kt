package com.haunt.nichrome.shots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Insulation
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.ui.AppScreen
import com.haunt.nichrome.ui.Compare
import com.haunt.nichrome.ui.Drive
import com.haunt.nichrome.ui.LabState
import com.haunt.nichrome.ui.NichromeTheme
import com.haunt.nichrome.ui.Sheet
import com.haunt.nichrome.ui.Tab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w384dp-h774dp-xhdpi")
class ShotsTest {
    @get:Rule
    val rule = createComposeRule()

    private fun shot(name: String, setUp: LabState.() -> Unit) {
        val state = LabState().apply(setUp)
        rule.mainClock.autoAdvance = false
        rule.setContent { NichromeTheme { AppScreen(state) } }
        rule.mainClock.advanceTimeBy(600)
        rule.onRoot().captureRoboImage("build/shots/$name.png")
    }

    private fun LabState.cell() = pickSource(POWER_SOURCES.first { it.name == "18650 Samsung 30Q" })

    @Test fun wire() = shot("01-wire") {}
    @Test fun ribbon() = shot("02-wire-ribbon") { changeShape(Shape.RIBBON) }
    @Test fun mount() = shot("03-mount") { tab = Tab.MOUNT }
    @Test fun coil() = shot("04-mount-coil") { tab = Tab.MOUNT; setup = Setup.COIL }
    @Test fun insulated() = shot("05-mount-insulated") { tab = Tab.MOUNT; setup = Setup.INSULATED; insulation = Insulation.FIREBRICK }
    @Test fun foam() = shot("06-mount-foam") { tab = Tab.MOUNT; setup = Setup.FOAM }
    @Test fun volts() = shot("07-power-volts") { tab = Tab.POWER }
    @Test fun amps() = shot("08-power-amps") { tab = Tab.POWER; changeAmps(12.0) }
    @Test fun temp() = shot("09-power-temp") { tab = Tab.POWER; cell(); changeTarget(205.0) }
    @Test fun ribbonTemp() = shot("10-power-temp-ribbon") { tab = Tab.POWER; changeShape(Shape.RIBBON); cell(); changeTarget(400.0) }
    @Test fun chart() = shot("11-chart") { tab = Tab.CHART; compare = Compare.GAUGE }
    @Test fun sizes() = shot("12-sizes") { sheet = Sheet.SIZES }
    @Test fun sources() = shot("13-sources") { tab = Tab.POWER; cell(); sheet = Sheet.SOURCES }
    @Test fun safety() = shot("14-safety") { setup = Setup.COIL; changeVolts(12.0); sheet = Sheet.SAFETY }
    @Test fun melted() = shot("15-melted") { tab = Tab.POWER; changeVolts(40.0) }
    @Test fun metric() = shot("16-metric-meter") {
        fahrenheit = false; imperial = false; alloy = Alloy.KANTHAL_A1; useMeasured = true; measuredOhmsM = 7.3
    }

    @Test
    @Config(qualifiers = "w384dp-h750dp-xhdpi")
    fun threeButtonNav() = shot("17-wire-3button") {}

    @Test
    @Config(qualifiers = "w360dp-h616dp-xhdpi")
    fun smallPhone() = shot("18-power-small") { tab = Tab.POWER; cell(); changeTarget(205.0) }

    @Test
    @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun narrow() = shot("19-wire-narrow") { imperial = false; awg = 40; lengthM = 14.0 }

    @Test
    @Config(qualifiers = "w780dp-h336dp-xhdpi")
    fun landscape() = shot("20-landscape") {}
}
