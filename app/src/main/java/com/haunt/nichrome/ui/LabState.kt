package com.haunt.nichrome.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Insulation
import com.haunt.nichrome.physics.M_PER_FT
import com.haunt.nichrome.physics.PowerSource
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig
import com.haunt.nichrome.physics.pointAtTemp

/** Everything the user has chosen. Survives rotation and process death. */
class LabState {
    var tab by mutableStateOf(Tab.POWER)
    var drive by mutableStateOf(Drive.AMPS)
    var amps by mutableDoubleStateOf(2.0)
    var volts by mutableDoubleStateOf(6.0)
    var supplyMax by mutableDoubleStateOf(10.0)
    var sourceName by mutableStateOf("")

    var shape by mutableStateOf(Shape.ROUND)
    var alloy by mutableStateOf(Alloy.NICR80)
    var awg by mutableIntStateOf(24)
    var widthMm by mutableDoubleStateOf(1.0)
    var thicknessMm by mutableDoubleStateOf(0.1)
    var lengthM by mutableDoubleStateOf(M_PER_FT)
    var useMeasured by mutableStateOf(false)
    var measuredOhmsM by mutableDoubleStateOf(11.6)

    var setup by mutableStateOf(Setup.STRAIGHT)
    var coilId by mutableDoubleStateOf(3.2)
    var pitch by mutableDoubleStateOf(2.0)
    var insulation by mutableStateOf(Insulation.CERAMIC_FIBER)
    var insulationMm by mutableDoubleStateOf(10.0)
    var ambientC by mutableDoubleStateOf(20.0)

    var fahrenheit by mutableStateOf(true)
    var imperial by mutableStateOf(true)
    var compare by mutableStateOf(Compare.NONE)
    var plot by mutableStateOf(Plot.TEMP)
    var tableView by mutableStateOf(TableView.OHMS)
    /** Empty means "the group of the picked source". */
    var sourceGroup by mutableStateOf("")
    var showSafety by mutableStateOf(false)

    val units: Units get() = Units(fahrenheit, imperial)

    val config: WireConfig
        get() = WireConfig(
            alloy, awg, lengthM, ambientC, setup, coilId, pitch, insulation, insulationMm,
            shape, widthMm, thicknessMm, if (useMeasured) measuredOhmsM else null
        )

    fun changeVolts(v: Double) {
        volts = v.coerceIn(VOLTS_RANGE)
        drive = Drive.VOLTS
        sourceName = ""
    }

    fun changeAmps(a: Double) {
        amps = a.coerceIn(AMPS_RANGE)
        drive = Drive.AMPS
        sourceName = ""
    }

    fun changeSupplyMax(a: Double) {
        supplyMax = a.coerceIn(SUPPLY_RANGE)
        sourceName = ""
    }

    /** Move whichever of volts or amps is held so the wire lands on [tempC]. */
    fun aimFor(tempC: Double) {
        val need = pointAtTemp(config, tempC)
        if (drive == Drive.AMPS) changeAmps(need.amps) else changeVolts(need.volts)
    }

    fun changeShape(next: Shape) {
        if (next == shape) return
        shape = next
        if (next == Shape.RIBBON && setup == Setup.COIL) setup = Setup.STRAIGHT
        // A reading taken on one shape of wire means nothing for the other.
        useMeasured = false
    }

    fun pickSource(source: PowerSource) {
        sourceName = source.name
        drive = Drive.VOLTS
        volts = source.volts
        supplyMax = source.maxAmps
    }

    companion object {
        val Saver: Saver<LabState, Any> = listSaver(
            save = {
                listOf(
                    it.tab, it.drive, it.amps, it.volts, it.supplyMax, it.sourceName,
                    it.shape, it.alloy, it.awg, it.widthMm, it.thicknessMm, it.lengthM,
                    it.useMeasured, it.measuredOhmsM, it.setup, it.coilId, it.pitch, it.insulation,
                    it.insulationMm, it.ambientC, it.fahrenheit, it.imperial, it.compare, it.plot,
                    it.tableView, it.sourceGroup, it.showSafety
                )
            },
            restore = { v ->
                LabState().apply {
                    tab = v[0] as Tab
                    drive = v[1] as Drive
                    amps = v[2] as Double
                    volts = v[3] as Double
                    supplyMax = v[4] as Double
                    sourceName = v[5] as String
                    shape = v[6] as Shape
                    alloy = v[7] as Alloy
                    awg = v[8] as Int
                    widthMm = v[9] as Double
                    thicknessMm = v[10] as Double
                    lengthM = v[11] as Double
                    useMeasured = v[12] as Boolean
                    measuredOhmsM = v[13] as Double
                    setup = v[14] as Setup
                    coilId = v[15] as Double
                    pitch = v[16] as Double
                    insulation = v[17] as Insulation
                    insulationMm = v[18] as Double
                    ambientC = v[19] as Double
                    fahrenheit = v[20] as Boolean
                    imperial = v[21] as Boolean
                    compare = v[22] as Compare
                    plot = v[23] as Plot
                    tableView = v[24] as TableView
                    sourceGroup = v[25] as String
                    showSafety = v[26] as Boolean
                }
            }
        )
    }
}

@Composable
fun rememberLabState(): LabState = rememberSaveable(saver = LabState.Saver) { LabState() }
