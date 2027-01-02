package com.haunt.nichrome

import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Level
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.ui.AMPS_RANGE
import com.haunt.nichrome.ui.Compare
import com.haunt.nichrome.ui.Drive
import com.haunt.nichrome.ui.M_PER_IN
import com.haunt.nichrome.ui.Plot
import com.haunt.nichrome.ui.Settings
import com.haunt.nichrome.ui.Tab
import com.haunt.nichrome.ui.lengthFor
import com.haunt.nichrome.ui.perMeterFromReading
import com.haunt.nichrome.ui.sourceLine
import com.haunt.nichrome.ui.summaryText
import com.haunt.nichrome.ui.wireSummary
import com.haunt.nichrome.ui.SourceStatus
import com.haunt.nichrome.ui.Units
import com.haunt.nichrome.ui.chartSeries
import com.haunt.nichrome.ui.computeReading
import com.haunt.nichrome.ui.divisionsFor
import com.haunt.nichrome.ui.fractionOf
import com.haunt.nichrome.ui.limitText
import com.haunt.nichrome.ui.nudgeLength
import com.haunt.nichrome.ui.snapLength
import com.haunt.nichrome.ui.niceCeil
import com.haunt.nichrome.ui.sourceStatus
import com.haunt.nichrome.ui.tick
import com.haunt.nichrome.ui.valueAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenLogicTest {

    private val units = Units(fahrenheit = true, imperial = true)

    @Test
    fun sliderPositionRoundTrips() {
        for (log in listOf(true, false)) {
            for (value in listOf(0.05, 0.4, 2.17, 15.0, 100.0)) {
                val back = valueAt(fractionOf(value, AMPS_RANGE, log), AMPS_RANGE, log)
                assertEquals(value, back, value * 0.001 + 0.001)
            }
        }
        assertTrue(fractionOf(-5.0, AMPS_RANGE, true) == 0f)
        assertTrue(fractionOf(5000.0, AMPS_RANGE, true) == 1f)
    }

    @Test
    fun sourceStatusThresholds() {
        assertEquals(SourceStatus.OK, sourceStatus(7.9, 10.0))
        assertEquals(SourceStatus.CLOSE, sourceStatus(9.0, 10.0))
        assertEquals(SourceStatus.OVER, sourceStatus(10.1, 10.0))
    }

    @Test
    fun axisEndsAreRound() {
        assertEquals(8.0, niceCeil(7.3), 1e-9)
        assertEquals(10.0, niceCeil(8.4), 1e-9)
        assertEquals(6.0, niceCeil(6.0), 1e-9)
        assertEquals(0.15, niceCeil(0.12), 1e-9)
        assertEquals(6, divisionsFor(6.0))
        assertEquals(5, divisionsFor(10.0))
        assertEquals(4, divisionsFor(0.8))
        assertEquals("6", tick(6.0))
        assertEquals("1.5", tick(1.5))
        assertEquals("0.004", tick(0.004))
        assertEquals("15 A", limitText(15.0))
        assertEquals("4 mA", limitText(0.004))
    }

    @Test
    fun lengthsAreInInches() {
        val inch = 0.0254
        assertEquals("17 in", units.length(17 * inch))
        assertEquals("12 in", units.length(0.3048))
        assertEquals("17.3 in", units.length(units.lengthFrom(17.3)))
        assertEquals(17.0 * inch, snapLength(16.9 * inch), 1e-9)
        assertEquals(17.5 * inch, nudgeLength(17.0 * inch, 1), 1e-9)
        assertEquals(16.5 * inch, nudgeLength(17.0 * inch, -1), 1e-9)
        assertEquals(17.5 * inch, nudgeLength(17.3 * inch, 1), 1e-9)
        assertEquals(5.5 * inch, nudgeLength(6.0 * inch, -1), 1e-9)
    }

    @Test
    fun straightWireReading() {
        val sources = POWER_SOURCES.first { it.name == "18650 Samsung 30Q" }
        val reading = computeReading(WireConfig(), Drive.VOLTS, 0.0, sources.volts, 0.0, sources.maxAmps)
        assertEquals(2.17, reading.op.amps, 0.02)
        assertEquals(Level.CAUTION, reading.report.level)
        assertNull(reading.hot)
    }

    @Test
    fun ribbonReadingRatesTheHotterCase() {
        val reading = computeReading(WireConfig(shape = Shape.RIBBON), Drive.AMPS, 3.0, 0.0, 0.0, 100.0)
        val hot = reading.hot
        assertNotNull(hot)
        assertTrue(hot!!.tempC > reading.op.tempC)
    }

    @Test
    fun chartMarksExactlyOneSeriesAsYours() {
        val cfg = WireConfig(measuredOhmsPerM = 7.0)
        for (compare in Compare.values()) {
            for (shape in Shape.values()) {
                val series = chartSeries(cfg.copy(shape = shape), compare, units)
                assertEquals("$compare $shape", 1, series.count { it.selected })
                assertEquals(7.0, series.first { it.selected }.cfg.measuredOhmsPerM!!, 0.0)
            }
        }
        val alloys = chartSeries(cfg, Compare.ALLOY, units)
        assertEquals(Alloy.values().size, alloys.size)
        assertNull(alloys.first { !it.selected }.cfg.measuredOhmsPerM)
    }

    @Test
    fun gaugeComparisonStaysInRange() {
        val labels = chartSeries(WireConfig(awg = 15), Compare.GAUGE, units).map { it.label }
        assertEquals(listOf("15 AWG (yours)", "17"), labels)
    }

    private fun atTemp(cfg: WireConfig, targetC: Double) =
        computeReading(cfg, Drive.TEMP, 0.0, 0.0, targetC, 100.0)

    @Test
    fun aHeldTemperatureStaysPutWhenTheWireChanges() {
        val thin = atTemp(WireConfig(awg = 30), 204.0)
        val thick = atTemp(WireConfig(awg = 20), 204.0)
        assertEquals(204.0, thin.op.tempC, 1e-9)
        assertEquals(204.0, thick.op.tempC, 1e-9)
        assertTrue(thick.op.amps > thin.op.amps * 2)
        // Asking for more than the alloy allows stops at its limit.
        assertEquals(Alloy.NICR60.maxServiceC, atTemp(WireConfig(alloy = Alloy.NICR60), 1300.0).op.tempC, 1e-9)
        assertNotNull(atTemp(WireConfig(shape = Shape.RIBBON), 300.0).hot)
    }

    @Test
    fun suggestedLengthReachesTheTemperatureOnThoseVolts() {
        for (setup in Setup.values()) {
            val cfg = WireConfig(setup = setup)
            val length = lengthFor(cfg, 204.0, 3.7)!!
            val check = computeReading(cfg.copy(lengthM = length), Drive.VOLTS, 0.0, 3.7, 0.0, 100.0)
            assertEquals("$setup", 204.0, check.op.tempC, 2.0)
            // A tenth of an inch is as fine as anyone cuts.
            val tenths = length / M_PER_IN * 10
            assertEquals(Math.round(tenths).toDouble(), tenths, 1e-6)
        }
        assertNull(lengthFor(WireConfig(awg = 14), 204.0, 0.1))
        assertNull(lengthFor(WireConfig(awg = 14), 60.0, 120.0))
    }

    @Test
    fun meterReadingIsTakenAcrossTheLengthOnScreen() {
        assertEquals(6.0, perMeterFromReading(1.8288, 0.3048)!!, 1e-9)
        assertNull(perMeterFromReading(0.0, 0.3048))
        assertNull(perMeterFromReading(-2.0, 0.3048))
        assertNull(perMeterFromReading(900.0, 0.3048))
    }

    @Test
    fun sourceLineSaysWhatIsShortFirst() {
        val op = computeReading(WireConfig(), Drive.VOLTS, 0.0, 6.0, 0.0, 15.0).op
        assertEquals(SourceStatus.OK, sourceLine(op, null, 15.0).second)
        assertTrue(sourceLine(op, null, 15.0).first.startsWith("Using "))
        assertEquals(SourceStatus.OVER, sourceLine(op, null, 1.0).second)
        val short = sourceLine(op, 3.6, 15.0)
        assertEquals("Needs 6.00 V, this gives 3.6 V", short.first)
        assertEquals(SourceStatus.OVER, short.second)
    }

    @Test
    fun wireIsSummedUpInOneLine() {
        assertEquals("80/20 · 24 AWG · 12 in", wireSummary(WireConfig(), units))
        assertEquals("A1 · 1×0.1 mm · 12 in", wireSummary(WireConfig(alloy = Alloy.KANTHAL_A1, shape = Shape.RIBBON), units))
        val text = summaryText(computeReading(WireConfig(), Drive.VOLTS, 0.0, 6.0, 0.0, 15.0), units)
        assertTrue(text.contains("24 AWG, 12 in, straight"))
        assertTrue(text.contains("6.00 V"))
        assertTrue(text.contains("rating"))
    }

    @Test
    fun settingsSurviveARoundTrip() {
        val settings = Settings(
            tab = Tab.CHART, drive = Drive.TEMP, volts = 7.4, targetC = 315.5, sourceName = "USB 2.0 port",
            alloy = Alloy.KANTHAL_A1, awg = 30, lengthM = 0.5, useMeasured = true, setup = Setup.INSULATED,
            fahrenheit = false, imperial = false, compare = Compare.ALLOY, plot = Plot.WATTS
        )
        assertEquals(settings, Settings.fromMap(settings.toMap()))
        assertEquals(Settings(), Settings.fromMap(emptyMap()))
    }

    @Test
    fun badSavedValuesCannotBreakTheApp() {
        val loaded = Settings.fromMap(
            mapOf(
                "tab" to "TABLES", "awg" to "900", "volts" to "NaN", "lengthM" to "-4",
                "shape" to "RIBBON", "setup" to "COIL", "fahrenheit" to "yes"
            )
        )
        assertEquals(Tab.WIRE, loaded.tab)
        assertEquals(40, loaded.awg)
        assertEquals(Settings().volts, loaded.volts, 0.0)
        assertEquals(0.0254, loaded.lengthM, 1e-9)
        assertEquals(Setup.STRAIGHT, loaded.setup)
        assertTrue(loaded.fahrenheit)
    }

    @Test
    fun everyWarningHasAShortForm() {
        for (setup in Setup.values()) {
            for (volts in listOf(0.5, 6.0, 45.0, 120.0)) {
                val report = computeReading(WireConfig(setup = setup, coilPitch = 1.0), Drive.VOLTS, 0.0, volts, 0.0, 1.0).report
                report.hazards.forEach { assertTrue(it.short, it.short.length <= 36) }
            }
        }
    }
}
