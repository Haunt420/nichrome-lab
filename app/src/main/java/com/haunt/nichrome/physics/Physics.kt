package com.haunt.nichrome.physics

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

const val M_PER_FT = 0.3048
private const val SIGMA = 5.670e-8

/** Fitted so the model matches a published 80/20 straight-wire current table (18-30 AWG, 425-1100 C). */
private const val CONVECTION_FIT = 1.22

/** Temperatures (C) for the resistivity temperature-factor tables. */
private val CT_TEMPS = doubleArrayOf(
    20.0, 100.0, 200.0, 300.0, 400.0, 500.0, 600.0, 700.0,
    800.0, 900.0, 1000.0, 1100.0, 1200.0, 1300.0, 1400.0
)

enum class Alloy(
    val label: String,
    val note: String,
    /** ohm*m at 20 C */
    val rho20: Double,
    val meltC: Double,
    val maxServiceC: Double,
    val emissivity: Double,
    private val ct: DoubleArray
) {
    NICR80(
        "NiCr 80/20", "80% Ni, 20% Cr", 1.09e-6, 1400.0, 1200.0, 0.88,
        doubleArrayOf(1.00, 1.01, 1.02, 1.03, 1.04, 1.05, 1.04, 1.04, 1.04, 1.04, 1.05, 1.06, 1.07, 1.09, 1.10)
    ),
    NICR70(
        "NiCr 70/30", "70% Ni, 30% Cr", 1.18e-6, 1380.0, 1250.0, 0.88,
        doubleArrayOf(1.00, 1.01, 1.02, 1.03, 1.04, 1.05, 1.05, 1.05, 1.04, 1.04, 1.05, 1.06, 1.06, 1.07, 1.07)
    ),
    NICR60(
        "NiCr 60/16", "60% Ni, 16% Cr, bal. Fe", 1.11e-6, 1390.0, 1150.0, 0.88,
        doubleArrayOf(1.00, 1.02, 1.04, 1.05, 1.06, 1.08, 1.09, 1.09, 1.10, 1.10, 1.11, 1.12, 1.13, 1.13, 1.14)
    ),
    KANTHAL_A1(
        "Kanthal A1", "FeCrAl (not nichrome)", 1.45e-6, 1500.0, 1400.0, 0.70,
        doubleArrayOf(1.00, 1.00, 1.00, 1.00, 1.01, 1.01, 1.02, 1.02, 1.03, 1.03, 1.04, 1.04, 1.04, 1.04, 1.04)
    );

    fun tempFactor(tempC: Double): Double = interpolate(tempC, CT_TEMPS, ct)

    /** Resistance per metre at a given wire temperature. */
    fun ohmsPerMeter(awg: Int, tempC: Double = 20.0): Double {
        val d = diameterM(awg)
        return rho20 * tempFactor(tempC) / (PI * d * d / 4.0)
    }

    fun ohmsPerFoot(awg: Int): Double = ohmsPerMeter(awg) * M_PER_FT
}

fun diameterM(awg: Int): Double = 0.127e-3 * 92.0.pow((36 - awg) / 39.0)

private fun interpolate(x: Double, xs: DoubleArray, ys: DoubleArray): Double {
    if (x <= xs.first()) return ys.first()
    for (i in 1 until xs.size) {
        if (x <= xs[i]) {
            val f = (x - xs[i - 1]) / (xs[i] - xs[i - 1])
            return ys[i - 1] + f * (ys[i] - ys[i - 1])
        }
    }
    return ys.last()
}

enum class Shape(val label: String) {
    ROUND("Round wire"),
    RIBBON("Flat ribbon")
}

/** ASTM B344 allowance for rolled edges: the real section is smaller than width x thickness. */
fun ribbonFactor(widthMm: Double, thicknessMm: Double): Double =
    if (widthMm > 15.0 * thicknessMm) 0.83 else 0.94

enum class Setup(val label: String) {
    STRAIGHT("Straight"),
    COIL("Coil"),
    FOAM("Foam cutter"),
    INSULATED("Insulated")
}

enum class Insulation(
    val label: String,
    private val k0: Double,
    private val kSlope: Double,
    val maxC: Double
) {
    CERAMIC_FIBER("Ceramic fiber", 0.04, 0.00018, 1260.0),
    FIREBRICK("Insul. firebrick", 0.20, 0.00010, 1260.0),
    REFRACTORY("Refractory cement", 0.80, 0.0, 1300.0),
    SAND("Dry sand", 0.30, 0.00010, 1200.0);

    fun conductivity(meanTempC: Double): Double = k0 + kSlope * meanTempC
}

