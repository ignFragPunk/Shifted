package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.visual.ItemRenamer
import com.frag.shifted.client.features.visual.PartyHighlight
import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.gui.pages.Rows.ROW
import com.frag.shifted.client.gui.pages.Rows.sub
import com.frag.shifted.client.gui.widgets.ColorPicker
import com.frag.shifted.client.gui.widgets.PageBtn
import com.frag.shifted.client.gui.widgets.Segmented
import com.frag.shifted.client.gui.widgets.TextField
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent

class VisualPage : Page {
    private val visual get() = ConfManager.config.visual
    private val items get() = ConfManager.config.items

    // toggles \\
    private val nauseaTitle = "Remove nausea"
    private val nausea = Segmented.toggle(visual.noNausea) { visual.noNausea = it }

    private val skillTitle = "Skill level numbers"
    private val skill = Segmented.toggle(visual.skillNums) { visual.skillNums = it }

    private val frontTitle = "Skip front view"
    private val front = Segmented.toggle(visual.skipFront) { visual.skipFront = it }

    private val partyTitle = "Party highlight"
    private val party = Segmented.toggle(visual.partyHighlight) { visual.partyHighlight = it }
    private val partyColor = ColorPicker(visual.partyColor, PartyHighlight.BLUE) { visual.partyColor = it }

    private val stashTitle = "Short stash message"
    private val stash = Segmented.toggle(visual.stashLine) { visual.stashLine = it }
    private val everyTitle = "Remind every"
    private val stashEvery = Segmented(listOf("1m", "10m", "30m"), when (visual.stashEvery) { 10 -> 1; 30 -> 2; else -> 0 }) {
        visual.stashEvery = when (it) { 1 -> 10; 2 -> 30; else -> 1 }
    }.apply { w = 100 }
    private var stashExp = if (visual.stashLine) 1f else 0f

    private val perfTitle = "FPS, TPS and ping Hud"
    private val perf = Segmented.toggle(visual.perfHud) { visual.perfHud = it }

    // item names \\
    private val namesTitle = "Item names"

    private val from = TextField("Name to replace")
    private val to = TextField("Show as")
    private var newColor: Int? = null
    private val color = ColorPicker(null, null) { newColor = it }
    private val add = PageBtn("Add") { rename() }.apply { w = 50 }

    // one row per saved rename
    private class Entry(val key: String, val picker: ColorPicker, val remove: PageBtn)
    private var entries = listOf<Entry>()

    init {
        from.value = held()
        rebuild()
    }

