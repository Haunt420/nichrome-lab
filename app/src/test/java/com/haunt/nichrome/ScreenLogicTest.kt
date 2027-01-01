package com.haunt.nichrome

import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Level
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.ui.AMPS_RANGE
import com.haunt.nichrome.ui.Compare
import com.haunt.nichrome.ui.Drive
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
        val reading = computeReading(WireConfig(), Drive.VOLTS, 0.0, sources.volts, sources.maxAmps)
        assertEquals(2.17, reading.op.amps, 0.02)
        assertEquals(Level.CAUTION, reading.report.level)
        assertNull(reading.hot)
    }

    @Test
    fun ribbonReadingRatesTheHotterCase() {
        val reading = computeReading(WireConfig(shape = Shape.RIBBON), Drive.AMPS, 3.0, 0.0, 100.0)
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
}
