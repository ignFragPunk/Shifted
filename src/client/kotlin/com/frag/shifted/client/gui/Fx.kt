package com.frag.shifted.client.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import kotlin.math.abs
import kotlin.math.exp

// small drawing and animation helpers the gui shares
object Fx {

    // animation \\
    fun easeOut(t: Float): Float {
        val k = 1f - t.coerceIn(0f, 1f)
        return 1f - k * k * k
    }

    // moves cur toward target
    fun approach(cur: Float, target: Float, dt: Float, speed: Float): Float {
        val v = cur + (target - cur) * (1f - exp(-speed * dt))
        return if (abs(target - v) < 0.004f) target else v
    }

    // shapes \\
    fun outline(ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, c: Int) {
        ctx.fill(x1, y1, x2, y1 + 1, c)
        ctx.fill(x1, y2 - 1, x2, y2, c)
        ctx.fill(x1, y1, x1 + 1, y2, c)
        ctx.fill(x2 - 1, y1, x2, y2, c)
    }

    // a white shine fading down
    fun glass(ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, alpha: Int) {
        ctx.fillGradient(x1, y1, x2, y1 + (y2 - y1) / 2, (alpha shl 24) or 0xFFFFFF, 0x00FFFFFF)
    }

    // hover \\
    // t = how hovered (0..1)
    fun hover(ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, t: Float, lightX: Int) {
        if (t <= 0f) return
        ctx.fill(x1, y1, x2, y2, ((0x18 * t).toInt() shl 24) or 0xFFFFFF)
        spotlight(ctx, x1, y1, x2, y2, lightX, t)
        glass(ctx, x1, y1, x2, y2, (40 * t).toInt())
    }

    private fun spotlight(ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, cx: Int, strength: Float, radius: Int = 40) {
        for (sx in maxOf(x1, cx - radius) until minOf(x2, cx + radius) step 2) {
            val a = (60 * strength * (1f - abs(sx + 1 - cx) / radius.toFloat())).toInt()
            if (a > 0) ctx.fill(sx, y1, minOf(sx + 2, x2), y2, (a shl 24) or 0xFFFFFF)
        }
    }

    // border trace \\
    // a glowing vfx for the search textfield
    fun borderTrace(ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int,
                    rgb: Int, strength: Float, periodMs: Long = 1600, len: Int = 28, startMs: Long = 0) {
        val w = x2 - x1
        val h = y2 - y1
        val path = w + h
        val t = ((System.currentTimeMillis() - startMs) % periodMs) / periodMs.toFloat()
        val head = (t * (path + len)).toInt()
        for (i in 0 until len) {
            val d = head - i
            if (d !in 0..path) continue
            val a = (255 * strength * (1f - i / len.toFloat())).toInt()
            if (a <= 0) continue
            val c = (a shl 24) or rgb
            val (px, py) = borderPoint(x1, y1, x2, y2, d)
            ctx.fill(px, py, px + 1, py + 1, c)
            val mx = x1 + x2 - 1 - px // should be mirrored
            ctx.fill(mx, py, mx + 1, py + 1, c)
        }
    }

    private fun borderPoint(x1: Int, y1: Int, x2: Int, y2: Int, d: Int): Pair<Int, Int> {
        val w = x2 - x1
        val h = y2 - y1
        val cx = x1 + w / 2
        return when {
            d < w / 2 -> Pair(cx + d, y2 - 1)
            d < w / 2 + h -> Pair(x2 - 1, y2 - 1 - (d - w / 2))
            else -> Pair(x2 - 1 - (d - w / 2 - h), y1)
        }
    }
}
