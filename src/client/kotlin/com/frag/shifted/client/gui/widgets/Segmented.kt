package com.frag.shifted.client.gui.widgets

import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Glow
import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents
import kotlin.math.roundToInt

// a row of choices
class Segmented(
    private val options: List<String>,
    var selected: Int,
    private val onChange: (Int) -> Unit,
) {
    var x = 0
    var y = 0
    var w = 180
    val h = 18

    private val hoverT = FloatArray(options.size)
    private val glow = Glow()
    private var pillX = -1f

    fun draw(ctx: GuiGraphicsExtractor, font: Font, mouseX: Int, mouseY: Int, dt: Float) {
        ctx.fill(x, y, x + w, y + h, Theme.FIELD)

        val target = segX(selected).toFloat()
        pillX = if (pillX < 0f) target else Fx.approach(pillX, target, dt, 16f)
        val px = pillX.roundToInt()
        ctx.fill(px, y, px + segW(), y + h, 0xFF6A4BA8.toInt())
        Fx.glass(ctx, px, y, px + segW(), y + h, 50)

        val inside = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h
        val gx = glow.update(mouseX, inside, dt)
        for (i in options.indices) {
            val sx = segX(i)
            val hovered = mouseX >= sx && mouseX < sx + segW() && mouseY >= y && mouseY < y + h
            hoverT[i] = Fx.approach(hoverT[i], if (hovered && i != selected) 1f else 0f, dt, 14f)
            Fx.hover(ctx, sx, y, sx + segW(), y + h, hoverT[i], gx)
            val color = if (i == selected) 0xFFFFFFFF.toInt() else Theme.HINT
            ctx.centeredText(font, options[i], sx + segW() / 2, y + (h - 8) / 2, color)
        }
        Fx.outline(ctx, x, y, x + w, y + h, Theme.OUTLINE)
    }

    fun click(mx: Double, my: Double): Boolean {
        if (mx < x || mx >= x + w || my < y || my >= y + h) return false
        val i = ((mx - x) / segW()).toInt().coerceIn(0, options.size - 1)
        if (i != selected) {
            selected = i
            onChange(i)
            Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.6f))
        }
        return true
    }

    private fun segW() = w / options.size
    private fun segX(i: Int) = x + i * segW()
}
