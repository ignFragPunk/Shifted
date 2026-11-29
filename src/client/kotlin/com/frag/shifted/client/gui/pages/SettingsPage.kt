package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.HudEditScreen
import com.frag.shifted.client.gui.ImportFlow
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.gui.widgets.PageBtn
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen

// hud positions, export/import, undo import
class SettingsPage(private val screen: Screen) : Page {

    private companion object {
        const val STATUS_MS = 8000L // how long the last import/export result stays
        const val ERROR = 0xFFFF6B6B.toInt()
    }

    // options \\
    private val hudPosTitle = "Hud positions"
    private val editHud = PageBtn("Edit Hud positions") { Minecraft.getInstance().gui.setScreen(HudEditScreen(screen)) }

    private val shareTitle = "Share settings"
    private val exportBtn = PageBtn("Export") { ImportFlow.export() }.apply { w = 70 }
    private val importBtn = PageBtn("Import") { ImportFlow.fromClipboard() }.apply { w = 70 }

    private val undoTitle = "Undo last import"
    private val undoBtn = PageBtn("Undo") { ImportFlow.undo() }.apply { w = 70 }

    // page \\
    override fun options() = listOf(hudPosTitle, shareTitle, undoTitle)

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, hudPosTitle, "move every Shifted Hud", editHud.w, editHud.h)
        editHud.x = row.ctrlX
        editHud.y = row.ctrlY
        editHud.draw(ctx, font, mouseX, mouseY, dt)

        val y = drawShare(ctx, font, left, right, row.bottom + 14, mouseX, mouseY, dt)
        return if (ConfManager.canUndo()) drawUndo(ctx, font, left, right, y, mouseX, mouseY, dt) else y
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
            ctx.text(font, ImportFlow.status, left, share.bottom + 4, if (ImportFlow.ok) Theme.READY else ERROR)
            y += 10
        }
        return y
    }

    private fun drawUndo(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                         mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, undoTitle,
            "Puts back your settings from before the last import", undoBtn.w, undoBtn.h)
        undoBtn.x = row.ctrlX
        undoBtn.y = row.ctrlY
        undoBtn.draw(ctx, font, mouseX, mouseY, dt)
        return row.bottom + 14
    }

    // input \\
    override fun click(mx: Double, my: Double): Boolean =
        editHud.click(mx, my) || exportBtn.click(mx, my) || importBtn.click(mx, my) ||
                (ConfManager.canUndo() && undoBtn.click(mx, my))
}
