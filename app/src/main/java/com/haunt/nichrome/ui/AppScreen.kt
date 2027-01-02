package com.haunt.nichrome.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate

/** True on very short screens, where the whole page scrolls and tabs must not scroll on their own. */
val LocalPageScrolls = compositionLocalOf { false }

/** A tab's body. It fills the space under the readouts and scrolls only if it doesn't fit. */
@Composable
fun TabColumn(spacing: Dp, content: @Composable ColumnScope.() -> Unit) {
    val arrangement = Arrangement.spacedBy(spacing)
    val padding = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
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

/**
 * One fixed screen: the result on top, the active tab in the middle, tabs at the bottom.
 * Only the tab's own body scrolls, and only when it doesn't fit.
 */
@Composable
fun AppScreen(state: LabState = rememberLabState()) {
    val context = LocalContext.current
    LaunchedEffect(state) {
        val prefs = settingsPrefs(context)
        // Save as things change, but not on every frame of a drag.
        snapshotFlow { state.snapshot() }.conflate().collect {
            prefs.write(it)
            delay(300)
        }
    }

    val cfg = state.config
    val reading = remember(cfg, state.drive, state.amps, state.volts, state.targetC, state.supplyMax) {
        computeReading(cfg, state.drive, state.amps, state.volts, state.targetC, state.supplyMax)
    }
    val openNotes = { state.sheet = Sheet.SAFETY }

    BackHandler(enabled = state.tab != Tab.WIRE) { state.tab = Tab.WIRE }
    BackHandler(enabled = state.sheet != Sheet.NONE) { state.sheet = Sheet.NONE }

    Box(Modifier.fillMaxSize().background(Pine)) {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            ) {
                val room = maxHeight
                val pageScrolls = room < 500.dp
                // A tighter result panel on small screens, and on the two busiest tab layouts.
                val dense = room < 700.dp ||
                    (state.tab == Tab.WIRE && cfg.shape == Shape.RIBBON) ||
                    (state.tab == Tab.MOUNT && (cfg.setup == Setup.COIL || cfg.setup == Setup.INSULATED))
                CompositionLocalProvider(LocalPageScrolls provides pageScrolls) {
                    val column = Modifier.widthIn(max = 600.dp).fillMaxSize()
                    val page = if (pageScrolls) column.verticalScroll(rememberScrollState()) else column
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Column(page) {
                            AppBar(wireSummary(cfg, state.units)) { state.tab = Tab.WIRE }
                            if (state.tab == Tab.CHART) {
                                CompactResult(reading, state.units, openNotes)
                            } else {
                                ResultPanel(reading, state.units, dense, openNotes)
                            }
                            ReadoutStrip(reading.op)

                            val body = if (pageScrolls) Modifier.fillMaxWidth() else Modifier.weight(1f).fillMaxWidth()
                            Box(body) {
                                when (state.tab) {
                                    Tab.WIRE -> WireTab(state, reading)
                                    Tab.MOUNT -> MountTab(state, reading)
                                    Tab.POWER -> PowerTab(state, reading)
                                    Tab.CHART -> ChartTab(state, reading)
                                }
                            }
                        }
                    }
                }
            }
            TabBar(state.tab) { state.tab = it }
        }
        val close = { state.sheet = Sheet.NONE }
        when (state.sheet) {
            Sheet.NONE -> Unit
            Sheet.SIZES -> SizesSheet(state, cfg, close)
            Sheet.SOURCES -> SourcesSheet(state, cfg, close)
            Sheet.SAFETY -> SafetySheet(reading, state.units, close)
        }
    }
}
