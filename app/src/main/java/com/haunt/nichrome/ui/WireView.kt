package com.haunt.nichrome.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.haunt.nichrome.physics.OperatingPoint
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val HeatStops = listOf(
    20.0 to Color(0xFFB4C4B8),
    60.0 to Color(0xFFC9A27A),
    200.0 to Color(0xFFE08F5A),
    450.0 to Color(0xFFF26A2E),
    650.0 to Color(0xFFE8261A),
    850.0 to Color(0xFFFF4A0C),
    950.0 to Color(0xFFFF7A14),
    1100.0 to Color(0xFFFFC23A),
    1300.0 to Color(0xFFFFF0B0),
    1500.0 to Color(0xFFFFFFFF)
)

/** Wire colour at [tempC]: steel when cold, copper when warm, then roughly true glow colours. */
fun heatColor(tempC: Double): Color {
    if (tempC <= HeatStops.first().first) return HeatStops.first().second
    for (i in 1 until HeatStops.size) {
        val (t1, c1) = HeatStops[i]
        if (tempC <= t1) {
            val (t0, c0) = HeatStops[i - 1]
            return lerp(c0, c1, ((tempC - t0) / (t1 - t0)).toFloat())
        }
    }
    return HeatStops.last().second
}

private fun ramp(value: Double, from: Double, to: Double): Float =
    ((value - from) / (to - from)).coerceIn(0.0, 1.0).toFloat()

/**
 * The wire as it is mounted, strung between two terminals. Its colour and glow follow the
 * temperature, dots move faster with more current, and it parts when it would melt.
 */
@Composable
fun WireArt(cfg: WireConfig, op: OperatingPoint, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wire")
    // Read only while drawing, so the animation never recomposes the screen.
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )

    Canvas(modifier) { wire(cfg, op, phase.value) }
}

private fun DrawScope.wire(cfg: WireConfig, op: OperatingPoint, phase: Float) {
    val temp = if (op.melts) cfg.alloy.meltC else op.tempC
    val color = heatColor(temp)
    val ribbon = cfg.shape == Shape.RIBBON
    // Thicker drawing for thicker wire.
    val width = if (ribbon) (4f + cfg.widthMm.toFloat()).dp.toPx() else (2.5f + (40 - cfg.awg) / 26f * 2.5f).dp.toPx()
    val y = size.height / 2
    val post = 4.dp.toPx()
    val left = post
    val right = size.width - post

    if (cfg.setup == Setup.INSULATED) {
        val half = y * (0.5f + 0.5f * (cfg.insulationMm.toFloat() / 50f))
        val origin = Offset(size.width * 0.15f, y - half)
        val sleeve = Size(size.width * 0.7f, half * 2)
        val radius = CornerRadius(4.dp.toPx())
        drawRoundRect(Color(0x40D9C7A6), origin, sleeve, radius)
        drawRoundRect(Color(0x99D9C7A6), origin, sleeve, radius, style = Stroke(1.dp.toPx()))
    }

    val coil = cfg.setup == Setup.COIL
    val path = if (coil) {
        coilPath(cfg.coilPitch.toFloat(), left, right, y, y * 0.72f)
    } else {
        Path().apply {
            moveTo(left, y)
            lineTo(right, y)
        }
    }

    val warm = ramp(temp, 60.0, 220.0)
    val glow = ramp(temp, 525.0, 1000.0)
    if (warm > 0f) drawPath(path, color.copy(alpha = 0.18f * warm), style = rounded(width * 2.4f))
    if (glow > 0f) {
        listOf(5f to 0.10f, 3.5f to 0.18f).forEach { (scale, alpha) ->
            drawPath(path, color.copy(alpha = alpha * glow), style = rounded(width * scale))
        }
    }
    drawPath(path, color, style = rounded(if (coil) width * 0.6f else width))
    if (ribbon && !coil) {
        // Edge highlight so the strip reads as flat.
        drawLine(Cream.copy(alpha = 0.5f), Offset(left, y - width / 2), Offset(right, y - width / 2), 1.dp.toPx())
    }

    if (op.melts) {
        val centre = Offset(size.width / 2, y)
        drawRect(Needle, Offset(centre.x - 10.dp.toPx(), 0f), Size(20.dp.toPx(), size.height))
        for (i in 0 until 9) {
            val p = (phase + i / 9f) % 1f
            val dx = (i - 4) * 5.dp.toPx() * p
            val dy = (-1.2f * p + 2f * p * p) * y
            drawCircle(Amber.copy(alpha = 1f - p), 2.dp.toPx(), Offset(centre.x + dx, y + dy))
        }
    } else if (!coil) {
        // Current markers: more amps, faster.
        val speed = (1 + op.amps / 4).toInt().coerceAtMost(6)
        for (i in 0 until 9) {
            val p = (i / 9f + phase * speed / 9f) % 1f
            drawCircle(Cream.copy(alpha = 0.7f), 1.5f.dp.toPx(), Offset(left + (right - left) * p, y))
        }
    }

    if (cfg.setup == Setup.FOAM) {
        val x = size.width * 0.34f
        val block = size.width * 0.32f
        val kerf = 2.dp.toPx() + width / 2
        listOf(Offset(x, 0f) to y - kerf, Offset(x, y + kerf) to size.height - y - kerf).forEach { (origin, height) ->
            if (height > 0f) {
                drawRect(Safe.copy(alpha = 0.16f), origin, Size(block, height))
                drawRect(Safe.copy(alpha = 0.6f), origin, Size(block, height), style = Stroke(1.dp.toPx()))
            }
        }
    }

    // Terminals.
    listOf(0f, size.width - post).forEach { x ->
        drawRect(Sage, Offset(x, y * 0.2f), Size(post, y * 1.6f))
    }
}

private fun rounded(width: Float) = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun coilPath(pitch: Float, left: Float, right: Float, y: Float, radius: Float): Path {
    val start = left + (right - left) * 0.04f
    val end = right - (right - left) * 0.04f
    val turns = (52f / pitch).coerceIn(10f, 34f)
    val advance = (end - start) / turns
    val steps = 900
    return Path().apply {
        moveTo(left, y)
        lineTo(start, y)
        for (i in 0..steps) {
            val f = i / steps.toFloat()
            val angle = f * turns * 2f * PI.toFloat()
            val x = start + (end - start) * f + sin(angle) * advance * 0.5f
            lineTo(x, y - radius * cos(angle))
        }
        lineTo(end, y)
        lineTo(right, y)
    }
}
