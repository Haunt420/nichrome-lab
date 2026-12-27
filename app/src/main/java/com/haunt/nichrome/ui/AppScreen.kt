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
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.assess
import com.haunt.nichrome.physics.diameterM
import com.haunt.nichrome.physics.hotCase
import com.haunt.nichrome.physics.pointAtTemp
import com.haunt.nichrome.physics.solveForCurrent
import com.haunt.nichrome.physics.solveForVoltage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Which of the two linked values stays put when the wire changes: the one last touched. */
private enum class Drive { AMPS, VOLTS }

private enum class Compare(val label: String) {
    NONE("Just this"), GAUGE("Sizes"), ALLOY("Alloys"), LENGTH("Lengths")
}

private enum class Plot(val label: String) { TEMP("Temperature"), WATTS("Watts") }

private val RibbonWidths = listOf(0.5, 0.8, 1.0, 1.2, 1.5, 2.0, 2.5, 3.0, 4.0)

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
    var shape by rememberSaveable { mutableStateOf(Shape.ROUND) }
    var widthMm by rememberSaveable { mutableDoubleStateOf(1.0) }
    var thicknessMm by rememberSaveable { mutableDoubleStateOf(0.1) }
    var sourceName by rememberSaveable { mutableStateOf("") }
    var showSources by rememberSaveable { mutableStateOf(false) }
    var useMeasured by rememberSaveable { mutableStateOf(false) }
    var measuredOhmsM by rememberSaveable { mutableDoubleStateOf(11.6) }

    val units = Units(fahrenheit, imperial)
    val cfg = WireConfig(
        alloy, awg, lengthM, ambientC, setup, coilId, pitch, insulation, insulationMm,
        shape, widthMm, thicknessMm, if (useMeasured) measuredOhmsM else null
    )
    val op = remember(cfg, drive, amps, volts) {
        if (drive == Drive.AMPS) solveForCurrent(cfg, amps) else solveForVoltage(cfg, volts)
    }
    // Ribbon temperatures are uncertain, so its safety rating uses the hotter case.
    val hot = remember(cfg, drive, amps, volts) {
        hotCase(cfg)?.let { if (drive == Drive.AMPS) solveForCurrent(it, amps) else solveForVoltage(it, volts) }
    }
    val report = assess(cfg, if (hot == null) op else op.copy(tempC = hot.tempC, melts = hot.melts), supplyMax)

    val header: @Composable () -> Unit = {
        Header(cfg, op, hot, report, units, onTemp = { fahrenheit = !fahrenheit }, onLength = { imperial = !imperial })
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
                    Note("Volts and amps are locked together by the wire's resistance. Move either one and the other follows.")
                    Scrubber("Voltage", op.volts, 0.1..120.0, "${num(op.volts)} V", {
                        volts = it
                        drive = Drive.VOLTS
                        sourceName = ""
                    }, log = true, typedUnit = "V")
                    Scrubber("Current", op.amps, 0.05..100.0, "${num(op.amps)} A", {
                        amps = it
                        drive = Drive.AMPS
                        sourceName = ""
                    }, log = true, typedUnit = "A")
                    Note(
                        if (drive == Drive.VOLTS) "Holding volts: change the wire and the amps follow."
                        else "Holding amps: change the wire and the volts follow."
                    )
                    Scrubber("Max amps your power source can give", supplyMax, 0.002..1000.0, "${num(supplyMax)} A", {
                        supplyMax = it
                        sourceName = ""
                    }, log = true, typedUnit = "A")
                    Note("This doesn't change the wire. It only sets the overload warning.")
                }

                Panel("Batteries & power sources") {
                    Chip(if (showSources) "Hide chart" else "Show chart", showSources) { showSources = !showSources }
                    if (showSources) {
                        SourceChart(cfg, sourceName) { source ->
                            sourceName = source.name
                            drive = Drive.VOLTS
                            volts = source.volts
                            supplyMax = source.maxAmps
                        }
                    }
                }

                Panel("Wire") {
                    ChipRow(Shape.values().toList(), shape, { it.label }) {
                        shape = it
                        if (it == Shape.RIBBON && setup == Setup.COIL) setup = Setup.STRAIGHT
                        // A reading taken on one shape of wire means nothing for the other.
                        useMeasured = false
                    }
                    val sizeName = if (shape == Shape.ROUND) "$awg AWG" else "this ribbon size"
                    Note("Alloy — tap to select. Calculated resistance for $sizeName at room temperature.")
                    Alloy.values().forEach { option ->
                        AlloyRow(option, cfg.copy(alloy = option, measuredOhmsPerM = null), option == alloy, units) {
                            alloy = option
                        }
                    }
                    if (shape == Shape.ROUND) {
                        Scrubber(
                            "Gauge (higher = thinner)", awg.toDouble(), 14.0..40.0,
                            "$awg AWG · ${num(diameterM(awg) * 1000)} mm",
                            { awg = it.roundToInt() }, step = 1.0, typedUnit = "AWG"
                        )
                    } else {
                        Scrubber(
                            "Width", widthMm, 0.2..6.0, units.size(widthMm), { widthMm = it },
                            step = 0.05, typed = units::sizeFrom, typedUnit = units.sizeUnit
                        )
                        Scrubber(
                            "Thickness", thicknessMm, 0.04..0.6, units.size(thicknessMm), { thicknessMm = it },
                            step = 0.01, typed = units::sizeFrom, typedUnit = units.sizeUnit
                        )
                        val roundD = sqrt(4 * cfg.crossSectionMm2 / PI)
                        val nearest = (14..40).minByOrNull { abs(diameterM(it) * 1000 - roundD) } ?: 24
                        val surfaceRatio = cfg.heatDiameterM * 1000 / roundD
                        Note("Section is close to $nearest AWG, with ${num(surfaceRatio)}× the surface, so it runs cooler.")
                    }
                    Scrubber(
                        "Length", lengthM, 0.025..15.0, units.length(lengthM), { lengthM = it },
                        log = true, typed = units::lengthFrom, typedUnit = units.lengthUnit
                    )
                    Chip("Use my measured resistance", useMeasured) {
                        if (!useMeasured) measuredOhmsM = cfg.ohmsPerMeter().coerceIn(0.05, 500.0)
                        useMeasured = !useMeasured
                    }
                    if (useMeasured) {
                        Scrubber(
                            "Measured, cold", measuredOhmsM, 0.05..500.0,
                            "${num(units.perLength(measuredOhmsM))} ${units.resistanceUnit}",
                            { measuredOhmsM = it }, log = true,
                            typed = units::ohmsPerMFrom, typedUnit = units.resistanceUnit
                        )
                        Note("Subtract your meter's lead resistance first. The size above still sets the surface, so temperature needs it.")
                        cfg.impliedResistivity?.let { rho ->
                            Note(
                                "At this size that reading means ρ = ${num(rho)} Ω·mm²/m. " +
                                    "80/20 is 1.09, 60/16 1.11, 70/30 1.18, A1 1.45. " +
                                    "A small thickness error moves this a lot; use a magnet too."
                            )
                        }
                    }
                }

                Panel("Setup") {
                    val setups = Setup.values().filter { shape == Shape.ROUND || it != Setup.COIL }
                    ChipRow(setups, setup, { it.label }) { setup = it }
                    when (setup) {
                        Setup.STRAIGHT -> {
                            Note("Bare wire stretched level in still air.")
                            if (shape == Shape.RIBBON) {
                                Note(
                                    "Toaster elements are usually designed for 20-40 W/in² (3.1-6.2 W/cm²). " +
                                        "You are at ${num(op.surfaceLoad * 6.4516)} W/in². " +
                                        "Ribbon temperatures are estimates; a mica card is not modelled."
                                )
                            }
                        }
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
                        if (drive == Drive.AMPS) amps = x.coerceIn(0.05, 100.0) else volts = x.coerceIn(0.1, 120.0)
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
                    if (shape == Shape.RIBBON) {
                        Note("Ribbon can run hotter than estimated. Start about 30% under these amps and work up.")
                    }
                    Chip("Apply to wire", false) {
                        if (drive == Drive.AMPS) amps = need.amps.coerceIn(0.05, 100.0)
                        else volts = need.volts.coerceIn(0.1, 120.0)
                    }
                }

                Panel("Resistance reference") {
                    Chip(if (showTable) "Hide full table" else "Show all sizes", showTable) { showTable = !showTable }
                    if (showTable) {
                        if (shape == Shape.ROUND) {
                            ReferenceTable("AWG", (14..40).map { "$it" to cfg.copy(awg = it) }, awg.toString(), units) {
                                awg = it.awg
                            }
                        } else {
                            val rows = RibbonWidths.map { num(it) to cfg.copy(widthMm = it) }
                            Note("Width in mm at ${units.size(thicknessMm)} thick.")
                            ReferenceTable("mm", rows, num(widthMm), units) { widthMm = it.widthMm }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(
    cfg: WireConfig,
    op: OperatingPoint,
    hot: OperatingPoint?,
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
        WireView(cfg, op, Modifier.fillMaxWidth().height(90.dp))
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
        report.hazards.firstOrNull()?.let {
            val more = if (report.hazards.size > 1) " (+${report.hazards.size - 1} more below)" else ""
            Note(it.text + more, color)
        }
        if (hot != null) {
            val worst = if (hot.melts) "burning out" else units.temp(hot.tempC)
            Note("Ribbon estimate. Could reach $worst; the rating assumes that.")
        }
        Row(Modifier.fillMaxWidth()) {
            Readout("HEAT OUT", "${num(op.watts)} W", Modifier.weight(1.2f))
            Readout("CURRENT", "${num(op.amps)} A", Modifier.weight(1f))
            Readout("VOLTS", "${num(op.volts)} V", Modifier.weight(1f))
            Readout("OHMS HOT", num(op.ohmsHot), Modifier.weight(1f))
        }
        val perLength = if (units.imperial) "${num(op.wattsPerMeter * M_PER_FT)} W/ft" else "${num(op.wattsPerMeter)} W/m"
        val load = if (units.imperial) "${num(op.surfaceLoad * 6.4516)} W/in²" else "${num(op.surfaceLoad)} W/cm²"
        Note("$perLength · $load surface · ${num(op.ohmsCold)} Ω cold")
    }
}

@Composable
private fun AlloyRow(alloy: Alloy, wire: WireConfig, selected: Boolean, units: Units, onClick: () -> Unit) {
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
            Text("${num(wire.ohmsPerFoot())} Ω/ft", color = Bright, fontFamily = FontFamily.Monospace, fontSize = 14.sp)
            Text("${num(wire.ohmsPerMeter())} Ω/m", color = Dim, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ReferenceTable(
    heading: String,
    rows: List<Pair<String, WireConfig>>,
    selected: String,
    units: Units,
    onSelect: (WireConfig) -> Unit
) {
    Note("Calculated ${units.resistanceUnit} at room temperature. Tap a row to use that size.")
    Row(Modifier.fillMaxWidth()) {
        listOf(heading, "80/20", "70/30", "60/16", "A1").forEach {
            Text(it, color = Dim, fontSize = 11.sp, modifier = Modifier.weight(1f))
        }
    }
    rows.forEach { (name, wire) ->
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (name == selected) Maroon else Color.Transparent)
                .clickable { onSelect(wire) }
                .padding(vertical = 4.dp)
        ) {
            val cells = listOf(name) + Alloy.values().map {
                num(units.perLength(wire.copy(alloy = it, measuredOhmsPerM = null).ohmsPerMeter()))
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
    // A measured reading belongs to one size and alloy, so comparisons across those use calculated values.
    val calculated = cfg.copy(measuredOhmsPerM = null)
    val round = cfg.shape == Shape.ROUND
    val series: List<Pair<String, WireConfig>> = when (compare) {
        Compare.NONE -> listOf(
            (if (round) "${cfg.awg} AWG " else "${num(cfg.widthMm)}×${num(cfg.thicknessMm)} mm ") + cfg.alloy.label to cfg
        )
        Compare.GAUGE -> if (round) {
            listOf(cfg.awg - 4, cfg.awg - 2, cfg.awg, cfg.awg + 2)
                .filter { it in 14..40 }
                .map { "$it AWG" to calculated.copy(awg = it) }
        } else {
            listOf(0.5, 1.0, 1.5, 2.0).map {
                "${num(cfg.widthMm * it)} mm wide" to calculated.copy(widthMm = cfg.widthMm * it)
            }
        }
        Compare.ALLOY -> Alloy.values().map { it.label to calculated.copy(alloy = it) }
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
    val selectedIndex = series
        .indexOfFirst { it.second.copy(measuredOhmsPerM = cfg.measuredOhmsPerM) == cfg }
        .coerceAtLeast(0)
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
    if (cfg.measuredOhmsPerM != null && (compare == Compare.ALLOY || compare == Compare.GAUGE)) {
        Note("These lines use calculated resistance, so the dot (your reading) may sit off them.")
    }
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
