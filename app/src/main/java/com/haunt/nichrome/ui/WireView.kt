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
import com.haunt.nichrome.physics.OperatingPoint
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val HeatStops = listOf(
    20.0 to Color(0xFF93A5C9),
    60.0 to Color(0xFFC9A27A),
    200.0 to Color(0xFFFF8A1E),
    450.0 to Color(0xFFFF5A1F),
    650.0 to Color(0xFFE8261A),
    850.0 to Color(0xFFFF4A0C),
    950.0 to Color(0xFFFF7A14),
    1100.0 to Color(0xFFFFC23A),
    1300.0 to Color(0xFFFFF0B0),
    1500.0 to Color(0xFFFFFFFF)
)

/** Wire colour at [tempC]: steel when cold, orange when hot, then roughly true glow colours. */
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

// The stage is laid out on a 352 x 112 grid, the size used in the design.
private const val GRID_W = 352f
private const val GRID_H = 112f
private const val WIRE_Y = 90f
private const val LEFT = 33f
private const val RIGHT = 319f

private val MainArc = listOf(
    44f to 38f, 68f to 22f, 86f to 33f, 110f to 11f, 133f to 29f, 157f to 17f, 175f to 40f,
    197f to 13f, 221f to 28f, 245f to 9f, 263f to 31f, 287f to 19f, 308f to 38f
)
private val SecondArc = listOf(
    44f to 42f, 66f to 53f, 90f to 45f, 115f to 59f, 140f to 47f, 171f to 60f,
    199f to 49f, 229f to 63f, 261f to 47f, 285f to 55f, 308f to 42f
)
/** Forks off the main arc: index of the point each one starts from, and its offset. */
private val Forks = listOf(3 to (-7f to -9f), 7 to (9f to -10f), 9 to (-4f to -8f), 2 to (-6f to 13f), 10 to (9f to 12f))

/** Two coil posts, an arc between the toroids, and the wire under test strung between them. */
@Composable
fun CoilStage(cfg: WireConfig, op: OperatingPoint, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "stage")
    // Read only while drawing, so the animation never recomposes the screen.
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )

    Canvas(modifier) {
        val t = phase.value
        val sx = size.width / GRID_W
        val sy = size.height / GRID_H
        val u = min(sx, sy)
        fun at(x: Float, y: Float) = Offset(x * sx, y * sy)

        posts(sx, sy, u)
        arcs(t, sx, sy, u)
        wire(cfg, op, t, sx, sy, u)
    }
}

private fun DrawScope.posts(sx: Float, sy: Float, u: Float) {
    listOf(15f, 319f).forEach { x ->
        val origin = Offset(x * sx, 46f * sy)
        val post = Size(18f * sx, 60f * sy)
        drawRect(Raised, origin, post)
        drawRect(Edge, origin, post, style = Stroke(u))
        for (i in 0..6) {
            val y = (54f + 7f * i) * sy
            drawLine(Surge, Offset(x * sx, y), Offset((x + 18f) * sx, y), 1.5f * u)
        }
        val toroid = Offset((x - 12f) * sx, 31f * sy)
        val ring = Size(42f * sx, 18f * sy)
        drawOval(Raised, toroid, ring)
        drawOval(Dim, toroid, ring, style = Stroke(1.5f * u))
    }
}

private fun DrawScope.arcs(phase: Float, sx: Float, sy: Float, u: Float) {
    // The arc snaps between a few shapes, which reads as crackle.
    val frame = (phase * 14).toInt()
    fun jitter(i: Int, last: Int, salt: Int): Float =
        if (i == 0 || i == last) 0f else (((i * 37 + frame * 53 + salt) % 7) - 3) * 0.9f

    fun points(source: List<Pair<Float, Float>>, salt: Int) = source.mapIndexed { i, (x, y) ->
        Offset(x * sx, (y + jitter(i, source.lastIndex, salt)) * sy)
    }

    fun pathOf(points: List<Offset>) = Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
    }

    val main = points(MainArc, 0)
    val mainPath = pathOf(main)
    drawPath(mainPath, Arc.copy(alpha = 0.18f), style = Stroke(9f * u, join = StrokeJoin.Round))
    drawPath(mainPath, Arc, style = Stroke(2.5f * u))
    drawPath(pathOf(points(SecondArc, 4)), Corona.copy(alpha = 0.85f), style = Stroke(1.5f * u))
    Forks.forEach { (index, delta) ->
        val from = main[index]
        drawLine(Arc.copy(alpha = 0.8f), from, Offset(from.x + delta.first * sx, from.y + delta.second * sy), 1.5f * u)
    }
}