/** Everything that describes the wire and its surroundings (not the electrical input). */
data class WireConfig(
    val alloy: Alloy = Alloy.NICR80,
    val awg: Int = 24,
    val lengthM: Double = 0.3048,
    val ambientC: Double = 20.0,
    val setup: Setup = Setup.STRAIGHT,
    val coilIdMm: Double = 3.2,
    /** Coil pitch in wire diameters. 1 = turns touching, 2 = one-wire gap. */
    val coilPitch: Double = 2.0,
    val insulation: Insulation = Insulation.CERAMIC_FIBER,
    val insulationMm: Double = 10.0,
    val shape: Shape = Shape.ROUND,
    val widthMm: Double = 1.0,
    val thicknessMm: Double = 0.1,
    /** Cold resistance read off a meter, ohm/m. Replaces the calculated value when set. */
    val measuredOhmsPerM: Double? = null,
    /** Multiplies heat loss; below 1 is used for the ribbon hot case. */
    val coolingScale: Double = 1.0
) {
    val crossSectionMm2: Double
        get() = if (shape == Shape.RIBBON) {
            widthMm * thicknessMm * ribbonFactor(widthMm, thicknessMm)
        } else {
            val d = diameterM(awg) * 1000.0
            PI * d * d / 4.0
        }

    /** Diameter of the round wire with the same surface area; drives the heat-loss model. */
    val heatDiameterM: Double
        get() = if (shape == Shape.RIBBON) 2.0 * (widthMm + thicknessMm) / 1000.0 / PI else diameterM(awg)

    fun ohmsPerMeter(tempC: Double = 20.0): Double {
        val factor = alloy.tempFactor(tempC)
        val measured = measuredOhmsPerM
        return if (measured != null) {
            measured * factor / alloy.tempFactor(20.0)
        } else {
            alloy.rho20 * factor / (crossSectionMm2 * 1e-6)
        }
    }

    fun ohmsPerFoot(): Double = ohmsPerMeter() * M_PER_FT

    /** Resistivity (ohm mm2/m) that a measured resistance works out to at this size. */
    val impliedResistivity: Double?
        get() = measuredOhmsPerM?.let { it * crossSectionMm2 }
}

// ---------------------------------------------------------------- air and heat loss

/** Natural convection coefficient for a horizontal cylinder (Churchill-Chu), W/m2K. */
private fun naturalH(surfaceK: Double, ambientK: Double, diameter: Double): Double {
    val film = (surfaceK + ambientK) / 2.0
    val k = 0.02624 * (film / 300.0).pow(0.8646)
    val mu = 1.846e-5 * (film / 300.0).pow(1.5) * (300.0 + 110.4) / (film + 110.4)
    val density = 101325.0 / (287.05 * film)
    val cp = if (film < 400.0) 1007.0 else min(1007.0 + 0.18 * (film - 400.0), 1200.0)
    val nu = mu / density
    val alpha = k / (density * cp)
    val pr = nu / alpha
    val ra = 9.81 / film * abs(surfaceK - ambientK) * diameter.pow(3) / (nu * alpha)
    val shape = (1.0 + (0.559 / pr).pow(9.0 / 16.0)).pow(8.0 / 27.0)
    val nusselt = (0.60 + 0.387 * ra.pow(1.0 / 6.0) / shape).pow(2)
    return nusselt * k / diameter
}

/** Heat lost by convection + radiation per metre of a bare cylinder, W/m. */
private fun bareLoss(tempC: Double, ambientC: Double, diameter: Double, emissivity: Double): Double {
    val ts = tempC + 273.15
    val ta = ambientC + 273.15
    val convection = CONVECTION_FIT * naturalH(ts, ta, diameter) * (ts - ta)
    val radiation = emissivity * SIGMA * (ts.pow(4) - ta.pow(4))
    return PI * diameter * (convection + radiation)
}

/**
 * Fraction of the straight-wire heat loss a coiled wire keeps. The pitch = 2 value is fitted to a
 * published coiled 80/20 table (1/8" arbor); other pitches are interpolated estimates.
 */
fun coilLossFraction(tempC: Double, diameter: Double, pitch: Double): Double {
    val currentRatio = (0.611 + 0.207 * (tempC.coerceIn(400.0, 1100.0) - 750.0) / 1000.0 +
        0.096 * ln(diameter / 0.5e-3)).coerceIn(0.40, 0.80)
    val atTwo = currentRatio * currentRatio
    return if (pitch <= 2.0) {
        atTwo * (0.7 + 0.3 * (max(pitch, 1.0) - 1.0))
    } else {
        1.0 - (1.0 - atTwo) * exp(-(pitch - 2.0) / 2.0)
    }
}

/** Outer surface temperature of the insulation when the wire is at [wireC]. */
fun insulationSurfaceC(cfg: WireConfig, wireC: Double): Double {
    val d = cfg.heatDiameterM
    val outer = d + 2.0 * cfg.insulationMm / 1000.0
    val shape = 2.0 * PI / ln(outer / d)
    var lo = min(cfg.ambientC, wireC)
    var hi = max(cfg.ambientC, wireC)
    repeat(40) {
        val mid = (lo + hi) / 2.0
        val conducted = shape * cfg.insulation.conductivity((wireC + mid) / 2.0) * (wireC - mid)
        val shed = bareLoss(mid, cfg.ambientC, outer, 0.90)
        if (conducted > shed) lo = mid else hi = mid
    }
    return lo
}

