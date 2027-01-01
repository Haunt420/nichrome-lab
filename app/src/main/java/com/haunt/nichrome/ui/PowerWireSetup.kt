package com.haunt.nichrome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Insulation
import com.haunt.nichrome.physics.M_PER_FT
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.diameterM
import com.haunt.nichrome.physics.solveForCurrent
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** True on very short screens, where the whole page scrolls and tabs must not scroll on their own. */
val LocalPageScrolls = compositionLocalOf { false }

/** A tab's body. It fills the space under the readouts and scrolls only if it doesn't fit. */
@Composable
fun TabColumn(spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
    val arrangement = Arrangement.spacedBy(spacing)
    val padding = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    if (LocalPageScrolls.current) {
        Column(Modifier.fillMaxWidth().then(padding), verticalArrangement = arrangement, content = content)
    } else {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val full = maxHeight
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = full).then(padding),
                verticalArrangement = arrangement,
                content = content
            )
        }
    }
}

// ---------------------------------------------------------------- power

@Composable
fun PowerTab(state: LabState, reading: Reading) {
    val units = state.units
    val op = reading.op
    val cfg = reading.cfg
    TabColumn(10.dp) {
        SliderBlock(
            "VOLTAGE", "${num(op.volts)} V", Arc, op.volts, VOLTS_RANGE, state::changeVolts,
            log = true, tag = if (state.drive == Drive.VOLTS) "held" else null, typedUnit = "V"
        )
        SliderBlock(
            "CURRENT", "${num(op.amps)} A", Corona, op.amps, AMPS_RANGE, state::changeAmps,
            log = true, tag = if (state.drive == Drive.AMPS) "held" else null, typedUnit = "A"
        )
        val lowest = max(40.0, cfg.ambientC)
        SliderBlock(
            "TARGET HEAT",
            if (op.melts) "melts" else units.temp(op.tempC),
            Hot,
            op.tempC,
            lowest..cfg.alloy.maxServiceC,
            state::aimFor,
            nudge = { current, direction ->
                val size = if (units.fahrenheit) 10 else 5
                units.tempFrom((units.tempValue(current).roundToInt() + direction * size).toDouble())
            },
            typedUnit = if (units.fahrenheit) "°F" else "°C",
            typed = units::tempFrom
        )
        if (cfg.shape == Shape.RIBBON) {
            Text("Ribbon can run hotter than estimated. Aim about 30% low and work up.", style = Type.small, color = Dim)
        }
        val perLength = if (units.imperial) "${num(op.wattsPerMeter * M_PER_FT)} W/ft" else "${num(op.wattsPerMeter)} W/m"
        val load = if (units.imperial) "${num(op.surfaceLoad * 6.4516)} W/in²" else "${num(op.surfaceLoad)} W/cm²"
        Text(
            "$perLength · $load · ${num(op.ohmsCold)} Ω cold",
            style = Type.small,
            color = Dim,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.weight(1f))
        SourceCard(state)
    }
}

@Composable
private fun SourceCard(state: LabState) {
    val source = POWER_SOURCES.firstOrNull { it.name == state.sourceName }
    Row(
        Modifier.fillMaxWidth().background(Deck, Sharp).border(1.dp, Edge, Sharp).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Glyph(Icons.Battery, Volt, Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(source?.name ?: "No power source picked", style = Type.body, color = Bright, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (source != null) {
                    "${tick(source.volts)} V, gives up to ${limitText(source.maxAmps)} (${source.basis.label})"
                } else {
                    "Assuming it gives up to ${limitText(state.supplyMax)}"
                },
                style = Type.small,
                color = Dim,
                maxLines = 2
            )
        }
        DeckButton(
            {
                state.sourceGroup = ""
                state.tableView = TableView.SOURCES
                state.tab = Tab.TABLES
            },
            Modifier.size(76.dp, 36.dp),
            fill = Surge,
            line = Surge
        ) {
            Text(if (source == null) "Choose" else "Change", style = Type.body, color = Bright)
        }
    }
}

// ---------------------------------------------------------------- wire

