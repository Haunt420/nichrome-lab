package com.haunt.nichrome.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haunt.nichrome.physics.Level
import com.haunt.nichrome.physics.OperatingPoint
import kotlin.math.roundToInt

/** App name on the left; the wire being worked out on the right. Tap it to change the wire. */
@Composable
fun AppBar(summary: String, onWire: () -> Unit) {
    // Narrow phones need smaller lettering to fit the name beside the wire.
    val narrow = LocalConfiguration.current.screenWidthDp < 380
    Row(
        Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Glyph(Icons.Bolt, Copper, Modifier.size(20.dp))
        Text(
            "Nichrome Lab",
            style = if (narrow) Type.title.copy(fontSize = 15.sp) else Type.title,
            color = Cream,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        Row(
            Modifier
                .height(40.dp)
                .clip(Corner)
                .background(Needle)
                .clickable(onClickLabel = "Change the wire", role = Role.Button, onClick = onWire)
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(summary, style = if (narrow) Type.action.copy(fontSize = 13.sp) else Type.action, color = Cream, maxLines = 1)
            Glyph(Icons.Chevron, Sage, Modifier.size(16.dp))
        }
    }
}

private fun levelIcon(level: Level) = when (level) {
    Level.SAFE -> Icons.Check
    Level.CRITICAL -> Icons.Stop
    else -> Icons.Warning
}

private fun levelWord(level: Level) = level.label.lowercase().replaceFirstChar { it.uppercase() }

/** Icon and word together, so the rating never rests on colour alone. */
@Composable
fun Rating(level: Level, modifier: Modifier = Modifier) {
    val color = levelColor(level)
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = "Safety level ${levelWord(level)}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Glyph(levelIcon(level), color, Modifier.size(24.dp))
        Text(levelWord(level), style = Type.rating, color = color, maxLines = 1)
    }
}

private fun degrees(c: Double, units: Units) = units.tempValue(c).roundToInt().toString()

/**
 * Temperature, rating, the wire itself, where that sits between cold and the alloy's limit, and the
 * worst warning. [short] squeezes it for small screens.
 */
