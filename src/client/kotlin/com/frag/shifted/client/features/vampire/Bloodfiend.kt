package com.frag.shifted.client.features.vampire

// every Bloodfiend mechanic
object Bloodfiend {
    class Mechanic(val key: String, val label: String, val color: Int, val x: Float, val y: Float, val scale: Float = 1f)

    val MECHANICS = listOf(
        Mechanic("CLOTTING", "Clotting", 0xFF9955, 0.50f, 0.30f),
        Mechanic("IMPEL", "Impel", 0xFFFF55, 0.41f, 0.30f),
        Mechanic("SPECTRAL", "Spectral", 0x55FFFF, 0.59f, 0.30f),
        Mechanic("MANIA", "Mania", 0xC77DFF, 0.50f, 0.34f, 1.25f),
        Mechanic("ICHOR", "Ichor", 0xFF0000, 0.50f, 0.38f, 1.5f),
        Mechanic("TWINCLAWS", "Twinclaws", 0xFF5555, 0.50f, 0.42f, 1.5f),
        Mechanic("STONEWRATH", "Stonewrath", 0xAAAAAA, 0.50f, 0.46f, 1.5f),
        Mechanic("KILLER SPRING", "Killer Spring", 0xFFAA00, 0.50f, 0.50f, 1.5f),
        Mechanic("CLOTGOYLES", "Clotgoyles", 0xFF7733, 0.50f, 0.54f, 1.25f),
    )
}