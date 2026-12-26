package com.frag.shifted.client.hud

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.StakeAlert
import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor

object StakeHud : ShiftedHud {
    private val mc get() = Minecraft.getInstance()

    // position \\
    private val spot get() = ConfManager.config.bosses.spots.getOrPut("STAKE") { Conf.Spot(0.5f, 0.58f, 3f) }
    private val half get() = width() * scale / 2f / mc.window.guiScaledWidth

    override val name = "Steak now"
    override val showName = false
    override var scale: Float
        get() = spot.scale
        set(v) { spot.scale = v }
    override var posX: Float
        get() = spot.x - half
        set(v) { spot.x = v + half }
    override var posY: Float
        get() = spot.y
        set(v) { spot.y = v }

    override fun enabled() = StakeAlert.showText()

    override fun width() = mc.font.width(name)
    override fun height() = 9

    override fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int) = ctx.text(mc.font, name, x, y, Theme.HUD_ACCENT)
}