package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.loot.DropOdds
import com.frag.shifted.client.gui.DropIcons
import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.gui.pages.Rows.ROW
import com.frag.shifted.client.gui.widgets.PageBtn
import com.frag.shifted.client.gui.widgets.Segmented
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

class LootPage : Page {
    private val loot get() = ConfManager.config.loot

    private val chanceTitle = "Accurate drop chances in chat"
    private val chance = Segmented.toggle(loot.dropChance) { loot.dropChance = it }

    // drop chances hud \\
    private val oddsTitle = "Dry streak Hud"
    private val odds = Segmented.toggle(loot.odds) { loot.odds = it }
    private var exp = if (loot.odds) 1f else 0f
    private var picking = false
    private val add = PageBtn("Add item", true) { picking = true }.apply { w = 100 }
    private val cancel = PageBtn("Cancel") { picking = false }.apply { w = 100 }
    private val btn get() = if (picking) cancel else add
    private var listTop = 0

    // picking ? what you can add : what you added
    private fun list() = DropOdds.all.filter { (it.id in loot.picks) != picking }

    override fun options() = listOf(chanceTitle, oddsTitle)

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, chanceTitle,
            "adds the chance with your magic find to the end of your drop messages", chance.w, chance.h)
        chance.x = row.ctrlX
        chance.y = row.ctrlY
        chance.draw(ctx, font, mouseX, mouseY, dt)
        return drawOdds(ctx, font, left, right, row.bottom + 14, mouseX, mouseY, dt)
    }

    private fun drawOdds(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                         mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, oddsTitle,
            "how dry you are on the drops you add, " +
                    "rng meter isn't counted", odds.w, odds.h)
        odds.x = row.ctrlX
        odds.y = row.ctrlY
        val mainB = row.bottom
        val list = list()
        exp = Fx.approach(exp, if (loot.odds) 1f else 0f, dt, 12f)
        val full = 10 + ROW * (list.size + 1)
        val bottom = mainB + (full * exp).toInt()

        if (exp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * exp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, oddsTitle, row)
        odds.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, exp)
            ctx.fill(left + 2, mainB + 18, left + 12, mainB + 20, a or Theme.ACCENT_RGB)
            ctx.text(font, if (picking) "Select item" else "Your items", left + 16, mainB + 15, a or Theme.TEXT_RGB, Theme.SHADOW)
            btn.x = right - btn.w
            btn.y = mainB + 10
            btn.draw(ctx, font, mouseX, mouseY, dt)
            listTop = mainB + 10 + ROW
            var y = listTop
            for (d in list) {
                val hot = mouseX in left..right && mouseY in y until y + ROW
                if (hot) ctx.fill(left + 14, y, right, y + ROW - 2, (0x18 shl 24) or Theme.INK_RGB)
                ctx.fill(left + 2, y + 8, left + 12, y + 10, a or Theme.ACCENT_RGB)
                ctx.item(DropIcons.of(d.id), left + 16, y + 1)
                ctx.text(font, d.name, left + 36, y + 5, a or (Theme.readable(d.rgb) and 0xFFFFFF), Theme.SHADOW)
                ctx.text(font, if (picking) "+" else "x", right - 12, y + 5, a or if (hot) Theme.TEXT_RGB else Theme.HINT_RGB, Theme.SHADOW)
                y += ROW
            }
            ctx.disableScissor()
        }
        return bottom + 14
    }

    override fun click(mx: Double, my: Double) = chance.click(mx, my) || odds.click(mx, my) ||
            (exp > 0.9f && (btn.click(mx, my) || pick(my)))

    private fun pick(my: Double): Boolean {
        if (my < listTop) return false
        val d = list().getOrNull(((my - listTop) / ROW).toInt()) ?: return false
        if (picking) loot.picks += d.id else loot.picks -= d.id
        picking = false
        Fx.click()
        return true
    }

    override fun unfocus() {
        picking = false
    }
}