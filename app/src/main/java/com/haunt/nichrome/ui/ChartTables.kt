package com.haunt.nichrome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.OperatingPoint
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.PowerSource
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.pointAtTemp
import com.haunt.nichrome.physics.solveForVoltage
import kotlin.math.max
import kotlin.math.roundToInt

// ---------------------------------------------------------------- chart

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChartTab(state: LabState, reading: Reading) {
    val units = state.units
    val cfg = reading.cfg
    val op = reading.op
    val byAmps = state.drive == Drive.AMPS
    val plot = state.plot
    val compare = state.compare

    val series = remember(cfg, compare, units) { chartSeries(cfg, compare, units) }
    // Sweep temperature once per wire; each temperature gives its own amps, volts and watts.
    val sweeps = remember(series) {
        series.map { s ->
            (0..80).map { i ->
                val f = i / 80.0
                pointAtTemp(s.cfg, s.cfg.ambientC + (s.cfg.alloy.meltC - s.cfg.ambientC) * f * f)
            }
        }
    }

    val here = if (byAmps) op.amps else op.volts
    fun xOf(p: OperatingPoint) = if (byAmps) p.amps else p.volts
    fun yOf(p: OperatingPoint) = if (plot == Plot.TEMP) units.tempValue(p.tempC) else p.watts

    // The axis moves in round steps so it holds still while scrubbing.
    val selectedIndex = series.indexOfFirst { it.selected }.coerceAtLeast(0)
    val serviceEnd = sweeps[selectedIndex].lastOrNull { it.tempC <= cfg.alloy.maxServiceC }
    var xMax = niceCeil(serviceEnd?.let { xOf(it) } ?: 1.0)
    if (here > xMax) xMax = niceCeil(here)

    var next = 0
    val others = listOf(Corona, Safe, Hot)
    val colors = series.map { if (it.selected) Arc else others[next++ % others.size] }
    val curves = sweeps.mapIndexed { i, sweep ->
        Curve(colors[i], sweep.map { xOf(it) to yOf(it) }, series[i].selected)
    }

    val yMax = if (plot == Plot.TEMP) {
        kotlin.math.ceil(units.tempValue(cfg.alloy.maxServiceC) / 100.0) * 100.0
    } else {
        val visible = curves.flatMap { c -> c.points.filter { it.first <= xMax }.map { it.second } }
        niceCeil(max(visible.maxOrNull() ?: 1.0, op.watts))
    }
    val lines = if (plot == Plot.TEMP) {
        listOf(
            HLine(units.tempValue(60.0), "burns skin", Volt, strong = false),
            HLine(units.tempValue(230.0), "ignites paper", Hot, strong = false),
            HLine(units.tempValue(cfg.alloy.maxServiceC), "", Crit, strong = true)
        )
    } else {
        emptyList()
    }

    val scrolls = LocalPageScrolls.current
    Column(
        (if (scrolls) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Segmented(listOf(Plot.TEMP, Plot.WATTS), plot, { it.label }, { state.plot = it }, Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Compare.values().forEach { option ->
                val on = option == compare
                Choice(on, { state.compare = option }, Modifier.weight(1f).height(40.dp)) {
                    Text(option.label, style = Type.small, color = if (on) Arc else Dim, maxLines = 1)
                }
            }
        }
        Chart(
            curves = curves,
            xMax = xMax,
            yMax = yMax,
            marker = here to yOf(op),
            lines = lines,
            xUnit = if (byAmps) "A" else "V",
            onPick = { x -> if (byAmps) state.changeAmps(x) else state.changeVolts(x) },
            modifier = Modifier.fillMaxWidth().then(if (scrolls) Modifier.height(260.dp) else Modifier.weight(1f))
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            series.forEachIndexed { i, s -> LegendItem(s.label, colors[i], if (s.selected) 6 else 4) }
            if (plot == Plot.TEMP) LegendItem("max", Crit, 2)
        }
        val input = if (byAmps) "amps" else "volts"
        val hint = when {
            cfg.measuredOhmsPerM != null && (compare == Compare.ALLOY || compare == Compare.GAUGE) ->
                "Other lines use calculated resistance. Tap or drag to set $input."
            compare == Compare.LENGTH && byAmps && plot == Plot.TEMP ->
                "Lines overlap: at fixed amps, length doesn't change heat. See Watts."
            else -> "Tap or drag the chart to set $input."
        }
        Text(hint, style = Type.small, color = Dim)
    }
}

@Composable
private fun LegendItem(label: String, color: Color, weight: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(16.dp, weight.dp).background(color))
        Text(label, style = Type.small, color = Bright, maxLines = 1)
    }
}

// ---------------------------------------------------------------- tables

private val RibbonWidths = listOf(0.5, 0.8, 1.0, 1.2, 1.5, 2.0, 2.5, 3.0, 4.0)

