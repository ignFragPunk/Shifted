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
    private const val H = 32
    private const val MIN_W = 110
    private const val MAX = 4
    private const val BG = 0xE0101018.toInt()

    private class Toast(val title: String, val text: String, val ms: Long) {
        val born = System.currentTimeMillis()
        var y = Float.NaN
        var leaving = false
    }

    private val list = ArrayList<Toast>()
    private var last = System.currentTimeMillis()

    fun show(title: String, text: String, ms: Long = 5000L, extra: SoundEvent? = null) {
        if (list.size >= MAX) list.removeAt(0)
        list += Toast(title, text, ms)
        play(SoundEvents.UI_TOAST_IN)
        extra?.let { play(it) }
    }

    fun draw(ctx: GuiGraphicsExtractor) {
        val now = System.currentTimeMillis()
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
        val w = maxOf(MIN_W, font.width(t.title), font.width(t.text)) + PAD * 2
        val x = ctx.guiWidth() - EDGE - w + ((w + EDGE) * (1f - slideIn(t, age))).toInt()
        val y = t.y.toInt()
        ctx.fill(x - 1, y - 1, x + w + 1, y + H + 1, Theme.OUTLINE)
        ctx.fill(x, y, x + w, y + H, BG)
        ctx.text(font, t.title, x + PAD, y + 6, Theme.ACCENT)
        ctx.text(font, t.text, x + PAD, y + 17, Theme.TEXT)
        val left = 1f - (age - SLIDE).coerceIn(0L, t.ms) / t.ms.toFloat()
        ctx.fill(x + PAD, y + H - 5, x + PAD + ((w - PAD * 2) * left).toInt(), y + H - 3, Theme.ACCENT)
    }

    private fun slideIn(t: Toast, age: Long): Float = when {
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
