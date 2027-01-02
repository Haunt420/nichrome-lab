package com.haunt.nichrome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haunt.nichrome.physics.M_PER_FT
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.PowerSource
import com.haunt.nichrome.physics.Shape
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PowerTab(state: LabState, reading: Reading) {
    val units = state.units
    val op = reading.op
    val cfg = reading.cfg
    val source = POWER_SOURCES.firstOrNull { it.name == state.sourceName }

    TabColumn(10.dp) {
        Segmented(
            Drive.values().toList(),
            state.drive,
            { it.label },
            { state.changeDrive(it, op, source?.volts) },
            Modifier.fillMaxWidth()
        )
        when (state.drive) {
            Drive.VOLTS -> SliderBlock(
                "Voltage", "${num(state.volts)} V", state.volts, VOLTS_RANGE, state::changeVolts,
                log = true, typedUnit = "V"
            )
            Drive.AMPS -> SliderBlock(
                "Current", "${num(state.amps)} A", state.amps, AMPS_RANGE, state::changeAmps,
                log = true, typedUnit = "A"
            )
            Drive.TEMP -> SliderBlock(
                "Target temperature",
                units.temp(op.tempC),
                op.tempC,
                targetRange(cfg),
                state::changeTarget,
                nudge = { current, direction ->
                    val size = if (units.fahrenheit) 10 else 5
                    units.tempFrom((units.tempValue(current).roundToInt() + direction * size).toDouble())
                },
                typedUnit = if (units.fahrenheit) "°F" else "°C",
                typed = units::tempFrom
            )
        }

        val perLength = if (units.imperial) "${num(op.wattsPerMeter * M_PER_FT)} W/ft" else "${num(op.wattsPerMeter)} W/m"
        val load = if (units.imperial) "${num(op.surfaceLoad * 6.4516)} W/in²" else "${num(op.surfaceLoad)} W/cm²"
        Text(
            "$perLength · $load · ${num(op.ohmsCold)} Ω cold",
            style = Type.small,
            color = Sage,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        if (state.drive == Drive.TEMP) {
            if (cfg.shape == Shape.RIBBON) {
                Text("Ribbon can run hotter than estimated. Aim about 30% low and work up.", style = Type.small, color = Amber)
            }
            LengthHelper(state, reading, source?.volts ?: state.volts)
        }

        Spacer(Modifier.weight(1f))
        SourceCard(state, reading, source)
    }
}

/** At a held temperature: how long to cut the wire so the volts on hand are the right volts. */
@Composable
private fun LengthHelper(state: LabState, reading: Reading, volts: Double) {
    val units = state.units
    val cfg = reading.cfg
    val temp = reading.op.tempC
    val length = remember(cfg, temp, volts) { lengthFor(cfg, temp, volts) }
    val fits = length != null && abs(length - cfg.lengthM) < 0.002
    val goal = "${units.temp(temp)} on ${tick(volts)} V"

    Row(
        Modifier.fillMaxWidth().border(1.dp, Bough, Corner).heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            val title = when {
                length == null -> "No length reaches $goal"
                fits -> "${units.length(cfg.lengthM)} is right"
                else -> "Cut to ${units.length(length)}"
            }
            val detail = when {
                length == null -> "Try another source or gauge."
                else -> "reaches $goal"
            }
            Text(title, style = Type.action, color = Cream)
            Text(detail, style = Type.small, color = Sage)
        }
        if (length != null && !fits) {
            TextButton("Use length", { state.lengthM = length })
        }
    }
}

private fun statusColor(status: SourceStatus) = when (status) {
    SourceStatus.OK -> Safe
    SourceStatus.CLOSE -> Amber
    SourceStatus.OVER -> Ember
}

/** The power source in use and whether it can cope. Opens the list. */
@Composable
private fun SourceCard(state: LabState, reading: Reading, source: PowerSource?) {
    val (line, status) = sourceLine(reading.op, source?.volts, state.supplyMax)
    val assumed = source == null && status == SourceStatus.OK
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Corner)
            .background(Needle)
            .clickable(onClickLabel = "Choose a power source", role = Role.Button) {
                state.sourceGroup = ""
                state.sheet = Sheet.SOURCES
            }
            .heightIn(min = 60.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Glyph(Icons.Battery, Copper, Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(source?.name ?: "Pick a power source", style = Type.action, color = Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (assumed) "Assuming it gives up to ${limitText(state.supplyMax)}" else line,
                style = Type.small,
                color = if (assumed) Sage else statusColor(status),
                maxLines = 2
            )
        }
        Glyph(Icons.Chevron, Sage, Modifier.size(20.dp))
    }
}
