package com.haunt.nichrome.physics

enum class Level(val label: String) {
    SAFE("SAFE"),
    CAUTION("CAUTION"),
    DANGER("DANGER"),
    CRITICAL("CRITICAL")
}

/** [short] fits on one line of the main screen; [text] is the full warning. */
data class Hazard(val level: Level, val text: String, val short: String = text)

data class SafetyReport(val level: Level, val hazards: List<Hazard>)

fun assess(cfg: WireConfig, op: OperatingPoint, supplyMaxAmps: Double): SafetyReport {
    val hazards = mutableListOf<Hazard>()
    fun add(level: Level, text: String, short: String) {
        hazards += Hazard(level, text, short)
    }

    val t = op.tempC
    when {
        op.melts -> add(Level.CRITICAL, "Past melting point. Wire burns open and can throw molten metal.", "Past melting point: burns open")
        t > cfg.alloy.maxServiceC -> add(Level.CRITICAL, "Over the alloy's max service temperature. Expect rapid failure.", "Over the alloy's max temperature")
        t > cfg.alloy.maxServiceC * 0.85 -> add(Level.DANGER, "Near max service temperature. Short wire life.", "Near max temperature: short life")
    }
    when {
        t >= 525 -> add(Level.DANGER, "Glowing hot. Instant severe burns; ignites paper, wood, fabric, solvents.", "Glowing: severe burns, fire risk")
        t >= 230 -> add(Level.DANGER, "Can ignite paper and other combustibles. Severe burns.", "Can ignite paper. Severe burns")
        t >= 60 -> add(Level.CAUTION, "Burns skin on contact.", "Burns skin on contact")
    }

    when {
        op.volts > 60 -> add(Level.DANGER, "Shock hazard: over 60 V across bare wire.", "Shock hazard: over 60 V")
        op.volts > 30 -> add(Level.CAUTION, "Over 30 V on exposed metal. Don't touch while powered.", "Over 30 V: don't touch while on")
    }

    when {
        op.amps > supplyMaxAmps -> add(
            Level.DANGER,
            "Draws ${amps(op.amps)}; your source tops out at ${amps(supplyMaxAmps)}. It can overheat, sag or vent.",
            "More amps than your source gives"
        )
        op.amps > supplyMaxAmps * 0.8 -> add(Level.CAUTION, "Within 20% of your source's max amps.", "Close to your source's amp limit")
    }
    if (op.ohmsCold < 0.5) add(Level.CAUTION, "Under 0.5 ohm: close to a dead short for batteries.", "Near a dead short for batteries")

    when {
        op.amps > 15 -> add(Level.DANGER, "Over 15 A. Leads, clips and switches need to be rated for it.", "Over 15 A: use rated parts")
        op.amps > 10 -> add(Level.CAUTION, "Over 10 A. Use heavy leads and solid connections.", "Over 10 A: use heavy leads")
    }
    if (op.watts > 150) add(Level.CAUTION, "Over 150 W of heat. Needs a fireproof mount.", "Over 150 W: fireproof mount")

    when (cfg.setup) {
        Setup.COIL -> if (cfg.shape == Shape.ROUND && cfg.coilPitch < 1.15) {
            add(Level.CAUTION, "Turns touching: they can short, dropping resistance and making hot spots.", "Touching coil turns can short")
        }
        Setup.FOAM -> {
            if (t > 300) {
                add(Level.DANGER, "Too hot for foam: burns it and gives off toxic fumes.", "Too hot for foam: toxic fumes")
            } else if (t >= 150) {
                add(Level.CAUTION, "Hot foam gives off fumes. Ventilate.", "Foam fumes: ventilate")
            }
        }
        Setup.INSULATED -> {
            if (t > cfg.insulation.maxC) add(Level.CRITICAL, "Insulation is past its temperature rating.", "Insulation past its rating")
            val outer = op.outerC
            if (outer != null && outer >= 60) add(Level.CAUTION, "Outer surface of insulation will burn skin.", "Insulation surface will burn skin")
        }
        Setup.STRAIGHT -> Unit
    }

    val worst = hazards.maxOfOrNull { it.level } ?: Level.SAFE
    return SafetyReport(worst, hazards.sortedByDescending { it.level })
}

private fun amps(a: Double): String = String.format(java.util.Locale.US, if (a < 1) "%.3f A" else "%.1f A", a)
