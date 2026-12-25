package com.frag.shifted.client.gui

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

// small drawing and animation helpers the gui shares
object Fx {

    fun click() {
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.6f))
    }

    class FrameTimer {
        private var last = System.nanoTime()

        // seconds since the last frame
        fun tick(): Float {
            val now = System.nanoTime()
            val dt = ((now - last) / 1e9f).coerceAtMost(0.1f)
            last = now
            return dt
        }
    }

    // animation \\
    fun easeOut(t: Float): Float {
        val k = 1f - t.coerceIn(0f, 1f)
        return 1f - k * k * k
    }

    fun easeInOut(t: Float) = if (t < 0.5f) 4 * t * t * t else 1 - (-2 * t + 2).let { it * it * it } / 2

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
    fun glass(ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, alpha: Int, rgb: Int = 0xFFFFFF) {
        ctx.fillGradient(x1, y1, x2, y1 + (y2 - y1) / 2, (alpha shl 24) or rgb, rgb)
    }

    // a light moving once across a box, ms = time since it started
    fun shine(ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, rgb: Int, ms: Long) {
        val head = (ms / 800f * (x2 - x1 + 45)).toInt()
        for (y in y1 until y2 step 2) for (i in 0 until 26 step 2) {
            val x = x1 + head - i - (y - y1) / 2
            val a = (110 * (1f - abs(i - 13) / 13f)).toInt()
            if (x in x1 until x2) ctx.fill(x, y, minOf(x + 2, x2), y + 2, (a shl 24) or rgb)
        }
    }

    // hover \\
    // t = how hovered (0..1)
    fun hover(ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, t: Float, glow: Glow) {
        if (t <= 0f) return
        ctx.fill(x1, y1, x2, y2, ((0x18 * t).toInt() shl 24) or Theme.INK_RGB)
        spotlight(ctx, x1, y1, x2, y2, glow.x, glow.y, t)
        glass(ctx, x1, y1, x2, y2, (40 * t).toInt(), Theme.INK_RGB)
    }

    // round shine around the mouse
    private fun spotlight(ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, cx: Int, cy: Int, strength: Float, radius: Int = 40) {
        for (sy in y1 until y2 step 2) for (sx in maxOf(x1, cx - radius) until minOf(x2, cx + radius) step 2) {
            val d = hypot((sx + 1 - cx).toFloat(), (sy + 1 - cy) * 2f)
            val a = (60 * strength * (1f - d / radius)).toInt()
            if (a > 0) ctx.fill(sx, sy, minOf(sx + 2, x2), minOf(sy + 2, y2), (a shl 24) or Theme.INK_RGB)
        }
    }

    fun centered(ctx: GuiGraphicsExtractor, font: Font, s: String, cx: Int, y: Int, color: Int) =
        ctx.text(font, s, cx - font.width(s) / 2, y, color, Theme.SHADOW)

    // border trace \\
    // a glowing vfx for the search textfield
    fun trace(
        ctx: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int,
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
            val (px, py) = point(x1, y1, x2, y2, d)
            ctx.fill(px, py, px + 1, py + 1, c)
            val mx = x1 + x2 - 1 - px // should be mirrored
            ctx.fill(mx, py, mx + 1, py + 1, c)
        }
    }

    private fun point(x1: Int, y1: Int, x2: Int, y2: Int, d: Int): Pair<Int, Int> {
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
