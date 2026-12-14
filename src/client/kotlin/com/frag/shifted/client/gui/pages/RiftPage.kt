package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.gui.pages.Rows.ROW
import com.frag.shifted.client.gui.pages.Rows.sub
import com.frag.shifted.client.gui.widgets.Segmented
import com.frag.shifted.client.gui.widgets.Stepper
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

// the Ubik's cube reminder and its hud plus the crux helper
class RiftPage : Page {
    private val ubik get() = ConfManager.config.ubik
    private val crux get() = ConfManager.config.crux

    // ubik cube \\
    private val ubikTitle = "Ubik's cube reminder"
    private val ubikMode = Segmented(listOf("Off", "Once", "Every"), ubik.mode.ordinal) { i -> ubik.mode = Conf.UbikMode.entries[i] }
    private val ubikDuration = Stepper(ubik.repeatMin, 1, 120, 5, " min") { v -> ubik.repeatMin = v }
    private var ubikExp = if (ubik.mode == Conf.UbikMode.REPEAT) 1f else 0f

    private val hudTitle = "Show Ubik's cube timer on Hud"
    private val ubikHud = Segmented(listOf("Off", "On"), if (ubik.hud) 1 else 0) { i -> ubik.hud = i == 1 }.apply { w = 100 }

    // crux helper \\
    private val cruxTitle = "Crux helper"
    private val scribeTitle = "Scribe coal"
    private val alwaysTitle = "always visible"
    private val frozTitle = "Frozille ice"
    private val cruxOn = Segmented(listOf("Off", "On"), if (crux.on) 1 else 0) { crux.on = it == 1 }.apply { w = 100 }
    private val scribe = Segmented(listOf("Off", "On"), if (crux.scribe) 1 else 0) { crux.scribe = it == 1 }.apply { w = 100 }
    private val scribeAlways = Segmented(listOf("Off", "On"), if (crux.scribeT) 1 else 0) { crux.scribeT = it == 1 }.apply { w = 100 }
    private val frozille = Segmented(listOf("Off", "On"), if (crux.frozille) 1 else 0) { crux.frozille = it == 1 }.apply { w = 100 }
    private var cruxExp = if (crux.on) 1f else 0f
    private var alwaysExp = if (crux.scribe) 1f else 0f

    // page \\
    override fun options() = listOf(ubikTitle, hudTitle, cruxTitle, scribeTitle, "Scribe $alwaysTitle", frozTitle)

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val y = drawUbik(ctx, font, left, right, top, mouseX, mouseY, dt)
        val y2 = drawUbikHud(ctx, font, left, right, y, mouseX, mouseY, dt)
        return drawCrux(ctx, font, left, right, y2, mouseX, mouseY, dt)
    }

    private fun drawUbik(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                         mouseX: Int, mouseY: Int, dt: Float): Int {
        ubikMode.w = minOf(150, right - left)
        val row = Rows.layout(font, left, right, top, ubikTitle, "reminds you when the cube is ready after 2 hours", ubikMode.w, ubikMode.h)
        ubikMode.x = row.ctrlX
        ubikMode.y = row.ctrlY
        val mainB = row.bottom

        ubikExp = Fx.approach(ubikExp, if (ubik.mode == Conf.UbikMode.REPEAT) 1f else 0f, dt, 12f)
        val bottom = mainB + (30 * ubikExp).toInt()

        if (ubikExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * ubikExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, ubikTitle, row)
        ubikMode.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val rowY = mainB + 10
            ctx.enableScissor(left - 6, mainB, right + 6, bottom + 1)
            val a = (255 * ubikExp).toInt() shl 24
            ctx.fill(left + 2, mainB + 2, left + 4, rowY + 13, a or Theme.ACCENT_RGB)
            ctx.fill(left + 2, rowY + 11, left + 12, rowY + 13, a or Theme.ACCENT_RGB)
            ctx.text(font, Component.literal("Remind every"), left + 16, rowY + 5, a or Theme.TEXT_RGB, Theme.SHADOW)
            ubikDuration.x = right - ubikDuration.w
            ubikDuration.y = rowY
            ubikDuration.draw(ctx, font, mouseX, mouseY, dt)
            ctx.disableScissor()
        }
        return bottom + 14
    }

    private fun drawUbikHud(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                            mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, hudTitle, "works only while the reminder is on", ubikHud.w, ubikHud.h)
        ubikHud.x = row.ctrlX
        ubikHud.y = row.ctrlY
        ubikHud.draw(ctx, font, mouseX, mouseY, dt)
        return row.bottom + 14
    }

    private fun drawCrux(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                         mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, cruxTitle, "highlights the blocks rift entities place", cruxOn.w, cruxOn.h)
        cruxOn.x = row.ctrlX
        cruxOn.y = row.ctrlY
        val mainB = row.bottom
        cruxExp = Fx.approach(cruxExp, if (crux.on) 1f else 0f, dt, 12f)
        alwaysExp = Fx.approach(alwaysExp, if (crux.scribe) 1f else 0f, dt, 12f)
        val full = 10 + 2 * ROW + (ROW * alwaysExp).toInt()
        val bottom = mainB + (full * cruxExp).toInt()

        if (cruxExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * cruxExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, cruxTitle, row)
        cruxOn.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            ctx.enableScissor(left - 6, mainB, right + 6, bottom + 1)
            val a = (255 * cruxExp).toInt() shl 24
            ctx.fill(left + 2, mainB + 2, left + 4, mainB + full - ROW + 10, a or Theme.ACCENT_RGB)
            val py = mainB + 10
            var y = sub(ctx, font, left, right, py, scribeTitle, scribe, a, mouseX, mouseY, dt)
            y = Rows.subSubAnim(ctx, font, left, right, y, alwaysTitle, scribeAlways, a, alwaysExp, mouseX, mouseY, dt)
            val end = y - ROW + 10
            if (end > py + ROW - 4) ctx.fill(left + 14, py + ROW - 4, left + 16, end, a or Theme.ACCENT_RGB)
            sub(ctx, font, left, right, y, frozTitle, frozille, a, mouseX, mouseY, dt)
            ctx.disableScissor()
        }
        return bottom + 14
    }

    // input \\
    override fun click(mx: Double, my: Double): Boolean =
        ubikMode.click(mx, my) ||
                (ubikExp > 0.9f && ubikDuration.click(mx, my)) ||
                ubikHud.click(mx, my) ||
                cruxOn.click(mx, my) ||
                (cruxExp > 0.9f && (scribe.click(mx, my) || (alwaysExp > 0.9f && scribeAlways.click(mx, my)) || frozille.click(mx, my)))
}
