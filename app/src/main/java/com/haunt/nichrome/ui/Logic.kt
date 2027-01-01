package com.haunt.nichrome.ui

import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.OperatingPoint
import com.haunt.nichrome.physics.SafetyReport
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.assess
import com.haunt.nichrome.physics.hotCase
import com.haunt.nichrome.physics.solveForCurrent
import com.haunt.nichrome.physics.solveForVoltage
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToLong

// Screen logic with no Android or Compose in it, so it can be unit tested.

const val M_PER_IN = 0.0254

val VOLTS_RANGE = 0.1..120.0
val AMPS_RANGE = 0.05..100.0
val SUPPLY_RANGE = 0.002..1000.0
/** 1 to 600 inches. */
val LENGTH_RANGE = 0.0254..15.24
val WIDTH_RANGE = 0.2..6.0
val THICKNESS_RANGE = 0.04..0.6
val MEASURED_RANGE = 0.05..500.0

/** Which of the two linked values stays put when the wire changes: the one last touched. */
enum class Drive { AMPS, VOLTS }

enum class Compare(val label: String) {
    NONE("Just this"), GAUGE("Sizes"), ALLOY("Alloys"), LENGTH("Lengths")
}

enum class Plot(val label: String) { TEMP("Temperature"), WATTS("Watts") }

enum class Tab(val label: String) {
    POWER("Power"), WIRE("Wire"), SETUP("Setup"), CHART("Chart"), TABLES("Tables")
}

enum class TableView(val label: String) { OHMS("Resistance"), SOURCES("Power sources") }

/** Slider position 0..1 for [value]. [log] gives fine control at the low end of wide ranges. */
fun fractionOf(value: Double, range: ClosedFloatingPointRange<Double>, log: Boolean): Float {
    val lo = range.start
    val hi = range.endInclusive
    val v = value.coerceIn(lo, hi)
    return (if (log) ln(v / lo) / ln(hi / lo) else (v - lo) / (hi - lo)).toFloat()
}

fun valueAt(fraction: Float, range: ClosedFloatingPointRange<Double>, log: Boolean): Double {
    val lo = range.start
    val hi = range.endInclusive
    val f = fraction.coerceIn(0f, 1f).toDouble()
    return if (log) lo * (hi / lo).pow(f) else lo + (hi - lo) * f
}

class Reading(
    val cfg: WireConfig,
    val op: OperatingPoint,
    /** Hotter second estimate for ribbon; null for round wire. */
    val hot: OperatingPoint?,
    val report: SafetyReport
)

fun computeReading(cfg: WireConfig, drive: Drive, amps: Double, volts: Double, supplyMax: Double): Reading {
    fun solve(c: WireConfig) = if (drive == Drive.AMPS) solveForCurrent(c, amps) else solveForVoltage(c, volts)
    val op = solve(cfg)
    // Ribbon temperatures are uncertain, so its safety rating uses the hotter case.
    val hot = hotCase(cfg)?.let { solve(it) }
    val rated = if (hot == null) op else op.copy(tempC = hot.tempC, melts = hot.melts)
    return Reading(cfg, op, hot, assess(cfg, rated, supplyMax))
}

/** [m] in inches, without the float noise that would put 6.0 below 6. */
private fun toInches(m: Double): Double = Math.round(m / M_PER_IN * 1e6) / 1e6

/** Quarter inches on short pieces, half inches up to 4 ft, whole inches beyond. */
private fun inchStep(inches: Double): Double = when {
    inches < 6 -> 0.25
    inches < 48 -> 0.5
    else -> 1.0
}

/** Where a dragged length lands, so the slider gives cuttable sizes. Typed values are not snapped. */
fun snapLength(m: Double): Double {
    val inches = toInches(m)
    val step = inchStep(inches)
    return Math.round(inches / step) * step * M_PER_IN
}

