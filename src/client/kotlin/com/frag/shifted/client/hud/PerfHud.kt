package com.frag.shifted.client.hud

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.visual.Perf
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Location
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.util.Locale

object PerfHud : ShiftedHud {
    private val font get() = Minecraft.getInstance().font
    private val cfg get() = ConfManager.config.visual

    override val name = "FPS, TPS and ping"
    override var posX: Float
        get() = cfg.perfX
        set(v) { cfg.perfX = v }
    override var posY: Float
        get() = cfg.perfY
        set(v) { cfg.perfY = v }
    override var scale: Float
        get() = cfg.perfScale
        set(v) { cfg.perfScale = v }

    override fun enabled() = cfg.perfHud && Location.onHypixel()

    override fun width() = 6 + parts().sumOf { font.width(it.first) } + 6
    override fun height() = 18

    // each part as text, color
    private fun parts() = listOf(
        "${Minecraft.getInstance().fps}" to Theme.HUD_TEXT, " fps  " to Theme.HUD_HINT,
        (Perf.tps?.let { "%.1f".format(Locale.ROOT, it) } ?: "--") to tpsColor(), " tps  " to Theme.HUD_HINT,
        "${Perf.ping ?: "--"}" to pingColor(), " ms" to Theme.HUD_HINT,
    )

    private fun tpsColor(): Int {
        val tps = Perf.tps ?: return Theme.HUD_TEXT
        return when {
            tps < 15 -> Theme.DANGER
            tps < 19 -> Theme.GOLD
            else -> Theme.READY
        }
    }

    private fun pingColor(): Int {
        val ping = Perf.ping ?: return Theme.HUD_TEXT
        return when {
            ping >= 400 -> Theme.DANGER
            ping >= 250 -> Theme.GOLD
            else -> Theme.READY
        }
    }

    override fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int) {
        ctx.fill(x, y, x + width(), y + height(), Theme.hudBg(0xAA))
        var tx = x + 6
        for ((str, color) in parts()) {
            ctx.text(font, str, tx, y + 5, color)
            tx += font.width(str)
        }
    }
}