@Composable
fun ResultPanel(reading: Reading, units: Units, short: Boolean, onNotes: () -> Unit) {
    val op = reading.op
    val report = reading.report
    Column(
        Modifier.fillMaxWidth().background(Needle).padding(start = 16.dp, end = 16.dp, top = if (short) 8.dp else 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (short) 4.dp else 8.dp)
    ) {
        Row(Modifier.fillMaxWidth().height(if (short) 58.dp else 72.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                if (op.melts) {
                    Text("Burns out", style = Type.temp.copy(fontSize = 44.sp), color = Ember, maxLines = 1, modifier = Modifier.lineBox(52.sp))
                } else {
                    Text(
                        degrees(op.tempC, units),
                        style = if (short) Type.temp.copy(fontSize = 64.sp) else Type.temp,
                        color = Cream,
                        maxLines = 1,
                        modifier = Modifier.lineBox(if (short) 58.sp else 72.sp)
                    )
                    Column(Modifier.padding(start = 4.dp)) {
                        Text(if (units.fahrenheit) "°F" else "°C", style = Type.rating, color = Copper)
                        val other = units.copy(fahrenheit = !units.fahrenheit)
                        Text(other.temp(op.tempC), style = Type.small, color = Sage, maxLines = 1)
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Rating(report.level, Modifier.clickable(onClickLabel = "Safety notes", onClick = onNotes))
                reading.hot?.let {
                    val worst = if (it.melts) "burning out" else units.temp(it.tempC)
                    Text("could reach $worst", style = Type.small, color = Sage, maxLines = 1)
                }
            }
        }
        WireArt(reading.cfg, op, Modifier.fillMaxWidth().height(if (short) 22.dp else 30.dp))
        HeatScale(reading, units)
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind { drawLine(Bough, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
                .clickable(onClickLabel = "Safety notes", onClick = onNotes)
                .heightIn(min = if (short) 36.dp else 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                report.hazards.firstOrNull()?.short ?: "No hazards at these settings",
                style = Type.body,
                color = Cream,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val count = report.hazards.size
            Text(if (count > 1) "$count notes ›" else "Notes ›", style = Type.action, color = Copper, maxLines = 1)
        }
    }
}

/**
 * Cold at the left, the alloy's max service temperature at the right. Marks show where it burns skin
 * and where it can set things alight; the pointer is the wire now.
 */
@Composable
private fun HeatScale(reading: Reading, units: Units) {
    val measurer = rememberTextMeasurer()
    val style = Type.small.copy(color = Sage)
    val max = reading.cfg.alloy.maxServiceC
    val temp = if (reading.op.melts) max else reading.op.tempC
    Canvas(
        Modifier.fillMaxWidth().height(30.dp).semantics {
            contentDescription = "Heat scale, ${units.temp(temp)} of ${units.temp(max)} maximum"
        }
    ) {
        val bar = 6.dp.toPx()
        val top = 8.dp.toPx()
        fun at(c: Double) = (c / max).coerceIn(0.0, 1.0).toFloat() * size.width
        val x = at(temp)
        val round = CornerRadius(bar / 2)
        drawRoundRect(Bough, Offset(0f, top), Size(size.width, bar), round)
        drawRoundRect(if (temp >= 525) Ember else Copper, Offset(0f, top), Size(x, bar), round)

        val pointer = Path().apply {
            val px = x.coerceIn(6.dp.toPx(), size.width - 6.dp.toPx())
            moveTo(px - 6.dp.toPx(), 0f)
            lineTo(px + 6.dp.toPx(), 0f)
            lineTo(px, top)
            close()
        }
        drawPath(pointer, Cream)

        fun mark(c: Double, label: String, color: Color) {
            val mx = at(c).coerceAtMost(size.width - 1.dp.toPx())
            drawLine(color, Offset(mx, top - 2.dp.toPx()), Offset(mx, top + bar + 2.dp.toPx()), 2.dp.toPx())
            val text = measurer.measure(label, style)
            val left = (mx - text.size.width / 2f).coerceIn(0f, size.width - text.size.width)
            drawText(text, topLeft = Offset(left, top + bar + 1.dp.toPx()))
        }
        mark(60.0, "burns", Cream)
        mark(230.0, "ignites", Cream)
        mark(max, "max ${degrees(max, units)}°", Ember)
    }
}

/** One line of the same for the Chart tab, which needs the room. */
@Composable
fun CompactResult(reading: Reading, units: Units, onNotes: () -> Unit) {
    val op = reading.op
    Row(
        Modifier
            .fillMaxWidth()
            .background(Needle)
            .clickable(onClickLabel = "Safety notes", onClick = onNotes)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (op.melts) "Burns out" else units.temp(op.tempC),
            style = Type.temp.copy(fontSize = 40.sp),
            color = if (op.melts) Ember else Cream,
            maxLines = 1,
            modifier = Modifier.weight(1f).lineBox(44.sp)
        )
        Rating(reading.report.level)
    }
}

/** Volts, amps, watts and hot resistance, always on screen. */
@Composable
fun ReadoutStrip(op: OperatingPoint) {
    val cells = listOf("Volts" to op.volts, "Amps" to op.amps, "Watts" to op.watts, "Ohms hot" to op.ohmsHot)
    Row(
        Modifier.fillMaxWidth().drawBehind {
            drawLine(Bough, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }
    ) {
        cells.forEachIndexed { i, (label, value) ->
            Column(
                Modifier
                    .weight(1f)
                    .drawBehind { if (i > 0) drawLine(Bough, Offset.Zero, Offset(0f, size.height), 1.dp.toPx()) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(label, style = Type.small, color = Sage, maxLines = 1)
                Text(num(value), style = Type.big, color = Cream, maxLines = 1)
            }
        }
    }
}

@Composable
fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind { drawLine(Bough, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
            Tab.values().forEach { tab ->
                val on = tab == selected
                val color = if (on) Copper else Sage
                val icon = when (tab) {
                    Tab.WIRE -> Icons.Wire
                    Tab.MOUNT -> Icons.Mount
                    Tab.POWER -> Icons.Bolt
                    Tab.CHART -> Icons.Chart
                }
                Column(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(Corner)
                        .background(if (on) Needle else Color.Transparent)
                        .clickable(role = Role.Tab) { onSelect(tab) }
                        .semantics { this.selected = on },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                ) {
                    Glyph(icon, color, Modifier.size(22.dp))
                    Text(tab.label, style = Type.small, color = color, maxLines = 1)
                }
            }
        }
    }
}
