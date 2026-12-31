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

class RiftPage : Page {
    private val ubik get() = ConfManager.config.ubik
    private val crux get() = ConfManager.config.crux
    private val rift get() = ConfManager.config.rift

    // ubik cube \\
    private val ubikTitle = "Ubik's cube reminder"
    private val ubikMode = Segmented(listOf("Off", "Once", "Every"), ubik.mode.ordinal) { i -> ubik.mode = Conf.UbikMode.entries[i] }
    private val ubikDuration = Stepper(ubik.repeatMin, 1, 120, 5, " min") { v -> ubik.repeatMin = v }
    private var ubikExp = if (ubik.mode == Conf.UbikMode.REPEAT) 1f else 0f

    private val hudTitle = "Show Ubik's cube timer on Hud"
    private val ubikHud = Segmented.toggle(ubik.hud) { ubik.hud = it }

    // crux helper \\
    private val cruxTitle = "Crux helper"
    private val scribeTitle = "Scribe coal"
    private val alwaysTitle = "always visible"
    private val skipTitle = "Scribe skip"
    private val frozTitle = "Frozille ice"
    private val cruxOn = Segmented.toggle(crux.on) { crux.on = it }
    private val scribe = Segmented.toggle(crux.scribe) { crux.scribe = it }
    private val scribeAlways = Segmented.toggle(crux.scribeT) { crux.scribeT = it }
    private val scribeSkip = Segmented.toggle(crux.scribeSkip) { crux.scribeSkip = it }
    private val frozille = Segmented.toggle(crux.frozille) { crux.frozille = it }
    private var cruxExp = if (crux.on) 1f else 0f
    private var alwaysExp = if (crux.scribe) 1f else 0f

    // tp ovlay \\
    private val tpTitle = "Teleport block overlay"
    private val overlay = Segmented.toggle(rift.tpBox) { rift.tpBox = it }

    // effigies \\
    private val effigyTitle = "Effigy tracker"
    private val effigyOn = Segmented.toggle(rift.effigies) { rift.effigies = it }
    private val timerTitle = "Timers on Hud"
    private val effigyHud = Segmented.toggle(rift.effigyHud) { rift.effigyHud = it }
    private val outlineTitle = "Effigy outline"
    private val effigyBox = Segmented.toggle(rift.effigyBox) { rift.effigyBox = it }
    private var effigyExp = if (rift.effigies) 1f else 0f

    // page \\
    override fun options() = listOf(ubikTitle, hudTitle, cruxTitle, scribeTitle, "$scribeTitle $alwaysTitle", skipTitle, frozTitle, tpTitle, effigyTitle, timerTitle, outlineTitle)

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val y = drawUbik(ctx, font, left, right, top, mouseX, mouseY, dt)
        val y2 = drawUbikHud(ctx, font, left, right, y, mouseX, mouseY, dt)
        val y3 = drawCrux(ctx, font, left, right, y2, mouseX, mouseY, dt)
        val y4 = drawAotl(ctx, font, left, right, y3, mouseX, mouseY, dt)
        return drawEffigies(ctx, font, left, right, y4, mouseX, mouseY, dt)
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
        val row = Rows.layout(font, left, right, top, cruxTitle, "highlights the blocks rift entities place, scribe skip won't work if other players are near the scribe", cruxOn.w, cruxOn.h)
        cruxOn.x = row.ctrlX
        cruxOn.y = row.ctrlY
        val mainB = row.bottom
        cruxExp = Fx.approach(cruxExp, if (crux.on) 1f else 0f, dt, 12f)
        alwaysExp = Fx.approach(alwaysExp, if (crux.scribe) 1f else 0f, dt, 12f)
        val full = 10 + 3 * ROW + (ROW * alwaysExp).toInt()
        val bottom = mainB + (full * cruxExp).toInt()

        if (cruxExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * cruxExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, cruxTitle, row)
        cruxOn.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, cruxExp)
            val py = mainB + 10
            var y = sub(ctx, font, left, right, py, scribeTitle, scribe, a, mouseX, mouseY, dt)
            y = Rows.subSubAnim(ctx, font, left, right, y, alwaysTitle, scribeAlways, a, alwaysExp, mouseX, mouseY, dt)
            val end = y - ROW + 10
            if (end > py + ROW - 4) ctx.fill(left + 14, py + ROW - 4, left + 16, end, a or Theme.ACCENT_RGB)
            y = sub(ctx, font, left, right, y, skipTitle, scribeSkip, a, mouseX, mouseY, dt)
            sub(ctx, font, left, right, y, frozTitle, frozille, a, mouseX, mouseY, dt)
            ctx.disableScissor()
        }
        return bottom + 14
    }

    private fun drawAotl(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                          mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.option(ctx, font, left, right, top, tpTitle, "outlines the block you'll land on with aotl", overlay.w, overlay.h)
        overlay.x = row.ctrlX
        overlay.y = row.ctrlY
        overlay.draw(ctx, font, mouseX, mouseY, dt)
        return row.bottom + 14
    }

    private fun drawEffigies(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                             mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, effigyTitle, "effigies spawn 20 minutes after they break, this shows when and outlines the ones you can break", effigyOn.w, effigyOn.h)
        effigyOn.x = row.ctrlX
        effigyOn.y = row.ctrlY
        val mainB = row.bottom
        effigyExp = Fx.approach(effigyExp, if (rift.effigies) 1f else 0f, dt, 12f)
        val full = 10 + 2 * ROW
        val bottom = mainB + (full * effigyExp).toInt()

        if (effigyExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * effigyExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, effigyTitle, row)
        effigyOn.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, effigyExp)
            val y = sub(ctx, font, left, right, mainB + 10, timerTitle, effigyHud, a, mouseX, mouseY, dt)
            sub(ctx, font, left, right, y, outlineTitle, effigyBox, a, mouseX, mouseY, dt)
            ctx.disableScissor()
        }
        return bottom + 14
    }

    // input \\
    override fun click(mx: Double, my: Double): Boolean =
        ubikMode.click(mx, my) ||
                (ubikExp > 0.9f && ubikDuration.click(mx, my)) ||
                ubikHud.click(mx, my) ||
                overlay.click(mx, my) ||
                effigyOn.click(mx, my) ||
                (effigyExp > 0.9f && (effigyHud.click(mx, my) || effigyBox.click(mx, my))) ||
                cruxOn.click(mx, my) ||
                (cruxExp > 0.9f && (scribe.click(mx, my) || (alwaysExp > 0.9f && scribeAlways.click(mx, my)) || scribeSkip.click(mx, my) || frozille.click(mx, my)))
}
