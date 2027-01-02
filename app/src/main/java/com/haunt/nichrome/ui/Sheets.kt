package com.haunt.nichrome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.PowerSource
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.solveForVoltage
import kotlin.math.roundToInt

/** A panel over the screen. Tapping outside it, the cross or back closes it. */
@Composable
private fun SheetFrame(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scrim = remember { MutableInteractionSource() }
    val panel = remember { MutableInteractionSource() }
    val top = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    Box(
        Modifier.fillMaxSize().background(Color(0xCC06120E)).clickable(scrim, indication = null, onClick = onClose),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(top = 24.dp)
                .fillMaxWidth()
                .clip(top)
                .background(Needle)
                .border(1.dp, Bough, top)
                // Swallow taps so they don't close the sheet.
                .clickable(panel, indication = null) {}
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = Type.title, color = Cream, modifier = Modifier.weight(1f))
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(Corner)
                        .clickable(role = Role.Button, onClick = onClose)
                        .semantics { contentDescription = "Close" },
                    contentAlignment = Alignment.Center
                ) { Glyph(Icons.Close, Sage, Modifier.size(20.dp)) }
            }
            content()
        }
    }
}

// ---------------------------------------------------------------- safety

@Composable
fun SafetySheet(reading: Reading, units: Units, onClose: () -> Unit) {
    val report = reading.report
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    SheetFrame("Safety notes", onClose) {
        Rating(report.level)
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (report.hazards.isEmpty()) HazardCard("No hazards at these settings.", Safe)
            report.hazards.forEach { HazardCard(it.text, levelColor(it.level)) }
            reading.hot?.let {
                val worst = if (it.melts) "burning out" else units.temp(it.tempC)
                Text("Ribbon temperatures are estimates. It could reach $worst, and the rating assumes that.", style = Type.small, color = Sage)
            }
            Text("Estimates only. Keep a way to cut power, mount on something non-flammable, never use mains directly.", style = Type.small, color = Sage)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                if (copied) "Copied" else "Copy summary",
                {
                    clipboard.setText(AnnotatedString(summaryText(reading, units)))
                    copied = true
                },
                Modifier.weight(1f)
            )
            TextButton("Done", onClose, Modifier.weight(1f), filled = true)
        }
    }
}

@Composable
private fun HazardCard(text: String, color: Color) {
    Row(
        Modifier.fillMaxWidth().background(Pine, Corner).border(1.dp, color, Corner).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Glyph(if (color == Safe) Icons.Check else Icons.Warning, color, Modifier.size(22.dp))
        Text(text, style = Type.body, color = Cream, modifier = Modifier.weight(1f))
    }
}

// ---------------------------------------------------------------- sizes

private val RibbonWidths = listOf(0.5, 0.8, 1.0, 1.2, 1.5, 2.0, 2.5, 3.0, 4.0)

private class OhmRow(val name: String, val wire: WireConfig, val selected: Boolean)