@Composable
fun WireTab(state: LabState, reading: Reading) {
    val units = state.units
    val cfg = reading.cfg
    val round = cfg.shape == Shape.ROUND
    var metering by remember { mutableStateOf(false) }

    TabColumn(if (round) 8.dp else 6.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Segmented(
                listOf(Shape.ROUND, Shape.RIBBON),
                state.shape,
                { if (it == Shape.ROUND) "Round" else "Ribbon" },
                state::changeShape,
                Modifier.weight(1f)
            )
            DeckButton(
                { metering = true },
                Modifier.height(46.dp),
                line = if (state.useMeasured) Arc else Edge,
                lineWidth = if (state.useMeasured) 2.dp else 1.dp
            ) {
                Text(
                    if (state.useMeasured) "${num(units.perLength(state.measuredOhmsM))} ${units.resistanceUnit}" else "Use meter Ω",
                    style = Type.body,
                    color = if (state.useMeasured) Arc else Dim,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }

        // Ribbon needs an extra slider, so its alloys sit in one row.
        val rows = if (round) listOf(listOf(Alloy.NICR80, Alloy.NICR70), listOf(Alloy.NICR60, Alloy.KANTHAL_A1))
        else listOf(Alloy.values().toList())
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { alloy ->
                    AlloyTile(alloy, cfg, units, alloy == state.alloy, compact = !round, Modifier.weight(1f)) {
                        state.alloy = alloy
                    }
                }
            }
        }

        if (round) {
            SliderBlock(
                "GAUGE", "${state.awg} AWG · ${num(diameterM(state.awg) * 1000)} mm", Arc,
                state.awg.toDouble(), 14.0..40.0, { state.awg = it.roundToInt() },
                step = 1.0, gap = 4.dp, typedUnit = "AWG"
            )
        } else {
            SliderBlock(
                "WIDTH", units.size(state.widthMm), Arc, state.widthMm, WIDTH_RANGE, { state.widthMm = it },
                step = 0.05, gap = 4.dp, typedUnit = units.sizeUnit, typed = units::sizeFrom
            )
            SliderBlock(
                "THICKNESS", units.size(state.thicknessMm), Arc, state.thicknessMm, THICKNESS_RANGE, { state.thicknessMm = it },
                step = 0.01, gap = 4.dp, typedUnit = units.sizeUnit, typed = units::sizeFrom
            )
        }
        SliderBlock(
            "LENGTH", units.length(state.lengthM), Arc, state.lengthM, LENGTH_RANGE, { state.lengthM = it },
            log = true, gap = 4.dp, typedUnit = units.lengthUnit, typed = units::lengthFrom,
            nudge = if (units.imperial) ::nudgeLength else null,
            snap = if (units.imperial) ::snapLength else null
        )
        if (!round) {
            val same = sqrt(4 * cfg.crossSectionMm2 / PI)
            val nearest = (14..40).minByOrNull { abs(diameterM(it) * 1000 - same) } ?: 24
            val surface = cfg.heatDiameterM * 1000 / same
            Text(
                "Like $nearest AWG with ${num(surface)}× the surface, so it runs cooler.",
                style = Type.small,
                color = Dim
            )
        }
    }

    if (metering) MeterDialog(state, cfg) { metering = false }
}

