package com.haunt.nichrome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Insulation
import com.haunt.nichrome.physics.Level
import com.haunt.nichrome.physics.M_PER_FT
import com.haunt.nichrome.physics.OperatingPoint
import com.haunt.nichrome.physics.SafetyReport
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.assess
import com.haunt.nichrome.physics.diameterM
import com.haunt.nichrome.physics.pointAtTemp
import com.haunt.nichrome.physics.solveForCurrent
import com.haunt.nichrome.physics.solveForVoltage
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

private enum class Drive(val label: String) { AMPS("Set amps"), VOLTS("Set volts") }

private enum class Compare(val label: String) {
    NONE("Just this"), GAUGE("Gauges"), ALLOY("Alloys"), LENGTH("Lengths")
}

private enum class Plot(val label: String) { TEMP("Temperature"), WATTS("Watts") }

private val SeriesColors = listOf(
    Color(0xFFFF4A5E), Color(0xFF4FC3F7), Color(0xFFFFC53D), Color(0xFF81E6A0)
)

@Composable
fun AppScreen() {
    var drive by rememberSaveable { mutableStateOf(Drive.AMPS) }
    var amps by rememberSaveable { mutableDoubleStateOf(2.0) }
    var volts by rememberSaveable { mutableDoubleStateOf(6.0) }
    var alloy by rememberSaveable { mutableStateOf(Alloy.NICR80) }
    var awg by rememberSaveable { mutableIntStateOf(24) }
    var lengthM by rememberSaveable { mutableDoubleStateOf(M_PER_FT) }
    var ambientC by rememberSaveable { mutableDoubleStateOf(20.0) }
    var setup by rememberSaveable { mutableStateOf(Setup.STRAIGHT) }
    var coilId by rememberSaveable { mutableDoubleStateOf(3.2) }
    var pitch by rememberSaveable { mutableDoubleStateOf(2.0) }
    var insulation by rememberSaveable { mutableStateOf(Insulation.CERAMIC_FIBER) }
    var insulationMm by rememberSaveable { mutableDoubleStateOf(10.0) }
    var supplyMax by rememberSaveable { mutableDoubleStateOf(10.0) }
    var targetC by rememberSaveable { mutableDoubleStateOf(250.0) }
    var fahrenheit by rememberSaveable { mutableStateOf(true) }
    var imperial by rememberSaveable { mutableStateOf(true) }
    var compare by rememberSaveable { mutableStateOf(Compare.NONE) }
    var plot by rememberSaveable { mutableStateOf(Plot.TEMP) }
    var showTable by rememberSaveable { mutableStateOf(false) }

    val units = Units(fahrenheit, imperial)
    val cfg = WireConfig(alloy, awg, lengthM, ambientC, setup, coilId, pitch, insulation, insulationMm)
    val op = remember(cfg, drive, amps, volts) {
        if (drive == Drive.AMPS) solveForCurrent(cfg, amps) else solveForVoltage(cfg, volts)
    }
    val report = assess(cfg, op, supplyMax)

    val header: @Composable () -> Unit = {
        Header(cfg, op, report, units, onTemp = { fahrenheit = !fahrenheit }, onLength = { imperial = !imperial })
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Ink).safeDrawingPadding()) {
        val pinned = maxHeight >= 640.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            if (pinned) header()
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!pinned) header()

                Panel("Power input") {
                    ChipRow(Drive.values().toList(), drive, { it.label }) { next ->
                        // Carry the operating point across so the wire doesn't jump.
                        if (next != drive) {
                            if (next == Drive.VOLTS) volts = op.volts.coerceIn(0.1, 120.0)
                            else amps = op.amps.coerceIn(0.05, 40.0)
                            drive = next
                        }
                    }
                    if (drive == Drive.AMPS) {
                        Scrubber("Current", amps, 0.05..40.0, "${num(amps)} A", { amps = it }, log = true, typedUnit = "A")
                    } else {
                        Scrubber("Voltage", volts, 0.1..120.0, "${num(volts)} V", { volts = it }, log = true, typedUnit = "V")
                    }
                    Scrubber("Supply / battery limit", supplyMax, 0.5..40.0, "${num(supplyMax)} A", { supplyMax = it }, step = 0.5, typedUnit = "A")
                }

                Panel("Wire") {
                    Note("Alloy — tap to select. Resistance shown for $awg AWG at room temperature.")
                    Alloy.values().forEach { option ->
                        AlloyRow(option, awg, option == alloy, units) { alloy = option }
                    }
                    Scrubber(
                        "Gauge (higher = thinner)", awg.toDouble(), 14.0..40.0,
                        "$awg AWG · ${num(diameterM(awg) * 1000)} mm",
                        { awg = it.roundToInt() }, step = 1.0, typedUnit = "AWG"
                    )
                    Scrubber(
                        "Length", lengthM, 0.025..15.0, units.length(lengthM), { lengthM = it },
                        log = true, typed = units::lengthFrom, typedUnit = units.lengthUnit
                    )
                }

                Panel("Setup") {
                    ChipRow(Setup.values().toList(), setup, { it.label }) { setup = it }
                    when (setup) {
                        Setup.STRAIGHT -> Note("Bare wire stretched level in still air.")
                        Setup.FOAM -> Note(
                            "Shows idle temperature (not cutting). Foam pulls heat away while you cut. " +
                                "Aim roughly ${units.temp(200.0)} to ${units.temp(300.0)} idle and ventilate."
                        )
                        Setup.COIL -> {
                            Scrubber("Coil inner diameter", coilId, 1.0..25.0, "${num(coilId)} mm", { coilId = it }, step = 0.1, typedUnit = "mm")
                            Scrubber("Turn pitch (1 = touching)", pitch, 1.0..6.0, "${num(pitch)}× wire", { pitch = it }, step = 0.1, typedUnit = "×")
                            val d = diameterM(awg) * 1000
                            val turns = lengthM * 1000 / sqrt((PI * (coilId + d)).let { it * it } + (pitch * d) * (pitch * d))
                            Note("About ${num(turns)} turns, coil length ${units.length(turns * pitch * d / 1000)}.")
                            Note("Heat estimate is fitted to 1/8\" arbor, 2× pitch data. Diameter changes geometry only.")
                        }
                        Setup.INSULATED -> {
                            ChipRow(Insulation.values().toList(), insulation, { it.label }) { insulation = it }
                            Scrubber("Thickness around wire", insulationMm, 1.0..50.0, "${num(insulationMm)} mm", { insulationMm = it }, step = 1.0, typedUnit = "mm")
                            op.outerC?.let { Note("Outer surface: ${units.temp(it)}") }
                            val bare = remember(cfg, op.amps) { solveForCurrent(cfg.copy(setup = Setup.STRAIGHT), op.amps) }
                            if (bare.tempC > op.tempC + 2) {
                                Note("At this load the layer adds surface area, so it runs cooler than bare wire. That flips at higher power.")
                            }
                        }
                    }
                    Scrubber(
                        "Room temperature", ambientC, -20.0..60.0, units.temp(ambientC), { ambientC = it },
                        step = 1.0, typed = units::tempFrom, typedUnit = if (fahrenheit) "°F" else "°C"
                    )
                }

                Panel("Safety: ${report.level.label}") {
                    if (report.hazards.isEmpty()) Note("No hazards flagged at these settings.", levelColor(Level.SAFE))
                    report.hazards.forEach { Note("● ${it.text}", levelColor(it.level)) }
                    Note("Estimates only. Keep a way to cut power, mount on something non-flammable, never use mains directly.")
                }

                Panel("Relationship chart") {
                    ChipRow(Plot.values().toList(), plot, { it.label }) { plot = it }
                    Note("Compare:")
                    ChipRow(Compare.values().toList(), compare, { it.label }) { compare = it }
                    ChartPanel(cfg, op, drive == Drive.AMPS, compare, plot, units) { x ->
                        if (drive == Drive.AMPS) amps = x.coerceIn(0.05, 40.0) else volts = x.coerceIn(0.1, 120.0)
                    }
                }

                Panel("Target temperature") {
                    Scrubber(
                        "I want the wire at", targetC, 40.0..alloy.maxServiceC,
                        units.temp(targetC.coerceAtMost(alloy.maxServiceC)), { targetC = it },
                        step = 5.0, typed = units::tempFrom, typedUnit = if (fahrenheit) "°F" else "°C"
                    )
                    val target = targetC.coerceIn(max(40.0, ambientC), alloy.maxServiceC)
                    val need = remember(cfg, target) { pointAtTemp(cfg, target) }
                    Row(Modifier.fillMaxWidth()) {
                        Readout("AMPS", num(need.amps), Modifier.weight(1f))
                        Readout("VOLTS", num(need.volts), Modifier.weight(1f))
                        Readout("WATTS", num(need.watts), Modifier.weight(1f))
                    }
                    Chip("Apply to wire", false) {
                        if (drive == Drive.AMPS) amps = need.amps.coerceIn(0.05, 40.0)
                        else volts = need.volts.coerceIn(0.1, 120.0)
                    }
                }

                Panel("Resistance reference") {
                    Chip(if (showTable) "Hide full table" else "Show all gauges", showTable) { showTable = !showTable }
                    if (showTable) ReferenceTable(awg, units) { awg = it }
                }
            }
        }
    }
}