/** Resistance of every size in every alloy. Tap one to use it. */
@Composable
fun SizesSheet(state: LabState, cfg: WireConfig, onClose: () -> Unit) {
    val units = state.units
    val round = cfg.shape == Shape.ROUND
    val rows = if (round) {
        (14..40).map { OhmRow("$it", cfg.copy(awg = it), it == cfg.awg) }
    } else {
        RibbonWidths.map { OhmRow(num(it), cfg.copy(widthMm = it), it == cfg.widthMm) }
    }
    val per = if (units.imperial) "foot" else "metre"

    SheetFrame(if (round) "All sizes" else "All widths", onClose) {
        Text(
            if (round) "Ω per $per at room temperature. Tap a size to use it."
            else "Ω per $per at room temperature, width in mm, ${units.size(cfg.thicknessMm)} thick.",
            style = Type.small,
            color = Sage
        )
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind { drawLine(Bough, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(if (round) "AWG" else "mm", style = Type.small, color = Sage, modifier = Modifier.width(44.dp))
            Alloy.values().forEach {
                Text(
                    shortName(it),
                    style = Type.small,
                    color = if (it == cfg.alloy) Copper else Sage,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        // Opens scrolled so the size in use is near the middle.
        val start = remember(round) { (rows.indexOfFirst { it.selected } - 5).coerceAtLeast(0) }
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false), state = rememberLazyListState(start)) {
            items(rows) { row ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(if (row.selected) Bough else Color.Transparent, Corner)
                        .clickable(role = Role.Button) {
                            if (round) state.awg = row.wire.awg else state.widthMm = row.wire.widthMm
                            onClose()
                        }
                        .semantics { this.selected = row.selected }
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(row.name, style = Type.action, color = Cream, modifier = Modifier.width(44.dp))
                    Alloy.values().forEach { alloy ->
                        val wire = row.wire.copy(alloy = alloy, measuredOhmsPerM = null)
                        Text(
                            num(units.perLength(wire.ohmsPerMeter())),
                            style = Type.body,
                            color = if (alloy == cfg.alloy) Copper else Cream,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        Text(
            "80/20, 70/30 and 60/16 are nickel-chromium (the 60/16 balance is iron). " +
                "Kanthal A1 is iron-chromium-aluminium, not nichrome.",
            style = Type.small,
            color = Sage
        )
    }
}

// ---------------------------------------------------------------- power sources

/** Source groups in the order shown, with their short button names. */
private val GroupNames = listOf(
    "Li-ion / LiPo" to "Li-ion / LiPo",
    "Coin and primary cells" to "Coin / AA",
    "NiMH rechargeable" to "NiMH",
    "Lead-acid and LiFePO4" to "Lead / LiFePO4",
    "USB" to "USB",
    "Adapters and supplies" to "Adapters"
)

private class SourceRowData(val source: PowerSource, val amps: Double, val tempC: Double)

/** Batteries and supplies with their current limits, and what your wire would do on each. */
@Composable
fun SourcesSheet(state: LabState, cfg: WireConfig, onClose: () -> Unit) {
    val units = state.units
    val group = state.sourceGroup.ifEmpty {
        POWER_SOURCES.firstOrNull { it.name == state.sourceName }?.group ?: GroupNames.first().first
    }
    val rows = remember(cfg, group) {
        POWER_SOURCES.filter { it.group == group }.map {
            val point = solveForVoltage(cfg, it.volts)
            SourceRowData(it, point.amps, point.tempC)
        }
    }
    var typing by remember { mutableStateOf(false) }

    SheetFrame("Power source", onClose) {
        GroupNames.chunked(3).forEach { three ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                three.forEach { (full, short) ->
                    val on = full == group
                    Choice(on, { state.sourceGroup = full }, Modifier.weight(1f).height(40.dp)) {
                        Text(short, style = Type.small, color = if (on) Cream else Sage, maxLines = 1)
                    }
                }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
            items(rows, key = { it.source.name }) { row ->
                SourceRow(row, units, row.source.name == state.sourceName) {
                    state.pickSource(row.source)
                    onClose()
                }
            }
            item {
                Text(
                    "Amps and heat are for your wire, before battery sag. " +
                        "Series cells add volts, not amps; parallel adds amps, only with matched cells. " +
                        "A LiPo label limit is capacity in Ah × C rating. " +
                        "Rules of thumb and label figures are not guarantees.",
                    style = Type.small,
                    color = Sage,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
        val own = if (state.sourceName.isEmpty()) " (now ${limitText(state.supplyMax)})" else ""
        TextButton("Set my own max amps$own", { typing = true }, Modifier.fillMaxWidth())
    }

    if (typing) {
        NumberDialog("Max amps of my source", "", "A", onDismiss = { typing = false }) {
            if (it > 0) {
                state.changeSupplyMax(it)
                onClose()
            }
        }
    }
}

@Composable
private fun SourceRow(row: SourceRowData, units: Units, selected: Boolean, onClick: () -> Unit) {
    val picked = selected
    val source = row.source
    val status = sourceStatus(row.amps, source.maxAmps)
    val color = when (status) {
        SourceStatus.OK -> Safe
        SourceStatus.CLOSE -> Amber
        SourceStatus.OVER -> Ember
    }
    val extra = if (source.note.isEmpty()) source.basis.label else source.note.replaceFirstChar { it.lowercase() }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) Bough else Color.Transparent, Corner)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = picked }
            .heightIn(min = 52.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(source.name, style = Type.action, color = Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${tick(source.volts)} V · ${limitText(source.maxAmps)} max · $extra", style = Type.small, color = Sage, maxLines = 2)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(status.label, style = Type.small, color = color, maxLines = 1)
            Text(
                "${ampsText(row.amps)} · ${units.tempValue(row.tempC).roundToInt()}°",
                style = Type.small,
                color = if (row.tempC >= 525) Ember else Sage,
                maxLines = 1
            )
        }
    }
}
