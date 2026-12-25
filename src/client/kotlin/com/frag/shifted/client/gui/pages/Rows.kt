package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.gui.widgets.Segmented
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence

// title + hint on the left, the control on the right
object Rows {
    const val ROW = 22

    data class Layout(val lines: List<FormattedCharSequence>, val ctrlX: Int, val ctrlY: Int, val bottom: Int)

    // measures only
    fun layout(font: Font, left: Int, right: Int, top: Int, title: String, hint: String, ctrlW: Int, ctrlH: Int): Layout {
        val sideW = right - ctrlW - 12 - left
        val sbs = sideW >= 120 && font.width(title) <= sideW // side by side
        val lines = font.split(Component.literal(hint), if (sbs) sideW else right - left)
        val textB = top + 12 + lines.size * 10
        val cx = if (sbs) right - ctrlW else left
        val cy = if (sbs) top else textB + 4
        return Layout(lines, cx, cy, maxOf(textB, cy + ctrlH))
    }

    // draws the title and hint only
    fun drawText(ctx: GuiGraphicsExtractor, font: Font, left: Int, top: Int, title: String, row: Layout) {
        ctx.text(font, Component.literal(title), left, top + 1, Theme.TEXT, Theme.SHADOW)
        for ((i, line) in row.lines.withIndex()) ctx.text(font, line, left, top + 12 + i * 10, Theme.HINT, Theme.SHADOW)
    }

    // both
    fun option(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
               title: String, hint: String, ctrlW: Int, ctrlH: Int): Layout {
        val row = layout(font, left, right, top, title, hint, ctrlW, ctrlH)
        drawText(ctx, font, left, top, title, row)
        return row
    }

    // clips the opened part and draws its line, returns the fade
    fun beginGroup(ctx: GuiGraphicsExtractor, left: Int, right: Int, top: Int, bottom: Int, full: Int, t: Float): Int {
        ctx.enableScissor(left - 6, top, right + 6, bottom + 1)
        val a = (255 * t).toInt() shl 24
        ctx.fill(left + 2, top + 2, left + 4, top + full - ROW + 10, a or Theme.ACCENT_RGB)
        return a
    }

    // sub opts
    fun sub(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, y: Int, title: String,
            ctrl: Segmented, a: Int, mouseX: Int, mouseY: Int, dt: Float): Int {
        ctx.fill(left + 2, y + 8, left + 12, y + 10, a or Theme.ACCENT_RGB)
        ctx.text(font, title, left + 16, y + 5, a or Theme.TEXT_RGB, Theme.SHADOW)
        ctrl.x = right - ctrl.w
        ctrl.y = y
        ctrl.draw(ctx, font, mouseX, mouseY, dt)
        return y + ROW
    }

    fun subSub(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, y: Int, title: String,
               ctrl: Segmented, a: Int, mouseX: Int, mouseY: Int, dt: Float): Int {
        ctx.fill(left + 16, y + 8, left + 24, y + 10, a or Theme.ACCENT_RGB)
        ctx.text(font, title, left + 28, y + 5, a or Theme.HINT_RGB, Theme.SHADOW)
        ctrl.x = right - ctrl.w
        ctrl.y = y
        ctrl.draw(ctx, font, mouseX, mouseY, dt)
        return y + ROW
    }

    fun subSubAnim(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, y: Int, title: String,
                   ctrl: Segmented, a: Int, t: Float, mouseX: Int, mouseY: Int, dt: Float): Int {
        if (t <= 0f) return y
        val h = (ROW * t).toInt()
        ctx.enableScissor(left - 6, y, right + 6, y + h)
        subSub(ctx, font, left, right, y - ROW + h, title, ctrl, ((a ushr 24) * t).toInt() shl 24, mouseX, mouseY, dt)
        ctx.disableScissor()
        return y + h
    }
}
