package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.HudEditScreen
import com.frag.shifted.client.gui.ImportFlow
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.gui.widgets.ColorPicker
import com.frag.shifted.client.gui.widgets.PageBtn
import com.frag.shifted.client.gui.widgets.Segmented
import com.frag.shifted.client.gui.widgets.Stepper
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

class SettingsPage(private val screen: Screen) : Page {

    private companion object {
        const val STATUS_MS = 8000L // how long the last import/export result stays
        const val DOT = 14 // preset swatch size
    }

    // options \\
    private val accentTitle = "Accent color"
    private val presets = intArrayOf(Theme.ACCENT_DEFAULT, 0x6FA0FF, 0x4FD8E8, 0xFF7AC6, 0xFF9F5A, 0xFFC857) // no green/red, those mean ready/danger
    private val accentPicker = ColorPicker(ConfManager.config.general.accent, Theme.ACCENT_DEFAULT) { accent(it, ColorPicker.busy) }
    private var dotX = 0
    private var dotY = 0

    private val backgroundTitle = "Background color"
    private val backgroundPicker = ColorPicker(ConfManager.config.general.background, Theme.BACKGROUND) {
        ConfManager.config.general.background = it?.takeIf { c -> c != Theme.BACKGROUND }
        Theme.background(it, ColorPicker.busy)
    }

    private val hudOpacityTitle = "Hud opacity"
    private val hudOpacity = Stepper(ConfManager.config.general.hudOpacity, 0, 100, 10, "%") { ConfManager.config.general.hudOpacity = it }

    private val hudPosTitle = "Hud positions"
    private val editHud = PageBtn("Edit Hud positions") { Minecraft.getInstance().gui.setScreen(HudEditScreen(screen)) }

    private val updateTitle = "Update checker"
    private val update = Segmented.toggle(ConfManager.config.general.updateCheck) {
        ConfManager.config.general.updateCheck = it
    }

    private val offTitle = "Turn off all features"
    private val offBtn = PageBtn("Turn off") { ImportFlow.allOff() }.apply { w = 70 }

    private val shareTitle = "Share settings"
    private val exportBtn = PageBtn("Export") { ImportFlow.export() }.apply { w = 70 }
    private val importBtn = PageBtn("Import") { ImportFlow.clipboard() }.apply { w = 70 }

    private val undoTitle = "Undo last change"
    private val undoBtn = PageBtn("Undo") { ImportFlow.undo() }.apply { w = 70 }

    // page \\
    override fun options() = listOf(accentTitle, backgroundTitle, hudOpacityTitle, hudPosTitle, updateTitle, offTitle, shareTitle, undoTitle)

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val y1 = drawAccent(ctx, font, left, right, top, mouseX, mouseY, dt)
        val y2 = drawBackground(ctx, font, left, right, y1, mouseX, mouseY, dt)
        val y3 = drawHudOpacity(ctx, font, left, right, y2, mouseX, mouseY, dt)
        val row = Rows.option(ctx, font, left, right, y3, hudPosTitle, "move every Shifted Hud", editHud.w, editHud.h)
        editHud.x = row.ctrlX
        editHud.y = row.ctrlY
        editHud.draw(ctx, font, mouseX, mouseY, dt)

        val u = Rows.option(ctx, font, left, right, row.bottom + 14, updateTitle, "checks github for new versions", update.w, update.h)
        update.x = u.ctrlX
        update.y = u.ctrlY
        update.draw(ctx, font, mouseX, mouseY, dt)

        val o = Rows.option(ctx, font, left, right, u.bottom + 14, offTitle, "keeps your colors and item names, you can undo it for 10 minutes", offBtn.w, offBtn.h)
        offBtn.x = o.ctrlX
        offBtn.y = o.ctrlY
        offBtn.draw(ctx, font, mouseX, mouseY, dt)

