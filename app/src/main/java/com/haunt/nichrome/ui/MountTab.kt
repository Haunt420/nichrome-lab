package com.haunt.nichrome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haunt.nichrome.physics.Insulation
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.diameterM
import com.haunt.nichrome.physics.solveForCurrent
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun MountTab(state: LabState, reading: Reading) {
    val units = state.units
    val cfg = reading.cfg
    val op = reading.op
    var resetting by remember { mutableStateOf(false) }
    val busy = state.setup == Setup.COIL || state.setup == Setup.INSULATED

    TabColumn(if (busy) 8.dp else 10.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // The coil data covers round wire only.
            Setup.values().filter { cfg.shape == Shape.ROUND || it != Setup.COIL }.forEach { setup ->
                val on = setup == state.setup
                val color = if (on) Copper else Sage
                val icon = when (setup) {
                    Setup.STRAIGHT -> Icons.Straight
                    Setup.COIL -> Icons.Coil
                    Setup.FOAM -> Icons.Foam
                    Setup.INSULATED -> Icons.Insulated
                }
                Choice(on, { state.setup = setup }, Modifier.weight(1f).height(60.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Glyph(icon, color, Modifier.size(32.dp, 20.dp), viewWidth = 32f, viewHeight = 20f)
                        Text(setup.label, style = Type.small, color = if (on) Cream else Sage, maxLines = 1)
                    }
                }
            }
        }

        when (state.setup) {
            Setup.COIL -> {
                SliderBlock(
                    "Core diameter", "${tick((state.coilId * 10).roundToInt() / 10.0)} mm", state.coilId, 1.0..25.0,
                    { state.coilId = it }, step = 0.1, compact = true, typedUnit = "mm"
                )
                SliderBlock(
                    "Turn spacing", "${tick((state.pitch * 10).roundToInt() / 10.0)}× wire", state.pitch, 1.0..6.0,
                    { state.pitch = it }, step = 0.1, compact = true, typedUnit = "×"
                )
            }
            Setup.INSULATED -> {
                Insulation.values().toList().chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { material ->
                            val on = material == state.insulation
                            Choice(on, { state.insulation = material }, Modifier.weight(1f).height(40.dp)) {
                                Text(material.label, style = Type.small, color = if (on) Cream else Sage, maxLines = 1)
                            }
                        }
                    }
                }
                SliderBlock(
                    "Wrap thickness", "${tick(state.insulationMm)} mm", state.insulationMm, 1.0..50.0,
                    { state.insulationMm = it }, step = 1.0, compact = true, typedUnit = "mm"
                )
            }
            Setup.STRAIGHT, Setup.FOAM -> Unit
        }

        SliderBlock(
            "Room temperature", units.temp(state.ambientC), state.ambientC, -20.0..60.0, { state.ambientC = it },
            step = 1.0, compact = busy, typedUnit = if (units.fahrenheit) "°F" else "°C", typed = units::tempFrom
        )

        when (state.setup) {
            Setup.STRAIGHT -> {
                Text("Bare wire stretched level in still air.", style = Type.small, color = Sage)
                if (cfg.shape == Shape.RIBBON) {
                    Text(
                        "Toaster elements are usually designed for 20-40 W/in² (3.1-6.2 W/cm²). " +
                            "You are at ${num(op.surfaceLoad * 6.4516)} W/in². A mica card is not modelled.",
                        style = Type.small,
                        color = Sage
                    )
                }
            }
            Setup.FOAM -> Text(
                "Shows idle temperature, not cutting. Foam pulls heat away while you cut. " +
                    "Aim for ${units.temp(200.0)} to ${units.temp(300.0)} idle and ventilate.",
                style = Type.small,
                color = Sage
            )
            Setup.COIL -> {
                val d = diameterM(cfg.awg) * 1000
                val around = PI * (cfg.coilIdMm + d)
                val along = cfg.coilPitch * d
                val turns = cfg.lengthM * 1000 / sqrt(around * around + along * along)
                Text(
                    "About ${num(turns)} turns, coil ${units.length(turns * along / 1000)} long. " +
                        "Heat fit is for a 1/8″ core; size only changes length.",
                    style = Type.small,
                    color = Sage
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
                Text(outer + cooler, style = Type.small, color = Sage)
            }
        }

        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Segmented(
                listOf(true, false), state.fahrenheit, { if (it) "°F" else "°C" }, { state.fahrenheit = it },
                Modifier.weight(1f)
            )
            Segmented(
                listOf(true, false), state.imperial, { if (it) "inches" else "metric" }, { state.imperial = it },
                Modifier.weight(1.5f)
            )
            TextButton("Reset", { resetting = true })
        }
    }

    if (resetting) {
        PineDialog("Reset everything?", { resetting = false }, "Reset", {
            state.reset()
            resetting = false
        }) {
            Text("Wire, mount and power go back to the starting values. Your units stay.", style = Type.body, color = Sage)
        }
    }
}
