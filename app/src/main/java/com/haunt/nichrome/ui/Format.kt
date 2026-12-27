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

    fun length(m: Double): String = if (imperial) {
        val ft = m / M_PER_FT
        if (ft < 1) "${num(ft * 12)} in" else "${num(ft)} ft"
    } else {
        if (m < 1) "${num(m * 100)} cm" else "${num(m)} m"
    }

    /** Number typed by the user (ft or m) to metres. */
    fun lengthFrom(value: Double): Double = if (imperial) value * M_PER_FT else value

    val lengthUnit: String get() = if (imperial) "ft" else "m"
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
