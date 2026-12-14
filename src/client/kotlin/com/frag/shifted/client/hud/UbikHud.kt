package com.frag.shifted.client.hud

import com.frag.shifted.Shifted
import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.rift.UbikReminder
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Time
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import kotlin.math.sin

object UbikHud : ShiftedHud {
    private val ICON = Shifted.id("textures/gui/icons/ubik.png")

    private val font get() = Minecraft.getInstance().font
    private val cfg get() = ConfManager.config.ubik

    override val name = "Ubik timer"
    override var posX: Float
        get() = cfg.hudX
        set(v) { cfg.hudX = v }
    override var posY: Float
        get() = cfg.hudY
        set(v) { cfg.hudY = v }
    override var scale: Float
        get() = cfg.hudScale
        set(v) { cfg.hudScale = v }

    override fun enabled() = cfg.hud && cfg.mode != Conf.UbikMode.OFF && Location.onHypixel()

    override fun width() = 22 + font.width(text()) + 6
    override fun height() = 18

    private fun text(): String = when (val left = UbikReminder.timeLeftMs()) {
        null -> "play once"
        0L -> "READY"
        else -> Time.short(left)
    }

    override fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int) {
        val ready = UbikReminder.timeLeftMs() == 0L
        ctx.fill(x, y, x + width(), y + height(), Theme.hudBg(0xAA))
        if (ready) {
            val pulse = (0.6f + 0.4f * sin(System.currentTimeMillis() / 300.0)).toFloat()
            ctx.fill(x, y, x + 2, y + height(), ((255 * pulse).toInt() shl 24) or Theme.READY_RGB)
        }
        ctx.blit(RenderPipelines.GUI_TEXTURED, ICON, x + 4, y + 1, 0f, 0f, 16, 16, 16, 16, 0xFFFFFFFF.toInt())
        ctx.text(font, text(), x + 22, y + 5, if (ready) Theme.READY else Theme.HUD_TEXT)
    }
}