        val y = drawShare(ctx, font, left, right, o.bottom + 14, mouseX, mouseY, dt)
        return if (ConfManager.canUndo()) drawUndo(ctx, font, left, right, y, mouseX, mouseY, dt) else y
    }

    private fun drawAccent(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                           mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, accentTitle,
            "colors the menu and Huds", presets.size * (DOT + 4) + accentPicker.w, accentPicker.h)
        dotX = row.ctrlX
        dotY = row.ctrlY + (accentPicker.h - DOT) / 2
        val cur = ConfManager.config.general.accent ?: Theme.ACCENT_DEFAULT
        for ((i, c) in presets.withIndex()) {
            val x = dotX + i * (DOT + 4)
            val hot = mouseX >= x && mouseX < x + DOT && mouseY >= dotY && mouseY < dotY + DOT
            ctx.fill(x + 2, dotY + 2, x + DOT - 2, dotY + DOT - 2, Theme.OPAQUE or c)
            if (c == cur) Fx.outline(ctx, x, dotY, x + DOT, dotY + DOT, Theme.TEXT)
            else if (hot) Fx.outline(ctx, x, dotY, x + DOT, dotY + DOT, Theme.HINT)
        }
        accentPicker.x = dotX + presets.size * (DOT + 4)
        accentPicker.y = row.ctrlY
        accentPicker.draw(ctx, mouseX, mouseY, dt)
        return row.bottom + 14
    }

    private fun drawBackground(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                               mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, backgroundTitle,
            "tints the menu, Huds only take its hue", backgroundPicker.w, backgroundPicker.h)
        backgroundPicker.x = row.ctrlX
        backgroundPicker.y = row.ctrlY
        backgroundPicker.draw(ctx, mouseX, mouseY, dt)
        return row.bottom + 14
    }

    private fun drawHudOpacity(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                               mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, hudOpacityTitle, "sets how solid Huds are", hudOpacity.w, hudOpacity.h)
        hudOpacity.x = row.ctrlX
        hudOpacity.y = row.ctrlY
        hudOpacity.draw(ctx, font, mouseX, mouseY, dt)
        return row.bottom + 14
    }

    private fun accent(c: Int?, snap: Boolean = false) {
        ConfManager.config.general.accent = c?.takeIf { it != Theme.ACCENT_DEFAULT }
        Theme.accent(c, snap)
    }

    private fun preset(mx: Double, my: Double): Boolean {
        if (my < dotY || my >= dotY + DOT) return false
        val i = ((mx - dotX) / (DOT + 4)).toInt()
        if (mx < dotX || i !in presets.indices || mx >= dotX + i * (DOT + 4) + DOT) return false
        accent(presets[i])
        accentPicker.rgb = presets[i]
        Fx.click()
        return true
    }

    private fun drawShare(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                          mouseX: Int, mouseY: Int, dt: Float): Int {
        val share = Rows.option(ctx, font, left, right, top, shareTitle,
            "export copies your settings to share (config/shifted/exports) " +
                    "and import reads your clipboard, " + "you also can import by dragging a .json file into here", exportBtn.w * 2 + 6, exportBtn.h)
        exportBtn.x = share.ctrlX
        exportBtn.y = share.ctrlY
        importBtn.x = exportBtn.x + exportBtn.w + 6
        importBtn.y = share.ctrlY
        exportBtn.draw(ctx, font, mouseX, mouseY, dt)
        importBtn.draw(ctx, font, mouseX, mouseY, dt)
        var y = share.bottom + 14
        if (ImportFlow.status.isNotEmpty() && System.currentTimeMillis() - ImportFlow.at < STATUS_MS) {
            ctx.text(font, ImportFlow.status, left, share.bottom + 4, Theme.readable(if (ImportFlow.ok) Theme.READY else Theme.DANGER), Theme.SHADOW)
            y += 10
        }
        return y
    }

    private fun drawUndo(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                         mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, undoTitle,
            "puts back your settings from before the last import or turn off", undoBtn.w, undoBtn.h)
        undoBtn.x = row.ctrlX
        undoBtn.y = row.ctrlY
        undoBtn.draw(ctx, font, mouseX, mouseY, dt)
        return row.bottom + 14
    }

    // input \\
    override fun click(mx: Double, my: Double): Boolean =
        preset(mx, my) || accentPicker.click(mx, my) || backgroundPicker.click(mx, my) || hudOpacity.click(mx, my) ||
                editHud.click(mx, my) || update.click(mx, my) || offBtn.click(mx, my) || exportBtn.click(mx, my) || importBtn.click(mx, my) ||
                (ConfManager.canUndo() && undoBtn.click(mx, my))
}
