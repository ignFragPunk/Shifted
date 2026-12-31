package com.frag.shifted.client.hud

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.rift.Effigies
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Time

object EffigyHud : TextHud {
    private const val SOON = 60_000L
    private const val SHOW = 3 * 60_000L // the next one always shows

    private val cfg get() = ConfManager.config.rift

    override val name = "Effigies"
    override var posX: Float
        get() = cfg.effigyX
        set(v) { cfg.effigyX = v }
    override var posY: Float
        get() = cfg.effigyY
        set(v) { cfg.effigyY = v }
    override var scale: Float
        get() = cfg.effigyScale
        set(v) { cfg.effigyScale = v }

    override fun enabled() = cfg.effigies && cfg.effigyHud && Effigies.shown()

    override fun lines(): List<List<Pair<String, Int>>> {
        val now = System.currentTimeMillis()
        val broken = Effigies.all.count { it.broken }
        val times = Effigies.all.mapIndexed { i, e -> i + 1 to e.back - now }.filter { it.second > 0 }.sortedBy { it.second }
        return listOf(listOf("Effigies " to Theme.HUD_HINT, "+${2 * broken}" to if (broken == Effigies.all.size) Theme.READY else Theme.HUD_TEXT)) +
                times.filterIndexed { i, (_, left) -> i == 0 || left < SHOW }.map { (n, left) ->
                    listOf("#$n spawns in " to Theme.HUD_HINT, Time.short(left) to if (left < SOON) Theme.GOLD else Theme.HUD_TEXT)
                }
    }
}