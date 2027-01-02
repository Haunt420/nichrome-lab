package com.haunt.nichrome.ui

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.haunt.nichrome.physics.OperatingPoint
import com.haunt.nichrome.physics.PowerSource
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape
import com.haunt.nichrome.physics.WireConfig

/** Everything the user has chosen. Survives rotation, process death and closing the app. */
class LabState(settings: Settings = Settings()) {
    var tab by mutableStateOf(settings.tab)
    var drive by mutableStateOf(settings.drive)
    var amps by mutableDoubleStateOf(settings.amps)
    var volts by mutableDoubleStateOf(settings.volts)
    var targetC by mutableDoubleStateOf(settings.targetC)
    var supplyMax by mutableDoubleStateOf(settings.supplyMax)
    var sourceName by mutableStateOf(settings.sourceName)

    var shape by mutableStateOf(settings.shape)
    var alloy by mutableStateOf(settings.alloy)
    var awg by mutableIntStateOf(settings.awg)
    var widthMm by mutableDoubleStateOf(settings.widthMm)
    var thicknessMm by mutableDoubleStateOf(settings.thicknessMm)
    var lengthM by mutableDoubleStateOf(settings.lengthM)
    var useMeasured by mutableStateOf(settings.useMeasured)
    var measuredOhmsM by mutableDoubleStateOf(settings.measuredOhmsM)

    var setup by mutableStateOf(settings.setup)
    var coilId by mutableDoubleStateOf(settings.coilId)
    var pitch by mutableDoubleStateOf(settings.pitch)
    var insulation by mutableStateOf(settings.insulation)
    var insulationMm by mutableDoubleStateOf(settings.insulationMm)
    var ambientC by mutableDoubleStateOf(settings.ambientC)

    var fahrenheit by mutableStateOf(settings.fahrenheit)
    var imperial by mutableStateOf(settings.imperial)
    var compare by mutableStateOf(settings.compare)
    var plot by mutableStateOf(settings.plot)

    // Not kept between launches.
    var sheet by mutableStateOf(Sheet.NONE)
    /** Empty means "the group of the picked source". */
    var sourceGroup by mutableStateOf("")

    val units: Units get() = Units(fahrenheit, imperial)

    val config: WireConfig
        get() = WireConfig(
            alloy, awg, lengthM, ambientC, setup, coilId, pitch, insulation, insulationMm,
            shape, widthMm, thicknessMm, if (useMeasured) measuredOhmsM else null
        )

    fun snapshot() = Settings(
        tab, drive, amps, volts, targetC, supplyMax, sourceName, shape, alloy, awg, widthMm,
        thicknessMm, lengthM, useMeasured, measuredOhmsM, setup, coilId, pitch, insulation,
        insulationMm, ambientC, fahrenheit, imperial, compare, plot
    )

    fun changeVolts(v: Double) {
        volts = v.coerceIn(VOLTS_RANGE)
        drive = Drive.VOLTS
    }

    fun changeAmps(a: Double) {
        amps = a.coerceIn(AMPS_RANGE)
        drive = Drive.AMPS
    }

    fun changeTarget(tempC: Double) {
        targetC = tempC.coerceIn(targetRange(config))
        drive = Drive.TEMP
    }

    /** Switch what is being set, starting from where the wire is now so nothing jumps. */
    fun changeDrive(next: Drive, now: OperatingPoint, sourceVolts: Double?) {
        if (next == drive) return
        when (next) {
            Drive.VOLTS -> volts = now.volts.coerceIn(VOLTS_RANGE)
            Drive.AMPS -> amps = now.amps.coerceIn(AMPS_RANGE)
            Drive.TEMP -> {
                targetC = now.tempC.coerceIn(targetRange(config))
                // The volts the length suggestion is worked out for.
                volts = (sourceVolts ?: now.volts).coerceIn(VOLTS_RANGE)
            }
        }
        drive = next
    }

    fun changeSupplyMax(a: Double) {
        supplyMax = a.coerceIn(SUPPLY_RANGE)
        sourceName = ""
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
        if (drive == Drive.AMPS) drive = Drive.VOLTS
        volts = source.volts
        supplyMax = source.maxAmps
    }

    /** Back to the starting values, keeping the units and the tab you are on. */
    fun reset() {
        val d = Settings()
        drive = d.drive
        amps = d.amps
        volts = d.volts
        targetC = d.targetC
        supplyMax = d.supplyMax
        sourceName = d.sourceName
        shape = d.shape
        alloy = d.alloy
        awg = d.awg
        widthMm = d.widthMm
        thicknessMm = d.thicknessMm
        lengthM = d.lengthM
        useMeasured = d.useMeasured
        measuredOhmsM = d.measuredOhmsM
        setup = d.setup
        coilId = d.coilId
        pitch = d.pitch
        insulation = d.insulation
        insulationMm = d.insulationMm
        ambientC = d.ambientC
        compare = d.compare
        plot = d.plot
        sourceGroup = ""
    }

    companion object {
        /** For rotation and process death: the settings plus what is open right now. */
        val Saver: Saver<LabState, Any> = Saver(
            save = { HashMap(it.snapshot().toMap() + ("sheet" to it.sheet.name) + ("sourceGroup" to it.sourceGroup)) },
            restore = { saved ->
                @Suppress("UNCHECKED_CAST")
                val map = saved as Map<String, String>
                LabState(Settings.fromMap(map)).apply {
                    sheet = Sheet.values().firstOrNull { it.name == map["sheet"] } ?: Sheet.NONE
                    sourceGroup = map["sourceGroup"].orEmpty()
                }
            }
        )
    }
}

private const val PREFS = "nichrome"

fun settingsPrefs(context: Context): SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

private fun SharedPreferences.readSettings(): Settings =
    Settings.fromMap(all.mapNotNull { (key, value) -> (value as? String)?.let { key to it } }.toMap())

fun SharedPreferences.write(settings: Settings) {
    val editor = edit()
    settings.toMap().forEach { (key, value) -> editor.putString(key, value) }
    editor.apply()
}

@Composable
fun rememberLabState(): LabState {
    val context = LocalContext.current
    val prefs = remember { settingsPrefs(context) }
    return rememberSaveable(saver = LabState.Saver) { LabState(prefs.readSettings()) }
}