/** The next inch step above (+1) or below (-1) [m]. */
fun nudgeLength(m: Double, direction: Int): Double {
    val inches = toInches(m)
    val step = inchStep(inches)
    val at = inches / step
    val next = if (direction > 0) floor(at + 1e-6) + 1 else ceil(at - 1e-6) - 1
    return next * step * M_PER_IN
}

enum class SourceStatus(val label: String) { OK("can supply"), CLOSE("close to limit"), OVER("overloaded") }

fun sourceStatus(draw: Double, maxAmps: Double): SourceStatus = when {
    draw > maxAmps -> SourceStatus.OVER
    draw > maxAmps * 0.8 -> SourceStatus.CLOSE
    else -> SourceStatus.OK
}

fun ampsText(a: Double): String = if (a < 0.1) "${tick(a * 1000)} mA" else "${num(a)} A"

/** A rated limit, without padding zeros: 15 A, 4 mA. */
fun limitText(a: Double): String = if (a < 0.1) "${tick(a * 1000)} mA" else "${tick(a)} A"

/** A number with no padding zeros: 6, 12.5, 0.004. */
fun tick(v: Double): String {
    if (v == v.roundToLong().toDouble()) return v.roundToLong().toString()
    val text = String.format(Locale.US, if (v < 0.01) "%.4f" else "%.2f", v)
    return text.trimEnd('0').trimEnd('.')
}

private val NiceSteps = doubleArrayOf(1.0, 1.5, 2.0, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0)

/** Next round axis end at or above [v]. */
fun niceCeil(v: Double): Double {
    if (v <= 0.0 || !v.isFinite()) return 1.0
    val scale = 10.0.pow(floor(log10(v)))
    val m = NiceSteps.firstOrNull { it * scale >= v * 0.999999 } ?: 10.0
    return m * scale
}

/** Gridline count that lands on round numbers for an axis made by [niceCeil]. */
fun divisionsFor(max: Double): Int {
    if (max <= 0.0 || !max.isFinite()) return 4
    val m = max / 10.0.pow(floor(log10(max)))
    return when ((m * 10).roundToLong()) {
        10L -> 5
        15L -> 3
        30L, 60L -> 6
        50L -> 5
        else -> 4
    }
}

fun shortName(alloy: Alloy): String = alloy.label.removePrefix("NiCr ").removePrefix("Kanthal ")

class Series(val label: String, val cfg: WireConfig, val selected: Boolean)

/** The wires drawn on the chart. The selected one keeps any measured resistance; others are calculated. */
fun chartSeries(cfg: WireConfig, compare: Compare, units: Units): List<Series> {
    val calc = cfg.copy(measuredOhmsPerM = null)
    val round = cfg.shape == Shape.ROUND
    fun series(label: String, other: WireConfig, selected: Boolean) =
        Series(if (selected) "$label (yours)" else label, if (selected) cfg else other, selected)

    return when (compare) {
        Compare.NONE -> {
            val size = if (round) "${cfg.awg} AWG" else "${num(cfg.widthMm)}×${num(cfg.thicknessMm)} mm"
            listOf(Series("$size ${cfg.alloy.label}", cfg, true))
        }
        Compare.GAUGE -> if (round) {
            listOf(cfg.awg - 4, cfg.awg - 2, cfg.awg, cfg.awg + 2)
                .filter { it in 14..40 }
                .mapIndexed { i, g -> series(if (i == 0) "$g AWG" else "$g", calc.copy(awg = g), g == cfg.awg) }
        } else {
            listOf(0.5, 1.0, 1.5, 2.0).map {
                series("${num(cfg.widthMm * it)} mm", calc.copy(widthMm = cfg.widthMm * it), it == 1.0)
            }
        }
        Compare.ALLOY -> Alloy.values().map { series(shortName(it), calc.copy(alloy = it), it == cfg.alloy) }
        Compare.LENGTH -> listOf(0.5, 1.0, 2.0).map {
            series(units.length(cfg.lengthM * it), cfg.copy(lengthM = cfg.lengthM * it), it == 1.0)
        }
    }
}
