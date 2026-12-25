package com.frag.shifted.client.hud

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.loot.DropOdds
import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.gui.DropIcons
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Location
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.util.Locale

object DropOddsHud : ShiftedHud {
    private const val ROW = 18
    private const val GAP = 10
    private const val ICON = 18

    private val font get() = Minecraft.getInstance().font
    private val cfg get() = ConfManager.config.loot

    // hud \\
    override val name = "Dry streak"
    override var posX: Float
        get() = cfg.oddsX
        set(v) { cfg.oddsX = v }
    override var posY: Float
        get() = cfg.oddsY
        set(v) { cfg.oddsY = v }
    override var scale: Float
        get() = cfg.oddsScale
        set(v) { cfg.oddsScale = v }

    override fun enabled() = cfg.odds && Location.onHypixel() && BossRate.showHud() && picked().isNotEmpty()

    private fun picked() = DropOdds.drops().filter { it.id in cfg.picks }

    // none ? show an example while you move the hud
    private fun shown() = picked().ifEmpty { DropOdds.all.take(2) }

    // titles, then one line per item
    private fun table() = listOf(listOf(DropOdds.mf?.let { "+${it.toInt()} magic find" } ?: "no magic find yet", "kills", "dry")) +
            shown().map {
                val s = ConfManager.account.dry[it.id]
                listOf(it.name, "${s?.kills ?: 0}", "%.0f%%".format(Locale.ROOT, (s?.dry ?: 0.0) * 100))
            }

    private fun cols(rows: List<List<String>>) = rows[0].indices.map { c -> rows.maxOf { font.width(it[c]) } }

    override fun width() = cols(table()).let { it.sum() + GAP * (it.size - 1) } + ICON + 10
    override fun height() = 16 + ROW * shown().size

    override fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int) {
        val rows = table()
        val cols = cols(rows)
        ctx.fill(x, y, x + width(), y + height(), Theme.hudBg(0xAA))
        shown().forEachIndexed { i, d -> ctx.item(DropIcons.of(d.id), x + 4, y + 15 + ROW * i) }
        rows.forEachIndexed { i, row ->
            val ty = if (i == 0) y + 4 else y + 1 + ROW * i
            ctx.text(font, row[0], if (i == 0) x + 5 else x + 5 + ICON, ty, if (i == 0) Theme.HUD_ACCENT else Theme.OPAQUE or shown()[i - 1].rgb)
            var end = x + 5 + ICON + cols[0]
            for (c in 1 until row.size) {
                end += GAP + cols[c]
                ctx.text(font, row[c], end - font.width(row[c]), ty, if (i > 0 && c == 2) Theme.HUD_TEXT else Theme.HUD_HINT)
            }
        }
    }
}