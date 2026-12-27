package com.haunt.nichrome.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

data class Curve(val label: String, val color: Color, val points: List<Pair<Double, Double>>)

data class HLine(val y: Double, val label: String, val color: Color)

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
    val style = TextStyle(color = Dim, fontSize = 10.sp)

    Canvas(
        modifier
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val left = 40.dp.toPx()
                    val width = size.width - left - 6.dp.toPx()
                    pick(((pos.x - left) / width).coerceIn(0f, 1f) * currentMax)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val left = 40.dp.toPx()
                    val width = size.width - left - 6.dp.toPx()
                    pick(((change.position.x - left) / width).coerceIn(0f, 1f) * currentMax)
                }
            }
    ) {
        val left = 40.dp.toPx()
        val top = 6.dp.toPx()
        val width = size.width - left - 6.dp.toPx()
        val height = size.height - top - 18.dp.toPx()

        fun sx(x: Double) = left + (x / xMax).toFloat() * width
        fun sy(y: Double) = top + height - (y / yMax).toFloat() * height

        for (i in 0..4) {
            val y = yMax * i / 4
            drawLine(Color(0x22FFFFFF), Offset(left, sy(y)), Offset(left + width, sy(y)))
            val label = measurer.measure(y.roundToInt().toString(), style)
            drawText(label, topLeft = Offset(left - label.size.width - 4.dp.toPx(), sy(y) - label.size.height / 2))
            val x = xMax * i / 4
            val xLabel = measurer.measure(num(x) + if (i == 4) " $xUnit" else "", style)
            val xPos = (sx(x) - xLabel.size.width / 2).coerceAtMost(size.width - xLabel.size.width)
            drawText(xLabel, topLeft = Offset(xPos, top + height + 3.dp.toPx()))
        }

        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        lines.filter { it.y <= yMax }.forEach { line ->
            drawLine(line.color, Offset(left, sy(line.y)), Offset(left + width, sy(line.y)), 1.dp.toPx(), pathEffect = dash)
            val label = measurer.measure(line.label, style.copy(color = line.color))
            drawText(label, topLeft = Offset(left + 4.dp.toPx(), sy(line.y) - label.size.height))
        }

        clipRect(left, top, left + width, top + height) {
            curves.forEach { curve ->
                val path = Path()
                curve.points.forEachIndexed { index, (x, y) ->
                    if (index == 0) path.moveTo(sx(x), sy(y)) else path.lineTo(sx(x), sy(y))
                }
                drawPath(path, curve.color, style = Stroke(width = 2.dp.toPx()))
            }
        }

        val mx = sx(marker.first.coerceIn(0.0, xMax))
        val my = sy(marker.second.coerceIn(0.0, yMax))
        drawLine(Color(0x66FFFFFF), Offset(mx, top), Offset(mx, top + height), 1.dp.toPx())
        drawCircle(Bright, 6.dp.toPx(), Offset(mx, my))
        drawCircle(Crimson, 3.5.dp.toPx(), Offset(mx, my))
        drawRect(Edge, Offset(left, top), Size(width, height), style = Stroke(1.dp.toPx()))
    }
}