@Composable
fun TablesTab(state: LabState, reading: Reading) {
    val scrolls = LocalPageScrolls.current
    Column(
        (if (scrolls) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).padding(start = 16.dp, end = 16.dp, top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Segmented(
            listOf(TableView.OHMS, TableView.SOURCES),
            state.tableView,
            { it.label },
            { state.tableView = it },
            Modifier.fillMaxWidth()
        )
        val rest = if (scrolls) Modifier.fillMaxWidth().height(360.dp) else Modifier.fillMaxWidth().weight(1f)
        when (state.tableView) {
            TableView.OHMS -> ResistanceTable(state, reading.cfg, rest)
            TableView.SOURCES -> SourceList(state, reading.cfg, rest)
        }
    }
}

private class OhmRow(val name: String, val wire: WireConfig, val selected: Boolean)

@Composable
private fun ResistanceTable(state: LabState, cfg: WireConfig, modifier: Modifier) {
    val units = state.units
    val round = cfg.shape == Shape.ROUND
    val rows = if (round) {
        (14..40).map { OhmRow("$it", cfg.copy(awg = it), it == cfg.awg) }
    } else {
        RibbonWidths.map { OhmRow(num(it), cfg.copy(widthMm = it), it == cfg.widthMm) }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val per = if (units.imperial) "foot" else "metre"
        Text(
            if (round) "Ω per $per at room temp, sizes 14 to 40. Tap a row to use it."
            else "Ω per $per at room temp, width in mm at ${units.size(cfg.thicknessMm)} thick.",
            style = Type.small,
            color = Dim
        )
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind { drawLine(Edge, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                .padding(bottom = 4.dp)
        ) {
            Text(if (round) "AWG" else "mm", style = Type.small, color = Dim, modifier = Modifier.width(44.dp))
            Alloy.values().forEach {
                Text(
                    shortName(it),
                    style = Type.small,
                    color = if (it == cfg.alloy) Arc else Dim,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        // Opens scrolled so the size in use is near the middle.
        val start = remember(round) { (rows.indexOfFirst { it.selected } - 5).coerceAtLeast(0) }
        key(round) {
            LazyColumn(Modifier.fillMaxWidth().weight(1f), state = rememberLazyListState(start)) {
                items(rows) { row ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(if (row.selected) Raised else Color.Transparent, Sharp)
                            .clickable(role = Role.Button) {
                                if (round) state.awg = row.wire.awg else state.widthMm = row.wire.widthMm
                            }
                            .semantics { this.selected = row.selected }
                            .heightIn(min = 36.dp)
                            .padding(vertical = 9.dp)
                    ) {
                        Text(row.name, style = Type.body, color = if (row.selected) Arc else Dim, modifier = Modifier.width(44.dp))
                        Alloy.values().forEach { alloy ->
                            val wire = row.wire.copy(alloy = alloy, measuredOhmsPerM = null)
                            Text(
                                num(units.perLength(wire.ohmsPerMeter())),
                                style = Type.body,
                                color = if (row.selected && alloy == cfg.alloy) Arc else Bright,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                item {
                    Text(
                        "80/20, 70/30 and 60/16 are nickel-chromium (the 60/16 balance is iron). " +
                            "Kanthal A1 is iron-chromium-aluminium, not nichrome.",
                        style = Type.small,
                        color = Dim,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
        }
    }
}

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

@Composable
private fun SourceList(state: LabState, cfg: WireConfig, modifier: Modifier) {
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

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupNames.chunked(3).forEach { three ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                three.forEach { (full, short) ->
                    val on = full == group
                    Choice(on, { state.sourceGroup = full }, Modifier.weight(1f).height(36.dp)) {
                        Text(short, style = Type.small, color = if (on) Arc else Dim, maxLines = 1)
                    }
                }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
            items(rows, key = { it.source.name }) { row ->
                SourceRow(row, units, row.source.name == state.sourceName) { state.pickSource(row.source) }
            }
            item {
                Box(
                    Modifier
                        .padding(top = 8.dp)
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .drawBehind {
                            val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                            drawRoundRect(
                                Edge,
                                cornerRadius = CornerRadius(3.dp.toPx()),
                                style = Stroke(1.dp.toPx(), pathEffect = dash)
                            )
                        }
                        .clickable(role = Role.Button) { typing = true },
                    contentAlignment = Alignment.Center
                ) {
                    val own = if (state.sourceName.isEmpty()) " (now ${limitText(state.supplyMax)})" else ""
                    Text("Set my own max amps$own", style = Type.body, color = Arc)
                }
            }
            item {
                Text(
                    "The amps and heat beside each source are for your wire, before battery sag. " +
                        "Series cells add volts, not amps; parallel adds amps, only with matched cells. " +
                        "A LiPo label limit is capacity in Ah × C rating. " +
                        "Rules of thumb and label figures are not guarantees.",
                    style = Type.small,
                    color = Dim,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
    }

    if (typing) {
        NumberDialog("MAX AMPS OF MY SOURCE", "", "A", onDismiss = { typing = false }) {
            if (it > 0) state.changeSupplyMax(it)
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
        SourceStatus.CLOSE -> Volt
        SourceStatus.OVER -> Crit
    }
    val extra = if (source.note.isEmpty()) source.basis.label else source.note.replaceFirstChar { it.lowercase() }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) Raised else Color.Transparent, Sharp)
            .border(1.dp, if (selected) Arc else Color.Transparent, Sharp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.selected = picked }
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(source.name, style = Type.body, color = if (selected) Arc else Bright, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${tick(source.volts)} V · ${limitText(source.maxAmps)} max · $extra", style = Type.small, color = Dim, maxLines = 2)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(status.label, style = Type.small, color = color, maxLines = 1)
            Text(
                "${ampsText(row.amps)} · ${units.tempValue(row.tempC).roundToInt()}°",
                style = Type.small,
                color = if (row.tempC >= 525) Hot else Dim,
                maxLines = 1
            )
        }
    }
}