@Composable
private fun Header(
    cfg: WireConfig,
    op: OperatingPoint,
    report: SafetyReport,
    units: Units,
    onTemp: () -> Unit,
    onLength: () -> Unit
) {
    val color = levelColor(report.level)
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("NICHROME LAB", color = Bright, fontWeight = FontWeight.Black, letterSpacing = 2.sp, modifier = Modifier.weight(1f))
            Chip(if (units.fahrenheit) "°F" else "°C", false, onTemp)
            Gap()
            Chip(if (units.imperial) "ft" else "m", false, onLength)
        }
        WireView(cfg, op, Modifier.fillMaxWidth().height(120.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (op.melts) "BURNS OUT" else units.temp(op.tempC),
                color = Bright,
                fontFamily = FontFamily.Monospace,
                fontSize = 30.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                report.level.label,
                color = Ink,
                fontWeight = FontWeight.Black,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(color).padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Row(Modifier.fillMaxWidth()) {
            Readout("HEAT OUT", "${num(op.watts)} W", Modifier.weight(1.2f))
            Readout("CURRENT", "${num(op.amps)} A", Modifier.weight(1f))
            Readout("VOLTS", "${num(op.volts)} V", Modifier.weight(1f))
            Readout("OHMS HOT", num(op.ohmsHot), Modifier.weight(1f))
        }
        val perLength = if (units.imperial) "${num(op.wattsPerMeter * M_PER_FT)} W/ft" else "${num(op.wattsPerMeter)} W/m"
        Note("$perLength · ${num(op.surfaceLoad)} W/cm² surface · ${num(op.ohmsCold)} Ω cold")
    }
}

