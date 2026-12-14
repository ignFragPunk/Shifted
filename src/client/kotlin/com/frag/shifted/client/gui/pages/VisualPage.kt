package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.visual.ItemRenamer
import com.frag.shifted.client.gui.Theme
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

// nausea remover, skill level numbers, and item renames
class VisualPage : Page {
    private val visual get() = ConfManager.config.visual
    private val items get() = ConfManager.config.items

    // toggles \\
    private val nauseaTitle = "Remove nausea"
    private val nausea = Segmented(listOf("Off", "On"), if (visual.noNausea) 1 else 0) { i -> visual.noNausea = i == 1 }.apply { w = 100 }

    private val skillTitle = "Skill level numbers"
    private val skill = Segmented(listOf("Off", "On"), if (visual.skillNums) 1 else 0) { i -> visual.skillNums = i == 1 }.apply { w = 100 }

    // item names \\
    private val namesTitle = "Item names"

    private val from = TextField("Name to replace")
    private val to = TextField("Show as")
    private var newColor: Int? = null
    private val color = ColorPicker(null, null) { newColor = it }
    private val add = PageBtn("Add") { addRename() }.apply { w = 50 }

    // one row per saved rename
    private class Entry(val key: String, val picker: ColorPicker, val remove: PageBtn)
    private var entries = listOf<Entry>()

    init {
        from.value = heldName()
        rebuild()
    }

    // page \\
    override fun options() = listOf(nauseaTitle, skillTitle, namesTitle)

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
        return r2.bottom + 14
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
        return onField || nausea.click(mx, my) || skill.click(mx, my) || color.click(mx, my) || add.click(mx, my) ||
                entries.any { it.picker.click(mx, my) || it.remove.click(mx, my) }
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        if (to.focused && event.key() == InputConstants.KEY_RETURN) {
            addRename()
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
    private fun addRename() {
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

    private fun heldName(): String =
        Minecraft.getInstance().player?.mainHandItem?.let { ItemRenamer.baseName(it) } ?: ""
}
