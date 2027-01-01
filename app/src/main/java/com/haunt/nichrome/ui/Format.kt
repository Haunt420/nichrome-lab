package com.haunt.nichrome.ui

import com.haunt.nichrome.physics.M_PER_FT
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class Units(val fahrenheit: Boolean, val imperial: Boolean) {
    fun temp(c: Double): String =
        if (fahrenheit) "${(c * 9 / 5 + 32).roundToInt()} °F" else "${c.roundToInt()} °C"

    fun tempValue(c: Double): Double = if (fahrenheit) c * 9 / 5 + 32 else c

    fun tempFrom(value: Double): Double = if (fahrenheit) (value - 32) * 5 / 9 else value

    /** Imperial lengths are always inches, never decimal feet. */
    fun length(m: Double): String = if (imperial) {
        "${tick(m / M_PER_IN)} in"
    } else {
        if (m < 1) "${num(m * 100)} cm" else "${num(m)} m"
    }

    /** Number typed by the user (in or m) to metres. */
    fun lengthFrom(value: Double): Double = if (imperial) value * M_PER_IN else value

    val lengthUnit: String get() = if (imperial) "in" else "m"

    /** Ribbon width or thickness, in the preferred unit first. */
    fun size(mm: Double): String {
        val mmText = String.format(Locale.US, "%.2f mm", mm)
        val inText = String.format(Locale.US, "%.4f in", mm / 25.4)
        return if (imperial) "$inText · $mmText" else mmText
    }

    fun sizeFrom(value: Double): Double = if (imperial) value * 25.4 else value

    val sizeUnit: String get() = if (imperial) "in" else "mm"

    /** Resistance per ft or per m, from ohm/m. */
    fun perLength(ohmsPerM: Double): Double = if (imperial) ohmsPerM * M_PER_FT else ohmsPerM

    fun ohmsPerMFrom(value: Double): Double = if (imperial) value / M_PER_FT else value

    val resistanceUnit: String get() = if (imperial) "Ω/ft" else "Ω/m"
}

fun num(v: Double): String {
    val a = abs(v)
    val pattern = when {
        a >= 100 -> "%.0f"
        a >= 10 -> "%.1f"
        a >= 1 -> "%.2f"
        else -> "%.3f"
    }
    return String.format(Locale.US, pattern, v)
}
