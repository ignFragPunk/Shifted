package com.frag.shifted.client.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import kotlin.math.max

// smooth wheel scrolling for the page area with its scroll bar
class ScrollArea {

    private companion object {
        const val STEP = 20.0 // pixels per mouse wheel
        const val SPEED = 14f
    }

    var offset = 0f
    var target = 0f
    var contentH = 0
    var viewTop = 0
    var viewH = 0

    fun maxScroll(): Float = max(0, contentH - viewH).toFloat()

    fun scroll(amount: Double) {
        target -= (amount * STEP).toFloat()
        target = target.coerceIn(0f, maxScroll())
    }

    fun update(dt: Float) {
        target = target.coerceIn(0f, maxScroll())
        offset = Fx.approach(offset, target, dt, SPEED)
    }

    fun isOver(mx: Double, my: Double, x1: Int, x2: Int): Boolean =
        mx >= x1 && mx < x2 && my >= viewTop && my < viewTop + viewH

    fun drawBar(ctx: GuiGraphicsExtractor, x: Int) {
        val max = maxScroll()
        if (max <= 0f) return
        val thumbH = max(8, viewH * viewH / contentH)
        val thumbY = viewTop + ((viewH - thumbH) * (offset / max)).toInt()
        ctx.fill(x, viewTop, x + 2, viewTop + viewH, (0x30 shl 24) or Theme.INK_RGB)
        ctx.fill(x, thumbY, x + 2, thumbY + thumbH, Theme.ACCENT)
    }
}
