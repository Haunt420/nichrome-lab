package com.haunt.nichrome.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp

data class Curve(val color: Color, val points: List<Pair<Double, Double>>, val thick: Boolean)

/** A level across the chart. [strong] draws it solid. */
data class HLine(val y: Double, val label: String, val color: Color, val strong: Boolean)

private val PlotLeft = 44.dp
private val PlotEnd = 2.dp
private val PlotBottom = 22.dp

/** Line chart. Tap or drag sideways to set the input value. */
@Composable
fun Chart(
    curves: List<Curve>,
    xMax: Double,
    yMax: Double,
    marker: Pair<Double, Double>,
    lines: List<HLine>,
    xUnit: String,
    onPick: (Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val pick by rememberUpdatedState(onPick)
    val currentMax by rememberUpdatedState(xMax)
    val style = Type.small.copy(color = Sage)

    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val left = PlotLeft.toPx()
                    val width = size.width - left - PlotEnd.toPx()
                    pick(((pos.x - left) / width).coerceIn(0f, 1f) * currentMax)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val left = PlotLeft.toPx()
                    val width = size.width - left - PlotEnd.toPx()
                    pick(((change.position.x - left) / width).coerceIn(0f, 1f) * currentMax)
                }
            }
    ) {
        val left = PlotLeft.toPx()
        val top = 8.dp.toPx()
        val width = size.width - left - PlotEnd.toPx()
        val height = size.height - top - PlotBottom.toPx()
        if (width <= 0f || height <= 0f) return@Canvas

        fun sx(x: Double) = left + (x / xMax).toFloat() * width
        fun sy(y: Double) = top + height - (y / yMax).toFloat() * height

        for (i in 0..4) {
            val y = yMax * i / 4
            drawLine(Bough.copy(alpha = 0.6f), Offset(left, sy(y)), Offset(left + width, sy(y)), 1.dp.toPx())
            val label = measurer.measure(tick(y), style)
            drawText(label, topLeft = Offset(left - label.size.width - 8.dp.toPx(), sy(y) - label.size.height / 2))
        }
        val divisions = divisionsFor(xMax)
        for (i in 0..divisions) {
            val x = xMax * i / divisions
            drawLine(Bough.copy(alpha = 0.6f), Offset(sx(x), top), Offset(sx(x), top + height), 1.dp.toPx())
            val ends = i == 0 || i == divisions
            val label = measurer.measure(tick(x) + if (ends) " $xUnit" else "", style)
            val xPos = (sx(x) - label.size.width / 2).coerceIn(left, (size.width - label.size.width).coerceAtLeast(left))
            drawText(label, topLeft = Offset(xPos, top + height + 4.dp.toPx()))
        }

        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
        lines.filter { it.y <= yMax }.forEach { line ->
            drawLine(
                if (line.strong) line.color else line.color.copy(alpha = 0.5f),
                Offset(left, sy(line.y)),
                Offset(left + width, sy(line.y)),
                if (line.strong) 2.dp.toPx() else 1.dp.toPx(),
                pathEffect = if (line.strong) null else dash
            )
            if (line.label.isNotEmpty()) {
                val label = measurer.measure(line.label, style.copy(color = line.color))
                // On the right, clear of the curves' crowded start.
                drawText(label, topLeft = Offset(left + width - label.size.width - 4.dp.toPx(), sy(line.y) - label.size.height))
            }
        }

        clipRect(left, top, left + width, top + height) {
            // Thick (selected) curve last so it sits on top.
            curves.sortedBy { it.thick }.forEach { curve ->
                val path = Path()
                curve.points.forEachIndexed { index, (x, y) ->
                    if (index == 0) path.moveTo(sx(x), sy(y)) else path.lineTo(sx(x), sy(y))
                }
                val stroke = if (curve.thick) 4.dp.toPx() else 2.dp.toPx()
                drawPath(path, curve.color, style = Stroke(width = stroke, join = StrokeJoin.Round))
            }
        }

        val mx = sx(marker.first.coerceIn(0.0, xMax))
        val my = sy(marker.second.coerceIn(0.0, yMax))
        drawLine(Cream.copy(alpha = 0.45f), Offset(mx, top), Offset(mx, top + height), 1.dp.toPx())
        drawCircle(Pine, 8.dp.toPx(), Offset(mx, my))
        drawCircle(Cream, 6.dp.toPx(), Offset(mx, my))
    }
}
