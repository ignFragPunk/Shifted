package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.widgets.Segmented
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

class LootPage : Page {
    private val chanceTitle = "Accurate drop chances in chat"

    private val chance = Segmented(listOf("Off", "On"), if (ConfManager.config.loot.dropChance) 1 else 0) { i ->
        ConfManager.config.loot.dropChance = i == 1
    }.apply { w = 100 }

    override fun options() = listOf(chanceTitle)

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, chanceTitle,
            "adds the chance with your magic find to the end of your drop messages", chance.w, chance.h)
        chance.x = row.ctrlX
        chance.y = row.ctrlY
        chance.draw(ctx, font, mouseX, mouseY, dt)
        return row.bottom + 14
    }

    override fun click(mx: Double, my: Double) = chance.click(mx, my)
}