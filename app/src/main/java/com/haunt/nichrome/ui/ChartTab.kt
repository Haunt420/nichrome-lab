package com.haunt.nichrome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haunt.nichrome.physics.OperatingPoint
import com.haunt.nichrome.physics.pointAtTemp
import com.haunt.nichrome.physics.solveForVoltage
import kotlin.math.ceil
import kotlin.math.max

private val OtherLines = listOf(Safe, Color(0xFF8DB8E8), Color(0xFFD7A6D9))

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
    val colors = series.map { if (it.selected) Copper else OtherLines[next++ % OtherLines.size] }
    val curves = sweeps.mapIndexed { i, sweep ->
        Curve(colors[i], sweep.map { xOf(it) to yOf(it) }, series[i].selected)
    }

    val yMax = if (plot == Plot.TEMP) {
        ceil(units.tempValue(cfg.alloy.maxServiceC) / 100.0) * 100.0
    } else {
        val visible = curves.flatMap { c -> c.points.filter { it.first <= xMax }.map { it.second } }
        niceCeil(max(visible.maxOrNull() ?: 1.0, op.watts))
    }
    val lines = if (plot == Plot.TEMP) {
        listOf(
            HLine(units.tempValue(60.0), "burns skin", Amber, strong = false),
            HLine(units.tempValue(230.0), "ignites paper", Ember, strong = false),
            HLine(units.tempValue(cfg.alloy.maxServiceC), "", Ember, strong = true)
        )
    } else {
        emptyList()
    }

    val scrolls = LocalPageScrolls.current
    Column(
        (if (scrolls) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Segmented(Plot.values().toList(), plot, { it.label }, { state.plot = it }, Modifier.fillMaxWidth())
        Segmented(Compare.values().toList(), compare, { it.label }, { state.compare = it }, Modifier.fillMaxWidth())
        Chart(
            curves = curves,
            xMax = xMax,
            yMax = yMax,
            marker = here to yOf(op),
            lines = lines,
            xUnit = if (byAmps) "A" else "V",
            onPick = { x ->
                when (state.drive) {
                    Drive.AMPS -> state.changeAmps(x)
                    Drive.VOLTS -> state.changeVolts(x)
                    // Keep holding a temperature: the one those volts give.
                    Drive.TEMP -> state.changeTarget(solveForVoltage(cfg, x.coerceIn(VOLTS_RANGE)).tempC)
                }
            },
            modifier = Modifier.fillMaxWidth().then(if (scrolls) Modifier.height(260.dp) else Modifier.weight(1f))
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            series.forEachIndexed { i, s -> LegendItem(s.label, colors[i], if (s.selected) 6 else 4) }
            if (plot == Plot.TEMP) LegendItem("max", Ember, 2)
        }
        val input = if (byAmps) "amps" else "volts"
        val hint = when {
            cfg.measuredOhmsPerM != null && (compare == Compare.ALLOY || compare == Compare.GAUGE) ->
                "Other lines use calculated resistance. Tap or drag to set $input."
            compare == Compare.LENGTH && byAmps && plot == Plot.TEMP ->
                "Lines overlap: at fixed amps, length doesn't change heat. See Watts."
            else -> "Tap or drag the chart to set $input."
        }
        Text(hint, style = Type.small, color = Sage)
    }
}

@Composable
private fun LegendItem(label: String, color: Color, weight: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(16.dp, weight.dp).background(color))
        Text(label, style = Type.small, color = Cream, maxLines = 1)
    }
}