private fun DrawScope.wire(
    cfg: WireConfig,
    op: OperatingPoint,
    phase: Float,
    sx: Float,
    sy: Float,
    u: Float
) {
    val temp = if (op.melts) cfg.alloy.meltC else op.tempC
    val color = heatColor(temp)
    val ribbon = cfg.shape == Shape.RIBBON
    // Thicker drawing for thicker wire.
    val width = u * if (ribbon) 4f + cfg.widthMm.toFloat() * 1.4f else 2.4f + (40 - cfg.awg) / 26f * 2.6f
    val y = WIRE_Y * sy
    val left = LEFT * sx
    val right = RIGHT * sx

    if (cfg.setup == Setup.INSULATED) {
        val half = (8f + cfg.insulationMm.toFloat() * 0.24f) * sy
        val origin = Offset(56f * sx, y - half)
        val sleeve = Size(240f * sx, half * 2)
        val radius = CornerRadius(6f * u)
        drawRoundRect(Color(0x40B9A98F), origin, sleeve, radius)
        drawRoundRect(Color(0x99B9A98F), origin, sleeve, radius, style = Stroke(u))
    }

    val coil = cfg.setup == Setup.COIL
    val path = if (coil) {
        coilPath(cfg.coilPitch.toFloat(), sx, sy)
    } else {
        Path().apply {
            moveTo(left, y)
            lineTo(right, y)
        }
    }

    val warm = ramp(temp, 60.0, 220.0)
    val glow = ramp(temp, 525.0, 1000.0)
    if (warm > 0f) {
        val halo = if (coil) width * 2.2f else width * 3.2f
        drawPath(path, color.copy(alpha = 0.2f * warm), style = rounded(halo))
    }
    if (glow > 0f) {
        listOf(6f to 0.10f, 4f to 0.18f).forEach { (scale, alpha) ->
            drawPath(path, color.copy(alpha = alpha * glow), style = rounded(width * scale))
        }
    }
    drawPath(path, color, style = rounded(if (coil) width * 0.75f else width))
    if (!coil && temp >= 200.0) {
        drawLine(Color(0xFFFFD9B0), Offset(left, y), Offset(right, y), u)
    }
    if (ribbon && !coil) {
        // Edge highlight so the strip reads as flat.
        drawLine(Bright.copy(alpha = 0.4f), Offset(left, y - width / 2), Offset(right, y - width / 2), u)
    }

    if (op.melts) {
        val centre = Offset(size.width / 2, y)
        drawCircle(Ink, radius = 15f * u, center = centre)
        for (i in 0 until 9) {
            val p = (phase + i / 9f) % 1f
            val dx = (i - 4) * 7f * u * p
            val dy = (-36f * p + 62f * p * p) * sy
            drawCircle(Volt.copy(alpha = 1f - p), 2.5f * u, Offset(centre.x + dx, y + dy))
        }
    } else if (!coil) {
        // Current markers: more amps, faster.
        val speed = (1 + op.amps / 4).toInt().coerceAtMost(6)
        for (i in 0 until 7) {
            val p = (i / 7f + phase * speed / 7f) % 1f
            drawCircle(Bright.copy(alpha = 0.6f), 1.5f * u, Offset(left + (right - left) * p, y))
        }
    }

    if (cfg.setup == Setup.FOAM) {
        val x = 120f * sx
        val block = 112f * sx
        val kerf = 6f * sy + width / 2
        listOf(Offset(x, y - 24f * sy) to Size(block, 24f * sy - kerf), Offset(x, y + kerf) to Size(block, 18f * sy - kerf))
            .forEach { (origin, extent) ->
                if (extent.height > 0f) {
                    drawRect(Arc.copy(alpha = 0.16f), origin, extent)
                    drawRect(Arc.copy(alpha = 0.6f), origin, extent, style = Stroke(u))
                }
            }
    }

    val heat = ramp(temp, 60.0, 260.0)
    if (heat > 0f) {
        listOf(96f, 176f, 256f).forEachIndexed { i, x ->
            val p = (phase + i * 0.33f) % 1f
            val base = (80f - 6f * p) * sy - if (coil) 6f * sy else 0f
            val squiggle = Path().apply {
                moveTo(x * sx, base)
                relativeCubicTo(-5f * sx, -6f * sy, 5f * sx, -9f * sy, 0f, -16f * sy)
            }
            drawPath(squiggle, Hot.copy(alpha = 0.65f * heat * (1f - 0.7f * p)), style = Stroke(1.5f * u))
        }
    }
}

private fun rounded(width: Float) = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun coilPath(pitch: Float, sx: Float, sy: Float): Path {
    val start = 44f
    val end = 308f
    val turns = (44f / pitch).coerceIn(8f, 28f)
    val radius = 12f
    val advance = (end - start) / turns
    val steps = 900
    return Path().apply {
        moveTo(LEFT * sx, WIRE_Y * sy)
        lineTo(start * sx, WIRE_Y * sy)
        for (i in 0..steps) {
            val f = i / steps.toFloat()
            val angle = f * turns * 2f * PI.toFloat()
            val x = start + (end - start) * f + sin(angle) * advance * 0.5f
            lineTo(x * sx, (WIRE_Y - radius * cos(angle)) * sy)
        }
        lineTo(end * sx, WIRE_Y * sy)
        lineTo(RIGHT * sx, WIRE_Y * sy)
    }
}
