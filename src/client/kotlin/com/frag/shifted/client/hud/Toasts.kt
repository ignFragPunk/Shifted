package com.frag.shifted.client.hud

import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents

// cool notifications that slide in at the top right
object Toasts {

    // layout \\
    private const val SLIDE = 250L
    private const val EDGE = 6
    private const val GAP = 8
    private const val PAD = 8
    private const val STRIP = 2 // left color strip
    private const val H = 38
    private const val MIN_W = 130
    private const val BAR_W = 200
    private const val MAX = 4
    private const val LINGER = 2000L

    private class Toast(val title: String, var parts: List<Pair<String, Int>>, var ms: Long, val key: String? = null) {
        val born = System.currentTimeMillis()
        var seen = born
        var y = Float.NaN
        var leaving = false
        var bar: Float? = null // hold toasts only, 0..1
        var edge = Theme.HUD_ACCENT
        var shine: Int? = null // color of the light
    }

    private val list = ArrayList<Toast>()
    private var last = System.currentTimeMillis()

    fun show(title: String, text: String, ms: Long = 5000L, extra: SoundEvent? = null, shine: Int? = null) {
        if (list.size >= MAX) list.removeAt(0)
        list += Toast(title, listOf(text to Theme.HUD_TEXT), ms).also { it.shine = shine }
        play(SoundEvents.UI_TOAST_IN)
        extra?.let { play(it) }
    }

    fun hold(key: String, title: String, parts: List<Pair<String, Int>>, bar: Float? = null, edge: Int = Theme.HUD_ACCENT) {
        val t = list.firstOrNull { it.key == key && !it.leaving } ?: Toast(title, parts, LINGER, key).also {
            if (list.size >= MAX) return
            list += it
            play(SoundEvents.UI_TOAST_IN)
        }
        t.parts = parts
        t.bar = bar
        t.edge = edge
        t.seen = System.currentTimeMillis()
    }

    fun draw(ctx: GuiGraphicsExtractor) {
        val now = System.currentTimeMillis()
        for (t in list) if (t.key != null && !t.leaving) t.ms = t.seen - t.born + LINGER
        val dt = (now - last).coerceAtMost(100L) / 1000f
        last = now
        list.removeIf { now - it.born > it.ms + SLIDE * 2 }

        var slot = EDGE.toFloat()
        for (t in list) {
            t.y = if (t.y.isNaN()) slot else Fx.approach(t.y, slot, dt, 14f)
            drawToast(ctx, t, now - t.born)
            slot += H + GAP
        }
    }

    private fun drawToast(ctx: GuiGraphicsExtractor, t: Toast, age: Long) {
        val font = Minecraft.getInstance().font
        val minW = if (t.bar != null) BAR_W else MIN_W
        val w = maxOf(minW, font.width(t.title), t.parts.sumOf { font.width(it.first) }) + PAD * 2 + STRIP
        val x = ctx.guiWidth() - EDGE - w + ((w + EDGE) * (1f - slide(t, age))).toInt()
        val y = t.y.toInt()
        val inner = x + PAD + STRIP
        ctx.fill(x - 1, y - 1, x + w + 1, y + H + 1, Theme.HUD_OUTLINE)
        ctx.fill(x, y, x + w, y + H, Theme.hudBg(0xE0))
        Fx.glass(ctx, x, y, x + w, y + H, 18)
        ctx.fill(x, y, x + STRIP, y + H, t.edge)
        t.shine?.let { Fx.shine(ctx, x + STRIP, y, x + w, y + H, it, age - SLIDE) }
        ctx.text(font, t.title, inner, y + 6, Theme.HUD_ACCENT)
        var tx = inner
        for ((s, c) in t.parts) {
            ctx.text(font, s, tx, y + 18, c)
            tx += font.width(s)
        }
        val barW = w - PAD * 2 - STRIP
        if (t.key != null) {
            val f = t.bar ?: return
            ctx.fill(inner, y + H - 8, inner + barW, y + H - 6, 0x30FFFFFF)
            ctx.fill(inner, y + H - 8, inner + (barW * f).toInt(), y + H - 6, if (f >= 1f) Theme.READY else Theme.HUD_ACCENT)
            return
        }
        val left = 1f - (age - SLIDE).coerceIn(0L, t.ms) / t.ms.toFloat()
        ctx.fill(inner, y + H - 8, inner + (barW * left).toInt(), y + H - 6, t.edge)
    }

    private fun slide(t: Toast, age: Long): Float = when {
        age < SLIDE -> easeOut(age / SLIDE.toFloat())
        age < SLIDE + t.ms -> 1f
        else -> {
            if (!t.leaving) {
                t.leaving = true
                play(SoundEvents.UI_TOAST_OUT)
            }
            1f - easeIn((age - SLIDE - t.ms) / SLIDE.toFloat())
        }
    }

    private fun play(sound: SoundEvent) =
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(sound, 1f, 1f))

    private fun easeOut(t: Float) = 1f - (1f - t) * (1f - t)
    private fun easeIn(t: Float) = t * t
}
