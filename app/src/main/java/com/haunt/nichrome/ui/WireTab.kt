package com.haunt.nichrome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.diameterM
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WireTab(state: LabState, reading: Reading) {
    val units = state.units
    val cfg = reading.cfg
    val round = cfg.shape == Shape.ROUND
    var metering by remember { mutableStateOf(false) }

    TabColumn(if (round) 10.dp else 8.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Segmented(
                listOf(Shape.ROUND, Shape.RIBBON),
                state.shape,
                { if (it == Shape.ROUND) "Round" else "Flat ribbon" },
                state::changeShape,
                Modifier.weight(1f)
            )
            PineButton(
                { metering = true },
                Modifier.height(44.dp),
                line = if (state.useMeasured) Copper else Bough,
                lineWidth = if (state.useMeasured) 2.dp else 1.dp,
                description = "Use a resistance from your meter"
            ) {
                Text(
                    if (state.useMeasured) "${num(units.perLength(state.measuredOhmsM))} ${units.resistanceUnit}" else "Meter it",
                    style = Type.action,
                    color = Copper,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Alloy.values().forEach { alloy ->
                // Always the calculated value, so the alloys can be compared with each other.
                val ohms = units.perLength(cfg.copy(alloy = alloy, measuredOhmsPerM = null).ohmsPerMeter())
                val on = alloy == state.alloy
                Choice(on, { state.alloy = alloy }, Modifier.weight(1f).height(if (round) 56.dp else 52.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(shortName(alloy), style = Type.title, color = Cream, maxLines = 1)
                        Text("${num(ohms)} ${units.resistanceUnit}", style = Type.small, color = Sage, maxLines = 1)
                    }
                }
            }
        }

        if (round) {
            SliderBlock(
                "Gauge", "${state.awg} AWG", state.awg.toDouble(), 14.0..40.0, { state.awg = it.roundToInt() },
                step = 1.0, detail = "${num(diameterM(state.awg) * 1000)} mm", typedUnit = "AWG"
            )
        } else {
            SliderBlock(
                "Width", sizeMain(state.widthMm, units), state.widthMm, WIDTH_RANGE, { state.widthMm = it },
                step = 0.05, detail = sizeOther(state.widthMm, units), compact = true,
                typedUnit = units.sizeUnit, typed = units::sizeFrom
            )
            SliderBlock(
                "Thickness", sizeMain(state.thicknessMm, units), state.thicknessMm, THICKNESS_RANGE, { state.thicknessMm = it },
                step = 0.01, detail = sizeOther(state.thicknessMm, units), compact = true,
                typedUnit = units.sizeUnit, typed = units::sizeFrom
            )
        }
        SliderBlock(
            "Length", units.length(state.lengthM), state.lengthM, LENGTH_RANGE, { state.lengthM = it },
            log = true, compact = !round, typedUnit = units.lengthUnit, typed = units::lengthFrom,
            nudge = if (units.imperial) ::nudgeLength else null,
            snap = if (units.imperial) ::snapLength else null
        )
        TextButton(
            if (round) "Compare all sizes" else "Compare widths",
            { state.sheet = Sheet.SIZES },
            Modifier.fillMaxWidth()
        )
    }

    if (metering) MeterDialog(state, cfg) { metering = false }
}

private fun sizeMain(mm: Double, units: Units): String =
    if (units.imperial) String.format(Locale.US, "%.4f in", mm / 25.4) else String.format(Locale.US, "%.2f mm", mm)

private fun sizeOther(mm: Double, units: Units): String? =
    if (units.imperial) String.format(Locale.US, "%.2f mm", mm) else null

/** Takes exactly what the meter shows across the piece, so there is no per-foot arithmetic to do. */
@Composable
private fun MeterDialog(state: LabState, cfg: WireConfig, onClose: () -> Unit) {
    val units = state.units
    var field by remember {
        val text = num(cfg.ohmsPerMeter() * cfg.lengthM)
        mutableStateOf(TextFieldValue(text, TextRange(0, text.length)))
    }
    val typed = parseNumber(field.text)
    val perMeter = typed?.let { perMeterFromReading(it, cfg.lengthM) }

    fun save() {
        if (perMeter != null) {
            state.measuredOhmsM = perMeter
            state.useMeasured = true
        }
        onClose()
    }

    PineDialog(
        "Ohms across ${units.length(cfg.lengthM)}, cold",
        onClose,
        "Use it",
        ::save,
        extra = {
            if (state.useMeasured) {
                TextButton(
                    "Go back to the calculated value",
                    {
                        state.useMeasured = false
                        onClose()
                    },
                    Modifier.fillMaxWidth().heightIn(min = 44.dp)
                )
            }
        }
    ) {
        NumberField(field, { field = it }, "Ω", ::save)
        Text(
            "Measure end to end, then subtract what the meter reads with its probes touching. " +
                "Keep the size set above: temperature needs it.",
            style = Type.small,
            color = Sage
        )
        if (perMeter != null) {
            Text(
                "At this size that means ρ = ${num(perMeter * cfg.crossSectionMm2)} Ω·mm²/m. " +
                    "80/20 is 1.09, 60/16 1.11, 70/30 1.18, A1 1.45.",
                style = Type.small,
                color = Sage
            )
        } else if (typed != null) {
            Text("That can't be right for this length.", style = Type.small, color = Ember)
        }
    }
}
