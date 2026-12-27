package com.haunt.nichrome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haunt.nichrome.physics.Level
import com.haunt.nichrome.physics.POWER_SOURCES
import com.haunt.nichrome.physics.PowerSource
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.solveForVoltage

/** Current limits of common sources, and what each would push through this wire. */
@Composable
fun SourceChart(cfg: WireConfig, selected: String, onPick: (PowerSource) -> Unit) {
    val draws = remember(cfg) { POWER_SOURCES.map { solveForVoltage(cfg, it.volts).amps } }
    Note("Tap one to load its volts and max amps. \"Draws\" is for your current wire, before battery sag.")
    var group = ""
    POWER_SOURCES.forEachIndexed { index, source ->
        if (source.group != group) {
            group = source.group
            Text(group, color = Bright, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        }
        SourceRow(source, draws[index], source.name == selected) { onPick(source) }
    }
    Note("Series cells add volts, not amps. Parallel adds amps, only with matched cells.")
    Note("Rules of thumb and label figures are not guarantees. Check your own battery or supply.")
}

@Composable
private fun SourceRow(source: PowerSource, draw: Double, selected: Boolean, onClick: () -> Unit) {
    val color = when {
        draw > source.maxAmps -> levelColor(Level.DANGER)
        draw > source.maxAmps * 0.8 -> levelColor(Level.CAUTION)
        else -> levelColor(Level.SAFE)
    }
    val verdict = when {
        draw > source.maxAmps -> "too much"
        draw > source.maxAmps * 0.8 -> "close"
        else -> "ok"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Maroon else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(source.name, color = Bright, fontSize = 13.sp)
            Text(
                "${source.volts} V · max ${amps(source.maxAmps)} · ${source.basis.label}",
                color = Dim, fontSize = 11.sp
            )
            if (source.note.isNotEmpty()) Text(source.note, color = Dim, fontSize = 11.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("draws ${amps(draw)}", color = color, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text(verdict, color = color, fontSize = 11.sp)
        }
    }
}

private fun amps(a: Double): String = if (a < 0.1) "${num(a * 1000)} mA" else "${num(a)} A"
