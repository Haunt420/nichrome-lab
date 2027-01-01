package com.haunt.nichrome.shots

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.haunt.nichrome.physics.Insulation
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.ui.AppScreen
import com.haunt.nichrome.ui.Compare
import com.haunt.nichrome.ui.LabState
import com.haunt.nichrome.ui.NichromeTheme
import com.haunt.nichrome.ui.Tab
import com.haunt.nichrome.ui.TableView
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
        val state = LabState().apply {
            pickSource(POWER_SOURCES.first { it.name == "18650 Samsung 30Q" })
            setUp()
        }
        rule.mainClock.autoAdvance = false
        rule.setContent { NichromeTheme { AppScreen(state) } }
        rule.mainClock.advanceTimeBy(600)
        rule.onRoot().captureRoboImage("build/shots/$name.png")
    }

    @Test fun power() = shot("01-power") {}
    @Test fun wire() = shot("02-wire") { tab = Tab.WIRE; lengthM = 17 * 0.0254 }
    @Test fun ribbon() = shot("03-wire-ribbon") { tab = Tab.WIRE; changeShape(Shape.RIBBON) }
    @Test fun coil() = shot("04-setup-coil") { tab = Tab.SETUP; setup = Setup.COIL }
    @Test fun insulated() = shot("05-setup-insulated") { tab = Tab.SETUP; setup = Setup.INSULATED; insulation = Insulation.FIREBRICK }
    @Test fun foam() = shot("06-setup-foam") { tab = Tab.SETUP; setup = Setup.FOAM }
    @Test fun chart() = shot("07-chart") { tab = Tab.CHART; compare = Compare.GAUGE }
    @Test fun tables() = shot("08-tables") { tab = Tab.TABLES }
    @Test fun sources() = shot("09-sources") { tab = Tab.TABLES; tableView = TableView.SOURCES }
    @Test fun safety() = shot("10-safety") { setup = Setup.COIL; showSafety = true }
    @Test fun melted() = shot("11-melted") { changeVolts(40.0) }

    @Test
    @Config(qualifiers = "w384dp-h750dp-xhdpi")
    fun threeButtonNav() = shot("12-power-3button") {}

    @Test
    @Config(qualifiers = "w360dp-h616dp-xhdpi")
    fun smallPhone() = shot("13-power-small") {}

    @Test
    @Config(qualifiers = "w780dp-h336dp-xhdpi")
    fun landscape() = shot("14-landscape") {}
}
