package com.haunt.nichrome.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

private val GlowStops = listOf(
    20.0 to Color(0xFF6E6A6C),
    400.0 to Color(0xFF6E5558),
    525.0 to Color(0xFF6A1010),
    700.0 to Color(0xFFB81D0F),
    850.0 to Color(0xFFF0400C),
    950.0 to Color(0xFFFF7A14),
    1100.0 to Color(0xFFFFC23A),
    1300.0 to Color(0xFFFFF0B0),
    1500.0 to Color(0xFFFFFFFF)
)

/** Approximate incandescence colour of metal at [tempC]. */
fun glowColor(tempC: Double): Color {
    if (tempC <= GlowStops.first().first) return GlowStops.first().second
    for (i in 1 until GlowStops.size) {
        val (t1, c1) = GlowStops[i]
        if (tempC <= t1) {
            val (t0, c0) = GlowStops[i - 1]
            return lerp(c0, c1, ((tempC - t0) / (t1 - t0)).toFloat())
        }
    }
    return GlowStops.last().second
}

@Composable
fun WireView(cfg: WireConfig, op: OperatingPoint, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wire")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )

    Canvas(modifier) {
        val left = 22.dp.toPx()
        val right = size.width - 22.dp.toPx()
        val mid = size.height * 0.6f
        val color = glowColor(op.tempC)
        // Thicker drawing for thicker gauge (14 AWG thickest, 40 thinnest).
        val ribbon = cfg.shape == Shape.RIBBON
        val thickness = if (ribbon) {
            (5f + cfg.widthMm.toFloat() * 1.8f).dp.toPx()
        } else {
            (2f + (40 - cfg.awg) / 26f * 5f).dp.toPx()
        }

        if (cfg.setup == Setup.INSULATED) {
            val half = (12f + cfg.insulationMm.toFloat() * 0.36f).dp.toPx()
            drawRoundRect(
                Color(0x55B9A98F),
                topLeft = Offset(left + 16.dp.toPx(), mid - half),
                size = Size(right - left - 32.dp.toPx(), half * 2),
                cornerRadius = CornerRadius(12.dp.toPx())
            )
        }

        val path = if (cfg.setup == Setup.COIL) {
            coilPath(left, right, mid, cfg.coilPitch.toFloat())
        } else {
            Path().apply {
                moveTo(left, mid)
                lineTo(right, mid)
            }
        }

        val broken = op.melts
        val glow = ((op.tempC - 450.0) / 700.0).coerceIn(0.0, 1.0).toFloat()
        if (glow > 0f) {
            listOf(6f to 0.07f, 3.5f to 0.14f, 2f to 0.28f).forEach { (scale, alpha) ->
                drawPath(path, color.copy(alpha = alpha * glow), style = round(thickness * scale))
            }
        }
        drawPath(path, color, style = round(thickness))
        if (ribbon) {
            // Edge highlight so the strip reads as flat.
            drawLine(
                Bright.copy(alpha = 0.35f),
                Offset(left, mid - thickness / 2),
                Offset(right, mid - thickness / 2),
                1.dp.toPx()
            )
        }

        if (broken) {
            val cx = size.width / 2
            drawCircle(Ink, radius = 16.dp.toPx(), center = Offset(cx, mid))
            for (i in 0 until 9) {
                val p = (phase + i / 9f) % 1f
                val dx = (i - 4) * 7.dp.toPx() * p
                val dy = (-40f * p + 70f * p * p).dp.toPx()
                drawCircle(Color(0xFFFFC23A).copy(alpha = 1f - p), 2.5.dp.toPx(), Offset(cx + dx, mid + dy))
            }
        } else if (op.amps > 0 && cfg.setup != Setup.COIL) {
            // Current flow markers: more amps, faster.
            val speed = (1 + op.amps / 4).toInt().coerceAtMost(6)
            for (i in 0 until 8) {
                val p = (i / 8f + phase * speed / 8f) % 1f
                drawCircle(Bright.copy(alpha = 0.55f), 1.8.dp.toPx(), Offset(left + (right - left) * p, mid))
            }
        }

        if (cfg.setup == Setup.FOAM) {
            val x = size.width * 0.35f
            val w = size.width * 0.30f
            val block = Color(0x5578C8FF)
            val kerf = 7.dp.toPx()
            drawRect(block, Offset(x, mid - 36.dp.toPx()), Size(w, 36.dp.toPx() - kerf))
            drawRect(block, Offset(x, mid + kerf), Size(w, 24.dp.toPx()))
        }

        heatWaves(op, phase, left, right, mid)

        // Terminals
        listOf(left, right).forEach { x ->
            drawRoundRect(
                Color(0xFF8A8F98),
                topLeft = Offset(x - 8.dp.toPx(), mid - 12.dp.toPx()),
                size = Size(16.dp.toPx(), 24.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
        }
    }
}

private fun round(width: Float) = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)

private fun DrawScope.coilPath(left: Float, right: Float, mid: Float, pitch: Float): Path {
    val start = left + 18.dp.toPx()
    val end = right - 18.dp.toPx()
    val turns = (22f / pitch).coerceIn(4f, 20f)
    val radius = 17.dp.toPx()
    val advance = (end - start) / turns
    val steps = 600
    return Path().apply {
        moveTo(left, mid)
        lineTo(start, mid)
        for (i in 0..steps) {
            val u = i / steps.toFloat()
            val angle = u * turns * 2f * PI.toFloat()
            val x = start + (end - start) * u + sin(angle) * advance * 0.45f
            val y = mid - radius * cos(angle)
            lineTo(x, y)
        }
        lineTo(end, mid)
        lineTo(right, mid)
    }
}

private fun DrawScope.heatWaves(op: OperatingPoint, phase: Float, left: Float, right: Float, mid: Float) {
    val strength = ((op.tempC - 50.0) / 600.0).coerceIn(0.0, 1.0).toFloat()
    if (strength <= 0f) return
    val rise = mid * 0.75f
    for (i in 1..6) {
        val x = left + (right - left) * i / 7f
        val p = (phase + i * 0.37f) % 1f
        val base = mid - 20.dp.toPx() - rise * p * 0.6f
        val path = Path()
        for (s in 0..16) {
            val u = s / 16f
            val px = x + sin((u * 2f + phase * 2f + i) * PI.toFloat()) * 4.dp.toPx()
            val py = base - u * rise * 0.35f
            if (s == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        drawPath(path, Color(0xFFFF8A5C).copy(alpha = strength * (1f - p) * 0.6f), style = round(2.dp.toPx()))
    }
}
