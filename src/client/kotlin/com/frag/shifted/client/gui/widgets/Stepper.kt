package com.frag.shifted.client.gui.widgets

import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Glow
import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents

// [-] 30 min [+]
class Stepper(
    var value: Int,
    private val min: Int,
    private val max: Int,
    private val step: Int,
    private val suffix: String,
    private val onChange: (Int) -> Unit,
) {
    var x = 0
    var y = 0
    var w = 110
    var h = 18

    private val btn = 18
    private val hoverT = FloatArray(2) // 0 = minus, 1 = plus
    private val glow = Glow()

    fun draw(ctx: GuiGraphicsExtractor, font: Font, mouseX: Int, mouseY: Int, dt: Float) {
        ctx.fill(x, y, x + w, y + h, Theme.FIELD)
        val inside = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h
        val gx = glow.update(mouseX, inside, dt)
        for (b in 0..1) {
            val bx = btnX(b)
            val hovered = enabled(b) && mouseX >= bx && mouseX < bx + btn && mouseY >= y && mouseY < y + h
            hoverT[b] = Fx.approach(hoverT[b], if (hovered) 1f else 0f, dt, 14f)
            ctx.fill(bx, y, bx + btn, y + h, 0xFF2E3248.toInt())
            Fx.hover(ctx, bx, y, bx + btn, y + h, hoverT[b], gx)
            val c = if (enabled(b)) Theme.ACCENT else 0xFF4A4E60.toInt()
            ctx.centeredText(font, if (b == 0) "-" else "+", bx + btn / 2, y + (h - 8) / 2, c)
        }
        ctx.centeredText(font, "$value$suffix", x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF.toInt())
        Fx.outline(ctx, x, y, x + w, y + h, Theme.OUTLINE)
    }

    fun click(mx: Double, my: Double): Boolean {
        if (my < y || my >= y + h || mx < x || mx >= x + w) return false
        for (b in 0..1) {
            val bx = btnX(b)
            if (mx >= bx && mx < bx + btn && enabled(b)) {
                val dir = if (b == 0) -1 else 1
                value = ((value / step + dir) * step).coerceIn(min, max)
                onChange(value)
                Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.6f))
            }
        }
        return true
    }

    private fun btnX(b: Int) = if (b == 0) x else x + w - btn
    private fun enabled(b: Int) = if (b == 0) value > min else value < max
}
