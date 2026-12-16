package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.gui.widgets.PageBtn
import com.frag.shifted.client.gui.widgets.Segmented
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor

// bosses per hour hud and its reset, spawn notification, inventory lock, sven highlight, click swap order fix
class SlayersPage : Page {
    private val slayers get() = ConfManager.config.slayers

    private val hudTitle = "Bosses per hour Hud"
    private val hud = Segmented(listOf("Off", "On"), if (slayers.hud) 1 else 0) { i -> slayers.hud = i == 1 }.apply { w = 100 }

    private val resetTitle = "Reset the current bph session"
    private val reset = PageBtn("Reset") { BossRate.reset() }.apply { w = 100 }

    private val alertTitle = "Boss spawn notification"
    private val alert = Segmented(listOf("Off", "On"), if (slayers.spawnAlert) 1 else 0) { i -> slayers.spawnAlert = i == 1 }.apply { w = 100 }

    private val lockTitle = "Inventory lock"
    private val lock = Segmented(listOf("Off", "Vamp", "All"), slayers.lockMode.ordinal) { i -> slayers.lockMode = Conf.LockMode.entries[i] }

    private val svenTitle = "Sven T5 highlight"
    private val sven = Segmented(listOf("Off", "On"), if (slayers.svenHighlight) 1 else 0) { i -> slayers.svenHighlight = i == 1 }.apply { w = 100 }

    private val svenTracerTitle = "Sven T5 tracer"
    private val svenTracer = Segmented(listOf("Off", "On"), if (slayers.svenTracer) 1 else 0) { i -> slayers.svenTracer = i == 1 }.apply { w = 100 }

    private val orderTitle = "Click swap order fix"
    private val order = Segmented(listOf("Off", "On"), if (slayers.clickOrder) 1 else 0) { i -> slayers.clickOrder = i == 1 }.apply { w = 100 }

    override fun options() = listOf(hudTitle, resetTitle, alertTitle, lockTitle, svenTitle, svenTracerTitle, orderTitle)

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val r1 = Rows.option(ctx, font, left, right, top, hudTitle,
            "shows your kill rate for the current slayer", hud.w, hud.h)
        hud.x = r1.ctrlX
        hud.y = r1.ctrlY
        hud.draw(ctx, font, mouseX, mouseY, dt)

        val r2 = Rows.option(ctx, font, left, right, r1.bottom + 14, resetTitle,
            "start from 0 again", reset.w, reset.h)
        reset.x = r2.ctrlX
        reset.y = r2.ctrlY
        reset.draw(ctx, font, mouseX, mouseY, dt)

        val r3 = Rows.option(ctx, font, left, right, r2.bottom + 14, alertTitle,
            "a cool notification with a quiet sound when your boss spawns", alert.w, alert.h)
        alert.x = r3.ctrlX
        alert.y = r3.ctrlY
        alert.draw(ctx, font, mouseX, mouseY, dt)

        lock.w = minOf(150, right - left)
        val r4 = Rows.option(ctx, font, left, right, r3.bottom + 14, lockTitle,
            "locks your inventory and ESC keys during a boss fight", lock.w, lock.h)
        lock.x = r4.ctrlX
        lock.y = r4.ctrlY
        lock.draw(ctx, font, mouseX, mouseY, dt)

        val r5 = Rows.option(ctx, font, left, right, r4.bottom + 14, svenTitle,
            "outlines sven t5 and the chief it hid in", sven.w, sven.h)
        sven.x = r5.ctrlX
        sven.y = r5.ctrlY
        sven.draw(ctx, font, mouseX, mouseY, dt)

        val r6 = Rows.option(ctx, font, left, right, r5.bottom + 14, svenTracerTitle,
            "draws a line to sven t5 and the chief it hid in", svenTracer.w, svenTracer.h)
        svenTracer.x = r6.ctrlX
        svenTracer.y = r6.ctrlY
        svenTracer.draw(ctx, font, mouseX, mouseY, dt)

        val r7 = Rows.option(ctx, font, left, right, r6.bottom + 14, orderTitle,
            "if you click and swap in the same tick, mc swaps first and your click uses the new item (vanilla bug MC-28289). this keeps the click on the item you clicked with and swaps 1 tick later. §c⚠ use at your own risk", order.w, order.h)
        order.x = r7.ctrlX
        order.y = r7.ctrlY
        order.draw(ctx, font, mouseX, mouseY, dt)

        return r7.bottom + 14
    }

    override fun click(mx: Double, my: Double): Boolean =
        hud.click(mx, my) || reset.click(mx, my) || alert.click(mx, my) || lock.click(mx, my) || sven.click(mx, my) || svenTracer.click(mx, my) || order.click(mx, my)
}
