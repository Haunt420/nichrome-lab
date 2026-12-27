package com.haunt.nichrome.physics

/** Where a current limit comes from. */
enum class Basis(val label: String) {
    DATASHEET("datasheet"),
    STANDARD("USB spec"),
    ROUGH("rule of thumb"),
    LABEL("typical label")
}

data class PowerSource(
    val group: String,
    val name: String,
    /** Nominal volts; batteries sag below this under load. */
    val volts: Double,
    val maxAmps: Double,
    val basis: Basis,
    val note: String = ""
)

private const val COIN = "Coin and primary cells"
private const val NIMH = "NiMH rechargeable"
private const val LITHIUM = "Li-ion / LiPo"
private const val BIG = "Lead-acid and LiFePO4"
private const val USB = "USB"
private const val MAINS = "Adapters and supplies"

val POWER_SOURCES: List<PowerSource> = listOf(
    PowerSource(COIN, "CR2032 coin cell", 3.0, 0.004, Basis.DATASHEET),
    PowerSource(COIN, "9 V alkaline", 9.0, 0.5, Basis.ROUGH),
    PowerSource(COIN, "AAA alkaline", 1.5, 0.5, Basis.ROUGH),
    PowerSource(COIN, "AA alkaline", 1.5, 1.0, Basis.ROUGH),
    PowerSource(COIN, "C alkaline", 1.5, 1.5, Basis.ROUGH),
    PowerSource(COIN, "D alkaline", 1.5, 2.0, Basis.ROUGH),
    PowerSource(COIN, "AA lithium (L91)", 1.5, 2.5, Basis.DATASHEET),
    PowerSource(COIN, "CR123A lithium", 3.0, 1.5, Basis.ROUGH),

    PowerSource(NIMH, "AAA NiMH", 1.2, 1.0, Basis.ROUGH),
    PowerSource(NIMH, "AA NiMH", 1.2, 2.0, Basis.ROUGH),

    PowerSource(LITHIUM, "Unknown or salvaged cell", 3.7, 2.0, Basis.ROUGH, "Assume the worst"),
    PowerSource(LITHIUM, "18650 Samsung 35E", 3.6, 8.0, Basis.DATASHEET),
    PowerSource(LITHIUM, "18650 Samsung 30Q", 3.6, 15.0, Basis.DATASHEET),
    PowerSource(LITHIUM, "18650 Samsung 25R", 3.6, 20.0, Basis.DATASHEET),
    PowerSource(LITHIUM, "18650 Molicel P28A", 3.6, 25.0, Basis.ROUGH, "Sheet says 35 A, runs hot there"),
    PowerSource(LITHIUM, "21700 Molicel P42A", 3.6, 30.0, Basis.ROUGH, "Sheet says 45 A, runs hot there"),
    PowerSource(LITHIUM, "3S LiPo 2200 mAh 25C", 11.1, 55.0, Basis.LABEL, "mAh/1000 x C; often optimistic"),

    PowerSource(BIG, "12 V 7 Ah sealed lead-acid", 12.6, 21.0, Basis.DATASHEET, "105 A for 5 s"),
    PowerSource(BIG, "12 V LiFePO4 100 Ah", 12.8, 100.0, Basis.DATASHEET, "BMS limit varies"),
    PowerSource(BIG, "Car battery", 12.6, 500.0, Basis.ROUGH, "Fuse it. Can melt tools"),

    PowerSource(USB, "USB 2.0 port", 5.0, 0.5, Basis.STANDARD),
    PowerSource(USB, "USB 3.0 port", 5.0, 0.9, Basis.STANDARD),
    PowerSource(USB, "USB BC 1.2 charger", 5.0, 1.5, Basis.STANDARD),
    PowerSource(USB, "USB-C 5 V", 5.0, 3.0, Basis.STANDARD),
    PowerSource(USB, "USB-C PD 20 V", 20.0, 5.0, Basis.STANDARD, "Needs PD trigger and 5 A cable"),

    PowerSource(MAINS, "12 V 2 A wall adapter", 12.0, 2.0, Basis.LABEL),
    PowerSource(MAINS, "12 V 5 A brick", 12.0, 5.0, Basis.LABEL),
    PowerSource(MAINS, "19 V laptop charger", 19.0, 4.7, Basis.LABEL),
    PowerSource(MAINS, "PC (ATX) 12 V rail", 12.0, 20.0, Basis.LABEL, "Read the PSU sticker")
)
