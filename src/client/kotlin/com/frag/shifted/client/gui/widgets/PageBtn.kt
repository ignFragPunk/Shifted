package com.frag.shifted.client.gui.widgets

import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Glow
import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents

class PageBtn(private val label: String, private val primary: Boolean = false, private val onClick: () -> Unit) {
    var x = 0
    var y = 0
    var w = 130
    val h = 18
    private var hoverT = 0f
    private val glow = Glow()

    fun draw(ctx: GuiGraphicsExtractor, font: Font, mouseX: Int, mouseY: Int, dt: Float) {
        val hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h
        hoverT = Fx.approach(hoverT, if (hovered) 1f else 0f, dt, 14f)
        val gx = glow.update(mouseX, hovered, dt)
        ctx.fill(x, y, x + w, y + h, Theme.FIELD)
        if (primary) {
            ctx.fill(x, y, x + w, y + h, 0xFF6A4BA8.toInt())
            Fx.glass(ctx, x, y, x + w, y + h, 50)
        }
        Fx.hover(ctx, x, y, x + w, y + h, hoverT, gx)
        Fx.outline(ctx, x, y, x + w, y + h, Theme.OUTLINE)
        ctx.centeredText(font, label, x + w / 2, y + (h - 8) / 2, if (primary) 0xFFFFFFFF.toInt() else Theme.HINT)
    }

    fun click(mx: Double, my: Double): Boolean {
        if (mx < x || mx >= x + w || my < y || my >= y + h) return false
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.6f))
        onClick()
        return true
    }
}