@Composable
private fun AlloyRow(alloy: Alloy, awg: Int, selected: Boolean, units: Units, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Maroon else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(alloy.label, color = Bright, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("${alloy.note} · max ${units.temp(alloy.maxServiceC)}", color = Dim, fontSize = 11.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("${num(alloy.ohmsPerFoot(awg))} Ω/ft", color = Bright, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
            Text("${num(alloy.ohmsPerMeter(awg))} Ω/m", color = Dim, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ReferenceTable(selected: Int, units: Units, onSelect: (Int) -> Unit) {
    val unit = if (units.imperial) "Ω/ft" else "Ω/m"
    Note("$unit at room temperature. Tap a row to use that gauge.")
    Row(Modifier.fillMaxWidth()) {
        listOf("AWG", "80/20", "70/30", "60/16", "A1").forEach {
            Text(it, color = Dim, fontSize = 11.sp, modifier = Modifier.weight(1f))
        }
    }
    for (gauge in 14..40) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (gauge == selected) Maroon else Color.Transparent)
                .clickable { onSelect(gauge) }
                .padding(vertical = 4.dp)
        ) {
            val cells = listOf("$gauge") + Alloy.values().map {
                num(if (units.imperial) it.ohmsPerFoot(gauge) else it.ohmsPerMeter(gauge))
            }
            cells.forEach {
                Text(it, color = Bright, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ChartPanel(
    cfg: WireConfig,
    op: OperatingPoint,
    byAmps: Boolean,
    compare: Compare,
    plot: Plot,
    units: Units,
    onPick: (Double) -> Unit
) {
    val series: List<Pair<String, WireConfig>> = when (compare) {
        Compare.NONE -> listOf("${cfg.awg} AWG ${cfg.alloy.label}" to cfg)
        Compare.GAUGE -> listOf(cfg.awg - 4, cfg.awg - 2, cfg.awg, cfg.awg + 2)
            .filter { it in 14..40 }
            .map { "$it AWG" to cfg.copy(awg = it) }
        Compare.ALLOY -> Alloy.values().map { it.label to cfg.copy(alloy = it) }
        Compare.LENGTH -> listOf(0.5, 1.0, 2.0).map { units.length(cfg.lengthM * it) to cfg.copy(lengthM = cfg.lengthM * it) }
    }
    // Sweep temperature once per wire; each temperature gives its own amps, volts and watts.
    val sweeps = remember(series.map { it.second }) {
        series.map { (_, wire) ->
            (0..80).map { i ->
                val f = i / 80.0
                pointAtTemp(wire, wire.ambientC + (wire.alloy.meltC - wire.ambientC) * f * f)
            }
        }
    }

    val here = if (byAmps) op.amps else op.volts
    // Axis steps in coarse jumps so it holds still while scrubbing.
    val selectedIndex = series.indexOfFirst { it.second == cfg }.coerceAtLeast(0)
    val serviceEnd = sweeps[selectedIndex].lastOrNull { it.tempC <= cfg.alloy.maxServiceC }
    val natural = if (serviceEnd == null) 1.0 else if (byAmps) serviceEnd.amps else serviceEnd.volts
    var xMax = niceCeil(natural)
    if (here > xMax) xMax = niceCeil(here)

    fun yOf(p: OperatingPoint) = if (plot == Plot.TEMP) units.tempValue(p.tempC) else p.watts

    val curves = series.mapIndexed { i, (label, _) ->
        Curve(label, SeriesColors[i % SeriesColors.size], sweeps[i].map { (if (byAmps) it.amps else it.volts) to yOf(it) })
    }

    val yMax = if (plot == Plot.TEMP) {
        units.tempValue(cfg.alloy.meltC)
    } else {
        val visible = curves.flatMap { c -> c.points.filter { it.first <= xMax }.map { it.second } }
        niceCeil(max(visible.maxOrNull() ?: 1.0, op.watts))
    }

    val lines = if (plot == Plot.TEMP) {
        listOf(
            HLine(units.tempValue(60.0), "burns skin", levelColor(Level.CAUTION)),
            HLine(units.tempValue(230.0), "ignites paper", levelColor(Level.DANGER)),
            HLine(units.tempValue(cfg.alloy.maxServiceC), "alloy max", levelColor(Level.CRITICAL))
        )
    } else {
        emptyList()
    }

    Chart(
        curves = curves,
        xMax = xMax,
        yMax = yMax,
        marker = here to yOf(op),
        lines = lines,
        xUnit = if (byAmps) "A" else "V",
        onPick = onPick,
        modifier = Modifier.fillMaxWidth().height(240.dp)
    )
    Note((if (plot == Plot.TEMP) "Temperature (${if (units.fahrenheit) "°F" else "°C"})" else "Watts") +
        " vs " + (if (byAmps) "current" else "voltage") + ". Tap or drag sideways to set it.")
    curves.forEach { Note("━ ${it.label}", it.color) }
    if (compare == Compare.LENGTH && byAmps && plot == Plot.TEMP) {
        Note("The lines overlap on purpose: at a fixed current, length doesn't change temperature. Check the Watts view.")
    }
}

private fun niceCeil(v: Double): Double {
    if (v <= 0.0 || !v.isFinite()) return 1.0
    var scale = 0.001
    while (true) {
        for (m in doubleArrayOf(1.0, 2.0, 3.0, 5.0)) {
            if (m * scale >= v) return m * scale
        }
        scale *= 10
    }
}