    // page \\
    override fun options() = listOf(nauseaTitle, skillTitle, frontTitle, partyTitle, stashTitle, everyTitle, perfTitle, namesTitle)

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val y = drawToggles(ctx, font, left, right, top, mouseX, mouseY, dt)
        val y2 = drawAddRow(ctx, font, left, right, y, mouseX, mouseY, dt)
        return drawRenames(ctx, font, left, right, y2, mouseX, mouseY, dt)
    }

    private fun drawToggles(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                            mouseX: Int, mouseY: Int, dt: Float): Int {
        val r1 = Rows.option(ctx, font, left, right, top, nauseaTitle, "stops the wobble and warp effect in screen", nausea.w, nausea.h)
        nausea.x = r1.ctrlX
        nausea.y = r1.ctrlY
        nausea.draw(ctx, font, mouseX, mouseY, dt)

        val r2 = Rows.option(ctx, font, left, right, r1.bottom + 14, skillTitle,
            "shows skill level ups as numbers in chat", skill.w, skill.h)
        skill.x = r2.ctrlX
        skill.y = r2.ctrlY
        skill.draw(ctx, font, mouseX, mouseY, dt)

        val r3 = Rows.option(ctx, font, left, right, r2.bottom + 14, frontTitle,
            "f5 only switches between first person and the back view", front.w, front.h)
        front.x = r3.ctrlX
        front.y = r3.ctrlY
        front.draw(ctx, font, mouseX, mouseY, dt)

        val r4 = Rows.option(ctx, font, left, right, r3.bottom + 14, partyTitle,
            "outlines your party members, if you joined the party before opening the game do /pl once", partyColor.w + 4 + party.w, party.h)
        partyColor.x = r4.ctrlX
        partyColor.y = r4.ctrlY
        partyColor.draw(ctx, mouseX, mouseY, dt)
        party.x = r4.ctrlX + partyColor.w + 4
        party.y = r4.ctrlY
        party.draw(ctx, font, mouseX, mouseY, dt)

        val y = drawStash(ctx, font, left, right, r4.bottom + 14, mouseX, mouseY, dt)
        val r5 = Rows.option(ctx, font, left, right, y, perfTitle,
            "shows your correct and current tps, fps and ping", perf.w, perf.h)
        perf.x = r5.ctrlX
        perf.y = r5.ctrlY
        perf.draw(ctx, font, mouseX, mouseY, dt)
        return r5.bottom + 14
    }

    private fun drawStash(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                          mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, stashTitle,
            "hypixel's stash reminder takes 5 lines, this makes it 1 and hides \"didn't fit in your inventory\" messages", stash.w, stash.h)
        stash.x = row.ctrlX
        stash.y = row.ctrlY
        val mainB = row.bottom
        stashExp = Fx.approach(stashExp, if (visual.stashLine) 1f else 0f, dt, 12f)
        val full = 10 + ROW
        val bottom = mainB + (full * stashExp).toInt()

        if (stashExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * stashExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, stashTitle, row)
        stash.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, stashExp)
            sub(ctx, font, left, right, mainB + 10, everyTitle, stashEvery, a, mouseX, mouseY, dt)
            ctx.disableScissor()
        }
        return bottom + 14
    }

    private fun drawAddRow(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                           mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, namesTitle,
            "hold any item on your hand to change its name, " +
                    "type the new name and pick a color", 0, 0)
        var y = row.bottom + 6

        from.x = left
        from.y = y
        from.w = right - left
        from.draw(ctx, mouseX, mouseY, dt)
        y += from.h + 4

        add.x = right - add.w
        add.y = y
        color.x = add.x - 4 - color.w
        color.y = y
        to.x = left
        to.y = y
        to.w = color.x - 4 - left
        to.draw(ctx, mouseX, mouseY, dt)
        color.draw(ctx, mouseX, mouseY, dt)
        add.draw(ctx, font, mouseX, mouseY, dt)
        return y + to.h + 10
    }

    private fun drawRenames(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                            mouseX: Int, mouseY: Int, dt: Float): Int {
        var y = top
        for (e in entries) {
            val shown = items.renames[e.key] ?: continue
            e.remove.x = right - e.remove.w
            e.remove.y = y
            e.picker.x = e.remove.x - 4 - e.picker.w
            e.picker.y = y
            ctx.text(font, e.key, left, y + 5, Theme.HINT, Theme.SHADOW)
            val arrowX = left + font.width(e.key) + 4
            ctx.text(font, "→", arrowX, y + 5, Theme.HINT, Theme.SHADOW)
            ctx.text(font, shown, arrowX + font.width("→") + 4, y + 5,
                items.colors[e.key]?.let { Theme.readable(it) } ?: Theme.TEXT, Theme.SHADOW)
            e.picker.draw(ctx, mouseX, mouseY, dt)
            e.remove.draw(ctx, font, mouseX, mouseY, dt)
            y += 22
        }
        return y + 6
    }

    // input \\
    override fun click(mx: Double, my: Double): Boolean {
        val onField = from.click(mx, my) or to.click(mx, my)
        return onField || nausea.click(mx, my) || skill.click(mx, my) || front.click(mx, my) || party.click(mx, my) || partyColor.click(mx, my) || stash.click(mx, my) || (stashExp > 0.9f && stashEvery.click(mx, my)) || perf.click(mx, my) || color.click(mx, my) || add.click(mx, my) ||
                entries.any { it.picker.click(mx, my) || it.remove.click(mx, my) }
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (to.focused && event.key() == InputConstants.KEY_RETURN) {
            rename()
            return true
        }
        return from.keyPressed(event) || to.keyPressed(event)
    }

    override fun charTyped(event: CharacterEvent) = from.charTyped(event) || to.charTyped(event)

    override fun typing() = from.focused || to.focused

    override fun drag(event: MouseButtonEvent, dx: Double, dy: Double) =
        from.drag(event, dx, dy) || to.drag(event, dx, dy)

    override fun unfocus() {
        from.unfocus()
        to.unfocus()
    }

    // renames \\
    private fun rename() {
        val key = from.value.trim()
        val shown = to.value.trim()
        if (key.length < ConfManager.MIN_RENAME || shown.isEmpty()) return
        items.renames[key] = shown
        newColor?.let { items.colors[key] = it } ?: items.colors.remove(key)
        to.value = ""
        rebuild()
    }

    private fun rebuild() {
        entries = items.renames.keys.map { key ->
            Entry(
                key,
                ColorPicker(items.colors[key], null) { c ->
                    if (c == null) items.colors.remove(key) else items.colors[key] = c
                },
                PageBtn("x") {
                    items.renames.remove(key)
                    items.colors.remove(key)
                    rebuild()
                }.apply { w = 18 },
            )
        }
    }

    private fun held(): String =
        Minecraft.getInstance().player?.mainHandItem?.let { ItemRenamer.base(it) } ?: ""
}