@Composable
private fun AlloyTile(
    alloy: Alloy,
    cfg: WireConfig,
    units: Units,
    selected: Boolean,
    compact: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    // Always the calculated value, so the alloys can be compared with each other.
    val ohms = units.perLength(cfg.copy(alloy = alloy, measuredOhmsPerM = null).ohmsPerMeter())
    val name = if (selected) Arc else Bright
    Choice(selected, onClick, modifier) {
        if (compact) {
            Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(shortName(alloy), style = Type.section, color = name, maxLines = 1, modifier = Modifier.lineBox(22.sp))
                Text(num(ohms), style = Type.body, color = Bright, maxLines = 1)
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(alloy.label, style = Type.section, color = name, maxLines = 1, modifier = Modifier.weight(1f).lineBox(22.sp))
                    Text("max ${units.tempValue(alloy.maxServiceC).roundToInt()}°", style = Type.small, color = Dim, maxLines = 1)
                }
                Text("${num(ohms)} ${units.resistanceUnit}", style = Type.readout, color = Bright, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MeterDialog(state: LabState, cfg: WireConfig, onClose: () -> Unit) {
    val units = state.units
    val start = if (state.useMeasured) state.measuredOhmsM else cfg.ohmsPerMeter()
    var field by remember {
        val text = num(units.perLength(start))
        mutableStateOf(TextFieldValue(text, TextRange(0, text.length)))
    }
    val typed = parseNumber(field.text)?.let { units.ohmsPerMFrom(it) }?.takeIf { it > 0 }

    fun save() {
        if (typed != null) {
            state.measuredOhmsM = typed.coerceIn(MEASURED_RANGE)
            state.useMeasured = true
        }
        onClose()
    }

    DeckDialog(
        "MEASURED RESISTANCE, COLD",
        onClose,
        "Use it",
        ::save,
        extra = {
            if (state.useMeasured) {
                DeckButton(
                    {
                        state.useMeasured = false
                        onClose()
                    },
                    Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) { Text("Go back to the calculated value", style = Type.body, color = Arc) }
            }
        }
    ) {
        NumberField(field, { field = it }, units.resistanceUnit, ::save)
        Text(
            "Subtract your meter's lead resistance first. The size above still sets the surface, so temperature needs it.",
            style = Type.small,
            color = Dim
        )
        if (typed != null) {
            Text(
                "At this size that reading means ρ = ${num(typed * cfg.crossSectionMm2)} Ω·mm²/m. " +
                    "80/20 is 1.09, 60/16 1.11, 70/30 1.18, A1 1.45. " +
                    "A small thickness error moves this a lot, so check with a magnet too.",
                style = Type.small,
                color = Dim
            )
        }
    }
}

// ---------------------------------------------------------------- setup

@Composable
fun SetupTab(state: LabState, reading: Reading) {
    val units = state.units
    val cfg = reading.cfg
    val op = reading.op

    TabColumn(8.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The coil data covers round wire only.
            Setup.values().filter { cfg.shape == Shape.ROUND || it != Setup.COIL }.forEach { setup ->
                val on = setup == state.setup
                val color = if (on) Arc else Dim
                val icon = when (setup) {
                    Setup.STRAIGHT -> Icons.Straight
                    Setup.COIL -> Icons.Coil
                    Setup.FOAM -> Icons.Foam
                    Setup.INSULATED -> Icons.Insulated
                }
                Choice(on, { state.setup = setup }, Modifier.weight(1f).height(64.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Glyph(icon, color, Modifier.size(32.dp, 20.dp), viewWidth = 32f, viewHeight = 20f)
                        Text(setup.label, style = Type.small, color = color, maxLines = 1)
                    }
                }
            }
        }

        when (state.setup) {
            Setup.COIL -> {
                SliderBlock(
                    "CORE DIAMETER", "${tick((state.coilId * 10).roundToInt() / 10.0)} mm", Arc, state.coilId, 1.0..25.0, { state.coilId = it },
                    step = 0.1, gap = 4.dp, typedUnit = "mm"
                )
                SliderBlock(
                    "TURN SPACING", "${tick((state.pitch * 10).roundToInt() / 10.0)}× wire", Arc, state.pitch, 1.0..6.0,
                    { state.pitch = it }, step = 0.1, gap = 4.dp, typedUnit = "×"
                )
            }
            Setup.INSULATED -> {
                Insulation.values().toList().chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { material ->
                            val on = material == state.insulation
                            Choice(on, { state.insulation = material }, Modifier.weight(1f).height(36.dp)) {
                                Text(material.label, style = Type.small, color = if (on) Arc else Dim, maxLines = 1)
                            }
                        }
                    }
                }
                SliderBlock(
                    "WRAP THICKNESS", "${tick(state.insulationMm)} mm", Arc, state.insulationMm, 1.0..50.0,
                    { state.insulationMm = it }, step = 1.0, gap = 4.dp, typedUnit = "mm"
                )
            }
            Setup.STRAIGHT, Setup.FOAM -> Unit
        }

        SliderBlock(
            "ROOM TEMP", units.temp(state.ambientC), Arc, state.ambientC, -20.0..60.0, { state.ambientC = it },
            step = 1.0, gap = 4.dp, typedUnit = if (units.fahrenheit) "°F" else "°C", typed = units::tempFrom
        )

        when (state.setup) {
            Setup.STRAIGHT -> {
                Text("Bare wire stretched level in still air.", style = Type.small, color = Dim)
                if (cfg.shape == Shape.RIBBON) {
                    Text(
                        "Toaster elements are usually designed for 20-40 W/in² (3.1-6.2 W/cm²). " +
                            "You are at ${num(op.surfaceLoad * 6.4516)} W/in². A mica card is not modelled.",
                        style = Type.small,
                        color = Dim
                    )
                }
            }
            Setup.FOAM -> Text(
                "Shows idle temperature, not cutting. Foam pulls heat away while you cut. " +
                    "Aim for ${units.temp(200.0)} to ${units.temp(300.0)} idle and ventilate.",
                style = Type.small,
                color = Dim
            )
            Setup.COIL -> {
                val d = diameterM(cfg.awg) * 1000
                val around = PI * (cfg.coilIdMm + d)
                val along = cfg.coilPitch * d
                val turns = cfg.lengthM * 1000 / sqrt(around * around + along * along)
                Text(
                    "About ${num(turns)} turns, coil ${units.length(turns * along / 1000)} long.\n" +
                        "Heat fit is for a 1/8″ core; size only changes length.",
                    style = Type.small,
                    color = Dim
                )
            }
            Setup.INSULATED -> {
                val bare = remember(cfg, op.amps) { solveForCurrent(cfg.copy(setup = Setup.STRAIGHT), op.amps) }
                val outer = op.outerC?.let { "Outer surface: ${units.temp(it)}. " } ?: ""
                val cooler = if (bare.tempC > op.tempC + 2) {
                    "The layer adds surface, so it runs cooler than bare wire here. That flips at higher power."
                } else {
                    ""
                }
                Text(outer + cooler, style = Type.small, color = Dim)
            }
        }
    }
}
