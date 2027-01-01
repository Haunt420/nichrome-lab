package com.haunt.nichrome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haunt.nichrome.physics.Level
import com.haunt.nichrome.physics.OperatingPoint
import com.haunt.nichrome.physics.SafetyReport
import kotlin.math.roundToInt

@Composable
fun Header(units: Units, onTemp: () -> Unit, onLength: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Glyph(Icons.Bolt, Volt, Modifier.size(20.dp, 24.dp))
        Text("NICHROME LAB", style = Type.mark, color = Bright, maxLines = 1, modifier = Modifier.weight(1f).lineBox(24.sp))
        DeckButton(onTemp, Modifier.size(40.dp, 32.dp), description = "Temperature unit") {
            Text(if (units.fahrenheit) "°F" else "°C", style = Type.body, color = Bright)
        }
        DeckButton(onLength, Modifier.size(40.dp, 32.dp), description = "Length unit") {
            Text(if (units.imperial) "in" else "m", style = Type.body, color = Bright)
        }
    }
}

@Composable
private fun Meter(level: Level, height: Dp, modifier: Modifier = Modifier) {
    val colors = listOf(Safe, Volt, Hot, Crit)
    Row(
        modifier.semantics { contentDescription = "Safety level ${level.label}" },
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        colors.forEachIndexed { i, color ->
            Box(Modifier.weight(1f).height(height).background(if (i <= level.ordinal) color else Raised))
        }
    }
}

private fun degrees(c: Double, units: Units) = units.tempValue(c).roundToInt().toString()

/** The big temperature with the safety rating beside it. */
@Composable
fun TempRow(reading: Reading, units: Units, short: Boolean, onRating: () -> Unit) {
    val op = reading.op
    val level = reading.report.level
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Top) {
            if (op.melts) {
                Text("BURNS OUT", style = Type.temp.copy(fontSize = 40.sp), color = Crit, maxLines = 1, modifier = Modifier.lineBox(if (short) 60.sp else 76.sp))
            } else {
                val size = if (short) 60.sp else 76.sp
                Text(degrees(op.tempC, units), style = Type.temp.copy(fontSize = size), color = Bright, maxLines = 1, modifier = Modifier.lineBox(size))
                Text(
                    if (units.fahrenheit) "°F" else "°C",
                    style = Type.mark,
                    color = Arc,
                    modifier = Modifier.padding(start = 6.dp, top = 8.dp).lineBox(24.sp)
                )
            }
        }
        Column(
            Modifier.width(144.dp).clickable(onClickLabel = "Safety notes", onClick = onRating).padding(bottom = if (short) 4.dp else 10.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(level.label, style = Type.mark, color = levelColor(level), maxLines = 1, modifier = Modifier.lineBox(24.sp))
            Meter(level, 12.dp, Modifier.fillMaxWidth())
            reading.hot?.let {
                val worst = if (it.melts) "burning out" else units.temp(it.tempC)
                Text("could reach $worst", style = Type.small, color = Dim, maxLines = 1)
            }
        }
    }
}

