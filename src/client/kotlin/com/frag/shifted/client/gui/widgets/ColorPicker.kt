package com.frag.shifted.client.gui.widgets

import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Oklab
import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents
import java.awt.Color

// a color swatch, clicking it opens a popup with the 16 chat colors, saturation/brightness square and hue bar
class ColorPicker(var rgb: Int?, private val default: Int?, private val onChange: (Int?) -> Unit) {

    companion object {
        // popup layout
        private const val PW = 150
        private const val PH = 126
        private const val BAR = 136
        private const val SQ_Y = 32
        private const val SQ_H = 60
        private const val HUE_Y = 96
        private val MC = intArrayOf(
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
        )

        var open: ColorPicker? = null
            private set

        fun close() {
            open?.dragging = 0
            open = null
        }

        val busy get() = open?.let { it.dragging != 0 } == true
    }

    var x = 0
    var y = 0
    val w = 18
    val h = 18
    private var hoverT = 0f

    private var px = 0
    private var py = 0
    private var hue = 0f
    private var sat = 0f
    private var bri = 1f
    private var dragging = 0 // 1 = color square, 2 = hue bar

    private val shown get() = rgb ?: default ?: 0xFFFFFF

    fun draw(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, dt: Float) {
        val hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h
        hoverT = Fx.approach(hoverT, if (hovered || open === this) 1f else 0f, dt, 14f)
        val c = rgb ?: default
        if (c != null) ctx.fill(x + 4, y + 4, x + w - 4, y + h - 4, Theme.OPAQUE or c)
        // border so a swatch the same color as the menu still shows
        Fx.outline(ctx, x + 3, y + 3, x + w - 3, y + h - 3, Theme.OPAQUE or Oklab.mix(Theme.OUTLINE and 0xFFFFFF, Theme.HINT_RGB, hoverT))
    }

    fun click(mx: Double, my: Double): Boolean {
        if (mx < x || mx >= x + w || my < y || my >= y + h) return false
        loadHsb()
        open = this
        sound()
        return true
    }

    fun drawPopup(ctx: GuiGraphicsExtractor, font: Font, screenW: Int, screenH: Int) {
        px = x.coerceIn(2, screenW - PW - 2)
        py = if (y + h + 2 + PH <= screenH) y + h + 2 else y - PH - 2
        ctx.fill(px, py, px + PW, py + PH, Theme.bg(0xF0))
        Fx.outline(ctx, px, py, px + PW, py + PH, Theme.OUTLINE)
        drawSwatches(ctx)
        drawSquare(ctx)
        drawHueBar(ctx)
        drawFooter(ctx, font)
    }

    // the 16 chat colors
    private fun drawSwatches(ctx: GuiGraphicsExtractor) {
        for (i in MC.indices) {
            val sx = px + 7 + i % 8 * 17
            val sy = py + 6 + i / 8 * 11
            ctx.fill(sx, sy, sx + 16, sy + 10, Theme.OPAQUE or MC[i])
            if (MC[i] == (rgb ?: default)) Fx.outline(ctx, sx - 1, sy - 1, sx + 17, sy + 11, Theme.TEXT)
        }
    }

    // saturation left -> right, brightness top -> bottom, for the current hue
    private fun drawSquare(ctx: GuiGraphicsExtractor) {
        for (i in 0 until BAR) {
            val top = Theme.OPAQUE or Color.HSBtoRGB(hue, i / (BAR - 1f), 1f)
            ctx.fillGradient(px + 7 + i, py + SQ_Y, px + 8 + i, py + SQ_Y + SQ_H, top, Theme.OPAQUE)
        }
        val dotX = px + 7 + (sat * (BAR - 1)).toInt()
        val dotY = py + SQ_Y + ((1f - bri) * (SQ_H - 1)).toInt()
        Fx.outline(ctx, dotX - 2, dotY - 2, dotX + 3, dotY + 3, Theme.TEXT)
    }

    private fun drawHueBar(ctx: GuiGraphicsExtractor) {
        for (i in 0 until BAR) {
            ctx.fill(px + 7 + i, py + HUE_Y, px + 8 + i, py + HUE_Y + 8, Theme.OPAQUE or Color.HSBtoRGB(i / (BAR - 1f), 1f, 1f))
        }
        val hx = px + 7 + (hue * (BAR - 1)).toInt()
        Fx.outline(ctx, hx - 1, py + HUE_Y - 1, hx + 2, py + HUE_Y + 9, Theme.TEXT)
    }

    private fun drawFooter(ctx: GuiGraphicsExtractor, font: Font) {
        ctx.text(font, (rgb ?: default)?.let { "#%06X".format(it) } ?: "item's default color", px + 7, py + PH - 13, Theme.TEXT, Theme.SHADOW)
        ctx.text(font, "Reset", px + PW - 7 - font.width("Reset"), py + PH - 13, Theme.HINT, Theme.SHADOW)
    }

    // a click while the popup is open: inside works, outside closes it
    fun popupClick(mx: Double, my: Double) {
        val lx = (mx - px).toInt()
        val ly = (my - py).toInt()
        if (lx !in 0 until PW || ly !in 0 until PH) {
            close()
            return
        }
        when {
            ly in 6 until 27 && lx in 7 until 7 + 8 * 17 -> set(MC[(ly - 6) / 11 * 8 + (lx - 7) / 17])
            ly in SQ_Y until SQ_Y + SQ_H -> { dragging = 1; popupDrag(mx, my) }
            ly in HUE_Y until HUE_Y + 8 -> { dragging = 2; popupDrag(mx, my) }
            ly >= PH - 15 && lx >= PW - 40 -> reset()
        }
    }

    fun popupDrag(mx: Double, my: Double) {
        val f = ((mx - px - 7) / (BAR - 1)).toFloat().coerceIn(0f, 1f)
        when (dragging) {
            1 -> {
                sat = f
                bri = 1f - ((my - py - SQ_Y) / (SQ_H - 1)).toFloat().coerceIn(0f, 1f)
            }
            2 -> hue = f
            else -> return
        }
        rgb = Color.HSBtoRGB(hue, sat, bri) and 0xFFFFFF
        onChange(rgb)
    }

    fun release() {
        dragging = 0
    }

    // color \\
    private fun set(c: Int) {
        rgb = c
        loadHsb()
        onChange(c)
        sound()
    }

    private fun reset() {
        rgb = null
        loadHsb()
        onChange(null)
        sound()
    }

    private fun loadHsb() {
        val hsb = Color.RGBtoHSB(shown shr 16 and 255, shown shr 8 and 255, shown and 255, null)
        hue = hsb[0]
        sat = hsb[1]
        bri = hsb[2]
    }

    private fun sound() =
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.6f))
}
