package com.haunt.nichrome.ui

import com.haunt.nichrome.physics.Alloy
import com.haunt.nichrome.physics.Insulation
import com.haunt.nichrome.physics.M_PER_FT
import com.haunt.nichrome.physics.Setup
import com.haunt.nichrome.physics.Shape

/** Everything kept between launches, as plain values so it can be unit tested. */
data class Settings(
    val tab: Tab = Tab.WIRE,
    val drive: Drive = Drive.VOLTS,
    val amps: Double = 2.0,
    val volts: Double = 3.4,
    val targetC: Double = 200.0,
    val supplyMax: Double = 10.0,
    val sourceName: String = "",
    val shape: Shape = Shape.ROUND,
    val alloy: Alloy = Alloy.NICR80,
    val awg: Int = 24,
    val widthMm: Double = 1.0,
    val thicknessMm: Double = 0.1,
    val lengthM: Double = M_PER_FT,
    val useMeasured: Boolean = false,
    val measuredOhmsM: Double = 11.6,
    val setup: Setup = Setup.STRAIGHT,
    val coilId: Double = 3.2,
    val pitch: Double = 2.0,
    val insulation: Insulation = Insulation.CERAMIC_FIBER,
    val insulationMm: Double = 10.0,
    val ambientC: Double = 20.0,
    val fahrenheit: Boolean = true,
    val imperial: Boolean = true,
    val compare: Compare = Compare.NONE,
    val plot: Plot = Plot.TEMP
) {
    fun toMap(): Map<String, String> = mapOf(
        "tab" to tab.name, "drive" to drive.name, "amps" to "$amps", "volts" to "$volts",
        "targetC" to "$targetC", "supplyMax" to "$supplyMax", "sourceName" to sourceName,
        "shape" to shape.name, "alloy" to alloy.name, "awg" to "$awg", "widthMm" to "$widthMm",
        "thicknessMm" to "$thicknessMm", "lengthM" to "$lengthM", "useMeasured" to "$useMeasured",
        "measuredOhmsM" to "$measuredOhmsM", "setup" to setup.name, "coilId" to "$coilId",
        "pitch" to "$pitch", "insulation" to insulation.name, "insulationMm" to "$insulationMm",
        "ambientC" to "$ambientC", "fahrenheit" to "$fahrenheit", "imperial" to "$imperial",
        "compare" to compare.name, "plot" to plot.name
    )

    companion object {
        /** Anything missing or unreadable falls back to its default, and numbers stay in range. */
        fun fromMap(map: Map<String, String>): Settings {
            val d = Settings()
            fun num(key: String, range: ClosedFloatingPointRange<Double>, default: Double): Double =
                map[key]?.toDoubleOrNull()?.takeIf { it.isFinite() }?.coerceIn(range) ?: default
            fun flag(key: String, default: Boolean) = map[key]?.toBooleanStrictOrNull() ?: default
            val shape = pick(map["shape"], d.shape)
            val setup = pick(map["setup"], d.setup)
            return Settings(
                tab = pick(map["tab"], d.tab),
                drive = pick(map["drive"], d.drive),
                amps = num("amps", AMPS_RANGE, d.amps),
                volts = num("volts", VOLTS_RANGE, d.volts),
                targetC = num("targetC", 20.0..1500.0, d.targetC),
                supplyMax = num("supplyMax", SUPPLY_RANGE, d.supplyMax),
                sourceName = map["sourceName"] ?: d.sourceName,
                shape = shape,
                alloy = pick(map["alloy"], d.alloy),
                awg = map["awg"]?.toIntOrNull()?.coerceIn(14, 40) ?: d.awg,
                widthMm = num("widthMm", WIDTH_RANGE, d.widthMm),
                thicknessMm = num("thicknessMm", THICKNESS_RANGE, d.thicknessMm),
                lengthM = num("lengthM", LENGTH_RANGE, d.lengthM),
                useMeasured = flag("useMeasured", d.useMeasured),
                measuredOhmsM = num("measuredOhmsM", MEASURED_RANGE, d.measuredOhmsM),
                // There is no coil data for ribbon.
                setup = if (shape == Shape.RIBBON && setup == Setup.COIL) Setup.STRAIGHT else setup,
                coilId = num("coilId", 1.0..25.0, d.coilId),
                pitch = num("pitch", 1.0..6.0, d.pitch),
                insulation = pick(map["insulation"], d.insulation),
                insulationMm = num("insulationMm", 1.0..50.0, d.insulationMm),
                ambientC = num("ambientC", -20.0..60.0, d.ambientC),
                fahrenheit = flag("fahrenheit", d.fahrenheit),
                imperial = flag("imperial", d.imperial),
                compare = pick(map["compare"], d.compare),
                plot = pick(map["plot"], d.plot)
            )
        }

        private inline fun <reified T : Enum<T>> pick(name: String?, default: T): T =
            enumValues<T>().firstOrNull { it.name == name } ?: default
    }
}