/** Shorter temperature line for the Chart and Tables tabs. */
@Composable
fun CompactTemp(reading: Reading, units: Units, onRating: () -> Unit) {
    val op = reading.op
    val level = reading.report.level
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Safety notes", onClick = onRating).padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Top) {
            Text(
                if (op.melts) "BURNS OUT" else degrees(op.tempC, units),
                style = Type.temp.copy(fontSize = 44.sp),
                color = if (op.melts) Crit else Bright,
                maxLines = 1,
                modifier = Modifier.lineBox(46.sp)
            )
            if (!op.melts) {
                Text(if (units.fahrenheit) "°F" else "°C", style = Type.section, color = Arc, modifier = Modifier.padding(start = 4.dp, top = 4.dp).lineBox(22.sp))
            }
        }
        Column(Modifier.width(144.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(level.label, style = Type.section, color = levelColor(level), maxLines = 1, modifier = Modifier.lineBox(22.sp))
            Meter(level, 8.dp, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun HazardBar(report: SafetyReport, onClick: () -> Unit) {
    val color = levelColor(report.level)
    Row(
        Modifier
            .fillMaxWidth()
            .background(Deck, Sharp)
            .border(1.dp, color, Sharp)
            .clickable(onClickLabel = "Safety notes", onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            report.hazards.firstOrNull()?.text ?: "No hazards flagged at these settings.",
            style = Type.small,
            color = Bright,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        val count = report.hazards.size
        Text(if (count > 1) "All $count notes" else "All notes", style = Type.small, color = color, maxLines = 1)
    }
}

/** Volts, amps, watts and hot resistance, always on screen. */
@Composable
fun ReadoutStrip(op: OperatingPoint) {
    val cells = listOf(
        Triple("Volts", num(op.volts), Arc),
        Triple("Amps", num(op.amps), Corona),
        Triple("Watts", num(op.watts), Volt),
        Triple("Ohms hot", num(op.ohmsHot), Bright)
    )
    Row(
        Modifier.fillMaxWidth().background(Deck).drawBehind {
            drawLine(Edge, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
            drawLine(Edge, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }
    ) {
        cells.forEachIndexed { i, (label, value, color) ->
            Column(
                Modifier
                    .weight(1f)
                    .drawBehind { if (i > 0) drawLine(Edge, Offset.Zero, Offset(0f, size.height), 1.dp.toPx()) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(label, style = Type.small, color = Dim, maxLines = 1)
                Text(value, style = Type.readout, color = color, maxLines = 1)
            }
        }
    }
}

@Composable
fun TabBar(selected: Tab, onSelect: (Tab) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Deck)
            .drawBehind { drawLine(Edge, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Tab.values().forEach { tab ->
                val on = tab == selected
                val color = if (on) Arc else Dim
                val icon = when (tab) {
                    Tab.POWER -> Icons.Bolt
                    Tab.WIRE -> Icons.Wire
                    Tab.SETUP -> Icons.Setup
                    Tab.CHART -> Icons.Chart
                    Tab.TABLES -> Icons.Tables
                }
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(role = Role.Tab) { onSelect(tab) }
                        .semantics { this.selected = on },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(Modifier.fillMaxWidth().height(4.dp).background(if (on) Arc else Color.Transparent))
                    Glyph(icon, color, Modifier.padding(top = 4.dp).size(24.dp))
                    Text(tab.label, style = Type.small, color = color, maxLines = 1, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
        }
    }
}

/** Every hazard, in a sheet over the screen. */
@Composable
fun SafetySheet(reading: Reading, units: Units, onClose: () -> Unit) {
    val report = reading.report
    val color = levelColor(report.level)
    val quiet = remember { MutableInteractionSource() }
    val quietSheet = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize().background(Ink.copy(alpha = 0.78f)).clickable(quiet, indication = null, onClick = onClose),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .background(Deck)
                // Swallow taps so they don't close the sheet.
                .clickable(quietSheet, indication = null) {}
        ) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(color))
            Column(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SAFETY NOTES", style = Type.mark, color = Bright, modifier = Modifier.weight(1f).lineBox(24.sp))
                    Text(report.level.label, style = Type.mark, color = color, textAlign = TextAlign.End, modifier = Modifier.lineBox(24.sp))
                }
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (report.hazards.isEmpty()) HazardCard("No hazards flagged at these settings.", Safe)
                    report.hazards.forEach { HazardCard(it.text, levelColor(it.level)) }
                    reading.hot?.let {
                        val worst = if (it.melts) "burning out" else units.temp(it.tempC)
                        Text("Ribbon temperatures are estimates. It could reach $worst, and the rating assumes that.", style = Type.small, color = Dim)
                    }
                    Text("Estimates only. Keep a way to cut power, mount on something non-flammable, never use mains directly.", style = Type.small, color = Dim)
                }
                DeckButton(onClose, Modifier.fillMaxWidth().heightIn(min = 48.dp), fill = Surge, line = Surge) {
                    Text("Close", style = Type.body, color = Bright)
                }
            }
        }
    }
}

@Composable
private fun HazardCard(text: String, color: Color) {
    Row(
        Modifier.fillMaxWidth().background(Raised, Sharp).border(1.dp, color, Sharp).padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Glyph(Icons.Warning, color, Modifier.size(22.dp))
        Text(text, style = Type.body, color = Bright, modifier = Modifier.weight(1f))
    }
}