/** Heat the wire can get rid of, W per metre of wire, when it sits at [tempC]. */
fun lossPerMeter(cfg: WireConfig, tempC: Double): Double = cfg.coolingScale * modelLoss(cfg, tempC)

private fun modelLoss(cfg: WireConfig, tempC: Double): Double {
    val d = cfg.heatDiameterM
    return when (cfg.setup) {
        Setup.STRAIGHT, Setup.FOAM -> bareLoss(tempC, cfg.ambientC, d, cfg.alloy.emissivity)
        // The coil data is for round wire only, so ribbon gets no coil correction.
        Setup.COIL -> bareLoss(tempC, cfg.ambientC, d, cfg.alloy.emissivity) *
            (if (cfg.shape == Shape.ROUND) coilLossFraction(tempC, d, cfg.coilPitch) else 1.0)
        Setup.INSULATED -> {
            val surface = insulationSurfaceC(cfg, tempC)
            bareLoss(surface, cfg.ambientC, d + 2.0 * cfg.insulationMm / 1000.0, 0.90)
        }
    }
}

// ---------------------------------------------------------------- operating point

data class OperatingPoint(
    val tempC: Double,
    val amps: Double,
    val volts: Double,
    val watts: Double,
    val ohmsHot: Double,
    val ohmsCold: Double,
    val wattsPerMeter: Double,
    /** W per square cm of wire surface. */
    val surfaceLoad: Double,
    /** True when the steady-state temperature would be past the melting point. */
    val melts: Boolean,
    val outerC: Double?
)

private const val SOLVER_CEILING_C = 3000.0

private fun bisectTemp(ambientC: Double, tooHot: (Double) -> Boolean): Double {
    var lo = ambientC
    var hi = SOLVER_CEILING_C
    repeat(45) {
        val mid = (lo + hi) / 2.0
        if (tooHot(mid)) hi = mid else lo = mid
    }
    return (lo + hi) / 2.0
}

/** Point where the wire sits at [tempC]; also used to draw curves without solving. */
fun pointAtTemp(cfg: WireConfig, tempC: Double): OperatingPoint {
    val perMeter = cfg.ohmsPerMeter(tempC)
    val loss = lossPerMeter(cfg, tempC)
    val amps = sqrt(max(loss, 0.0) / perMeter)
    return build(cfg, tempC, amps, amps * perMeter * cfg.lengthM)
}

private fun build(cfg: WireConfig, tempC: Double, amps: Double, volts: Double): OperatingPoint {
    val watts = amps * volts
    val perMeter = watts / cfg.lengthM
    return OperatingPoint(
        tempC = tempC,
        amps = amps,
        volts = volts,
        watts = watts,
        ohmsHot = cfg.ohmsPerMeter(tempC) * cfg.lengthM,
        ohmsCold = cfg.ohmsPerMeter() * cfg.lengthM,
        wattsPerMeter = perMeter,
        surfaceLoad = perMeter / (PI * cfg.heatDiameterM) / 10_000.0,
        melts = tempC >= cfg.alloy.meltC,
        outerC = if (cfg.setup == Setup.INSULATED) insulationSurfaceC(cfg, min(tempC, cfg.alloy.meltC)) else null
    )
}

fun solveForCurrent(cfg: WireConfig, amps: Double): OperatingPoint {
    val t = bisectTemp(cfg.ambientC) { temp ->
        lossPerMeter(cfg, temp) > amps * amps * cfg.ohmsPerMeter(temp)
    }
    val ohms = cfg.ohmsPerMeter(t) * cfg.lengthM
    return build(cfg, t, amps, amps * ohms)
}

fun solveForVoltage(cfg: WireConfig, volts: Double): OperatingPoint {
    val voltsPerMeter = volts / cfg.lengthM
    val t = bisectTemp(cfg.ambientC) { temp ->
        lossPerMeter(cfg, temp) * cfg.ohmsPerMeter(temp) > voltsPerMeter * voltsPerMeter
    }
    val ohms = cfg.ohmsPerMeter(t) * cfg.lengthM
    return build(cfg, t, volts / ohms, volts)
}

/**
 * How far a published 80/20 ribbon design table (1200 F, 28 W/in2) sits from this model, as a current
 * ratio. The largest gap for the width range is used.
 */
fun ribbonCurrentGap(widthMm: Double): Double = if (widthMm < 0.79) 1.6 else 1.45

/** Worst-case version of a ribbon setup: less cooling, so the same input runs hotter. Null for round wire. */
fun hotCase(cfg: WireConfig): WireConfig? {
    if (cfg.shape != Shape.RIBBON) return null
    val gap = ribbonCurrentGap(cfg.widthMm)
    return cfg.copy(coolingScale = 1.0 / (gap * gap))
}
