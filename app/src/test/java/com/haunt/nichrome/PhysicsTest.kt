package com.haunt.nichrome

import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Level
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.assess
import com.haunt.nichrome.physics.hotCase
import com.haunt.nichrome.physics.pointAtTemp
import com.haunt.nichrome.physics.solveForCurrent
import com.haunt.nichrome.physics.solveForVoltage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PhysicsTest {

    private val temps = doubleArrayOf(425.0, 550.0, 650.0, 750.0, 875.0, 1100.0)

    @Test
    fun resistancePerFootMatchesDatasheet() {
        // Published 80/20 values, ohm/ft at 20 C.
        assertEquals(0.4062, Alloy.NICR80.ohmsPerFoot(18), 0.4062 * 0.02)
        assertEquals(1.609, Alloy.NICR80.ohmsPerFoot(24), 1.609 * 0.02)
        assertEquals(6.50, Alloy.NICR80.ohmsPerFoot(30), 6.50 * 0.02)
    }

    @Test
    fun straightWireCurrentMatchesPublishedTable() {
        val table = mapOf(
            18 to doubleArrayOf(8.32, 10.17, 12.48, 15.11, 18.06, 24.03),
            24 to doubleArrayOf(3.46, 4.18, 5.06, 6.04, 7.10, 9.40),
            30 to doubleArrayOf(1.50, 1.81, 2.14, 2.53, 2.93, 3.75)
        )
        for ((awg, row) in table) {
            for (i in temps.indices) {
                val amps = pointAtTemp(WireConfig(awg = awg), temps[i]).amps
                assertTrue("$awg AWG at ${temps[i]}: $amps vs ${row[i]}", abs(amps / row[i] - 1) < 0.08)
            }
        }
    }

    @Test
    fun coilCurrentIsCloseToPublishedTable() {
        val coilTemps = doubleArrayOf(425.0, 650.0, 875.0, 1100.0)
        val table = mapOf(
            20 to doubleArrayOf(3.72, 6.01, 8.96, 12.20),
            24 to doubleArrayOf(2.05, 3.13, 4.55, 6.07),
            28 to doubleArrayOf(0.93, 1.51, 2.26, 3.09)
        )
        for ((awg, row) in table) {
            for (i in coilTemps.indices) {
                val cfg = WireConfig(awg = awg, setup = Setup.COIL, coilPitch = 2.0)
                val amps = pointAtTemp(cfg, coilTemps[i]).amps
                assertTrue("$awg AWG coil at ${coilTemps[i]}: $amps vs ${row[i]}", abs(amps / row[i] - 1) < 0.18)
            }
        }
    }

    @Test
    fun currentAndVoltageModesAgree() {
        for (setup in Setup.values()) {
            val cfg = WireConfig(setup = setup)
            val a = solveForCurrent(cfg, 3.0)
            val v = solveForVoltage(cfg, a.volts)
            assertEquals(setup.name, a.amps, v.amps, 0.01)
            assertEquals(setup.name, a.tempC, v.tempC, 1.0)
        }
    }

    @Test
    fun lengthDoesNotChangeTemperatureAtFixedCurrent() {
        val short = solveForCurrent(WireConfig(lengthM = 0.1), 3.0)
        val long = solveForCurrent(WireConfig(lengthM = 2.0), 3.0)
        assertEquals(short.tempC, long.tempC, 0.1)
        assertEquals(short.watts * 20, long.watts, 0.1)
    }

    @Test
    fun shorterWireRunsHotterAtFixedVoltage() {
        val short = solveForVoltage(WireConfig(lengthM = 0.2), 6.0)
        val long = solveForVoltage(WireConfig(lengthM = 1.0), 6.0)
        assertTrue(short.tempC > long.tempC)
    }

    @Test
    fun coilRunsHotterThanStraight() {
        val straight = solveForCurrent(WireConfig(), 3.0)
        val coil = solveForCurrent(WireConfig(setup = Setup.COIL), 3.0)
        assertTrue(coil.tempC > straight.tempC + 50)
    }

    @Test
    fun ribbonResistanceUsesEdgeAllowance() {
        val narrow = WireConfig(shape = Shape.RIBBON, widthMm = 1.0, thicknessMm = 0.1)
        assertEquals(3.53, narrow.ohmsPerFoot(), 0.02)
        assertEquals(0.094, narrow.crossSectionMm2, 1e-9)
        val wide = narrow.copy(widthMm = 2.0)
        assertEquals(0.166, wide.crossSectionMm2, 1e-9)
        // Listed Kanthal A1 0.5 x 0.1 mm ribbon is 9.2 ohm/ft.
        val a1 = narrow.copy(alloy = Alloy.KANTHAL_A1, widthMm = 0.5)
        assertEquals(9.2, a1.ohmsPerFoot(), 9.2 * 0.05)
    }

    @Test
    fun ribbonRunsCoolerThanRoundWireOfSameSection() {
        // 1.0 x 0.1 mm ribbon sits between 27 and 28 AWG in section.
        val ribbon = solveForCurrent(WireConfig(shape = Shape.RIBBON), 2.0)
        val round = solveForCurrent(WireConfig(awg = 27), 2.0)
        assertTrue(ribbon.tempC < round.tempC - 50)
    }

    @Test
    fun measuredResistanceReplacesCalculated() {
        val cfg = WireConfig(shape = Shape.RIBBON)
        val same = cfg.copy(measuredOhmsPerM = cfg.ohmsPerMeter())
        assertEquals(solveForCurrent(cfg, 2.0).tempC, solveForCurrent(same, 2.0).tempC, 0.5)
        val higher = cfg.copy(measuredOhmsPerM = cfg.ohmsPerMeter() * 2)
        assertEquals(cfg.ohmsPerMeter() * 2, higher.ohmsPerMeter(), 1e-9)
        assertTrue(solveForCurrent(higher, 2.0).tempC > solveForCurrent(cfg, 2.0).tempC)
    }

    @Test
    fun ribbonHotCaseCoversPublishedDesignTable() {
        // Published: 1/32 x 0.0063 in 80/20 ribbon takes about 2.89 A to reach 1200 F (649 C).
        val cfg = WireConfig(shape = Shape.RIBBON, widthMm = 25.4 / 32, thicknessMm = 0.0063 * 25.4)
        val worst = solveForCurrent(hotCase(cfg)!!, 2.89)
        assertTrue("hot case ${worst.tempC}", worst.tempC >= 645.0)
        assertTrue(solveForCurrent(cfg, 2.89).tempC < worst.tempC)
        assertTrue(hotCase(WireConfig()) == null)
    }

    @Test
    fun powerSourcesAreSane() {
        assertTrue(POWER_SOURCES.size > 20)
        assertTrue(POWER_SOURCES.map { it.name }.toSet().size == POWER_SOURCES.size)
        assertTrue(POWER_SOURCES.all { it.volts in 0.1..120.0 && it.maxAmps in 0.002..1000.0 })
    }

    @Test
    fun overloadedSourceRaisesDanger() {
        val cfg = WireConfig()
        val op = solveForVoltage(cfg, 1.5)
        assertEquals(Level.DANGER, assess(cfg, op, op.amps * 0.9).level)
        assertTrue(assess(cfg, op, 10.0).level < Level.DANGER)
    }

    @Test
    fun safetyLevelsEscalate() {
        val cfg = WireConfig()
        assertEquals(Level.SAFE, assess(cfg, solveForCurrent(cfg, 0.3), 10.0).level)
        assertEquals(Level.CAUTION, assess(cfg, solveForCurrent(cfg, 1.2), 10.0).level)
        assertEquals(Level.DANGER, assess(cfg, solveForCurrent(cfg, 4.0), 10.0).level)
        val burnt = solveForCurrent(cfg, 25.0)
        assertTrue(burnt.melts)
        assertEquals(Level.CRITICAL, assess(cfg, burnt, 30.0).level)
    }
}
