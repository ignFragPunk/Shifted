package com.frag.shifted.client.hud

import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor

// a hud with only text
interface TextHud : ShiftedHud {
    // each line as text, color
    fun lines(): List<List<Pair<String, Int>>>

    override fun width() = 12 + lines().maxOf { line -> line.sumOf { Minecraft.getInstance().font.width(it.first) } }
    override fun height() = 7 + 11 * lines().size

    override fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int) {
        val font = Minecraft.getInstance().font
        ctx.fill(x, y, x + width(), y + height(), Theme.hudBg(0xAA))
        for ((i, line) in lines().withIndex()) {
            var tx = x + 6
            for ((str, color) in line) {
                ctx.text(font, str, tx, y + 5 + 11 * i, color)
                tx += font.width(str)
            }
        }
    }
}