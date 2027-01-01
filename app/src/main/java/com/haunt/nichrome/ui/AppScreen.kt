package com.haunt.nichrome.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One fixed screen: heat and safety on top, the active tab in the middle, tabs at the bottom.
 * Only the tab's own body scrolls, and only when it doesn't fit.
 */
@Composable
fun AppScreen(state: LabState = rememberLabState()) {
    val cfg = state.config
    val reading = remember(cfg, state.drive, state.amps, state.volts, state.supplyMax) {
        computeReading(cfg, state.drive, state.amps, state.volts, state.supplyMax)
    }

    BackHandler(enabled = state.tab != Tab.POWER) { state.tab = Tab.POWER }
    BackHandler(enabled = state.showSafety) { state.showSafety = false }

    Box(Modifier.fillMaxSize().background(Ink)) {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            ) {
                val room = maxHeight
                val pageScrolls = room < 520.dp
                // The coil stage gives up height first on smaller screens.
                // On a screen too short for everything (landscape), the readouts matter more than the art.
                val stage = if (pageScrolls) 0.dp else (room - 610.dp).coerceIn(56.dp, 112.dp)
                val short = room < 660.dp
                CompositionLocalProvider(LocalPageScrolls provides pageScrolls) {
                    val column = Modifier.widthIn(max = 600.dp).fillMaxSize()
                    val page = if (pageScrolls) column.verticalScroll(rememberScrollState()) else column
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Column(page) { Page(state, reading, stage, short) }
                    }
                }
            }
            TabBar(state.tab) { state.tab = it }
        }
        if (state.showSafety) SafetySheet(reading, state.units) { state.showSafety = false }
    }
}

@Composable
private fun ColumnScope.Page(state: LabState, reading: Reading, stage: Dp, short: Boolean) {
    val units = state.units
    val openSafety = { state.showSafety = true }
    val compact = state.tab == Tab.CHART || state.tab == Tab.TABLES

    Header(units, onTemp = { state.fahrenheit = !state.fahrenheit }, onLength = { state.imperial = !state.imperial })
    if (compact) {
        CompactTemp(reading, units, openSafety)
    } else {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
            if (stage > 0.dp) CoilStage(reading.cfg, reading.op, Modifier.fillMaxWidth().height(stage))
            TempRow(reading, units, short, openSafety)
            Box(Modifier.padding(top = 4.dp)) { HazardBar(reading.report, openSafety) }
        }
    }
    ReadoutStrip(reading.op)

    val body = if (LocalPageScrolls.current) Modifier.fillMaxWidth() else Modifier.weight(1f).fillMaxWidth()
    // Each tab keeps its own scroll position and dialog state.
    Box(body) {
        when (state.tab) {
            Tab.POWER -> PowerTab(state, reading)
            Tab.WIRE -> WireTab(state, reading)
            Tab.SETUP -> SetupTab(state, reading)
            Tab.CHART -> ChartTab(state, reading)
            Tab.TABLES -> TablesTab(state, reading)
        }
    }
}
