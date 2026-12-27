package com.haunt.nichrome.physics

enum class Level(val label: String) {
    SAFE("SAFE"),
    CAUTION("CAUTION"),
    DANGER("DANGER"),
    CRITICAL("CRITICAL")
}

data class Hazard(val level: Level, val text: String)

data class SafetyReport(val level: Level, val hazards: List<Hazard>)

fun assess(cfg: WireConfig, op: OperatingPoint, supplyMaxAmps: Double): SafetyReport {
    val hazards = mutableListOf<Hazard>()
    fun add(level: Level, text: String) {
        hazards += Hazard(level, text)
    }

    val t = op.tempC
    when {
        op.melts -> add(Level.CRITICAL, "Past melting point. Wire burns open and can throw molten metal.")
        t > cfg.alloy.maxServiceC -> add(Level.CRITICAL, "Over the alloy's max service temperature. Expect rapid failure.")
        t > cfg.alloy.maxServiceC * 0.85 -> add(Level.DANGER, "Near max service temperature. Short wire life.")
    }
    when {
        t >= 525 -> add(Level.DANGER, "Glowing hot. Instant severe burns; ignites paper, wood, fabric, solvents.")
        t >= 230 -> add(Level.DANGER, "Can ignite paper and other combustibles. Severe burns.")
        t >= 60 -> add(Level.CAUTION, "Burns skin on contact.")
    }

    when {
        op.volts > 60 -> add(Level.DANGER, "Shock hazard: over 60 V across bare wire.")
        op.volts > 30 -> add(Level.CAUTION, "Over 30 V on exposed metal. Don't touch while powered.")
    }

    when {
        op.amps > supplyMaxAmps -> add(
            Level.DANGER,
            "Draws ${amps(op.amps)}; your source tops out at ${amps(supplyMaxAmps)}. It can overheat, sag or vent."
        )
        op.amps > supplyMaxAmps * 0.8 -> add(Level.CAUTION, "Within 20% of your source's max amps.")
    }
    if (op.ohmsCold < 0.5) add(Level.CAUTION, "Under 0.5 ohm: close to a dead short for batteries.")

    when {
        op.amps > 15 -> add(Level.DANGER, "Over 15 A. Leads, clips and switches need to be rated for it.")
        op.amps > 10 -> add(Level.CAUTION, "Over 10 A. Use heavy leads and solid connections.")
    }
    if (op.watts > 150) add(Level.CAUTION, "Over 150 W of heat. Needs a fireproof mount.")

    when (cfg.setup) {
        Setup.COIL -> if (cfg.shape == Shape.ROUND && cfg.coilPitch < 1.15) {
            add(Level.CAUTION, "Turns touching: they can short, dropping resistance and making hot spots.")
        }
        Setup.FOAM -> {
            if (t > 300) {
                add(Level.DANGER, "Too hot for foam: burns it and gives off toxic fumes.")
            } else if (t >= 150) {
                add(Level.CAUTION, "Hot foam gives off fumes. Ventilate.")
            }
        }
        Setup.INSULATED -> {
            if (t > cfg.insulation.maxC) add(Level.CRITICAL, "Insulation is past its temperature rating.")
            val outer = op.outerC
            if (outer != null && outer >= 60) add(Level.CAUTION, "Outer surface of insulation will burn skin.")
        }
        Setup.STRAIGHT -> Unit
    }

    val worst = hazards.maxOfOrNull { it.level } ?: Level.SAFE
    return SafetyReport(worst, hazards.sortedByDescending { it.level })
}

private fun amps(a: Double): String = String.format(java.util.Locale.US, if (a < 1) "%.3f A" else "%.1f A", a)
