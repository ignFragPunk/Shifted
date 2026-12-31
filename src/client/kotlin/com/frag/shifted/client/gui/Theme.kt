package com.frag.shifted.client.gui

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager

object Theme {

    // constants \\
    const val ACCENT_DEFAULT = 0xB07CFF
    const val BACKGROUND = 0x101018
    const val OPAQUE = 0xFF000000.toInt()
    private const val CHROMA = 0.05f // how colorful a background can get
    private const val DARK_TEXT = 0x1A1C28
    private const val DARK_TEXT_AT = 0.6f // menu lightness where text turns dark
    private const val LIGHT_TEXT_AT = 0.54f
    private const val HINT_FADE = 0.4f
    private const val DARK_MENU_MAX = 0.45f
    private const val LIGHT_MENU_MIN = 0.7f
    private const val DARK_TEXT_MIN = 0.65f
    private const val SHADOW_BELOW = 0.35f
    private const val LIGHT_ACCENT = 0.8f
    private val BACKGROUND_L = Oklab.lightness(BACKGROUND)

    // fixed colors, huds, toasts, chat \\
    const val HUD_TEXT_RGB = 0xE8E9F4
    const val HUD_TEXT = OPAQUE or HUD_TEXT_RGB
    const val HUD_HINT_RGB = 0x8A8FA8
    const val HUD_HINT = OPAQUE or HUD_HINT_RGB
    const val READY_RGB = 0x8CFFB0
    const val READY = OPAQUE or READY_RGB
    const val DANGER = 0xFFFF6B6B.toInt()
    const val GOLD_RGB = 0xFFC857
    const val GOLD = OPAQUE or GOLD_RGB

    // state \\
    private val accentFade = Fade(ACCENT_DEFAULT)
    private val backgroundFade = Fade(BACKGROUND)
    private val modeFade = Fade(0x000000) // black = dark menu, white = light menu
    private val light get() = Oklab.lightness(modeFade.rgb)
    private val menuL: Float
        get() {
            val p = Oklab.lightness(backgroundFade.rgb)
            val onDark = minOf(p, (p + 0.3f) / 2, DARK_MENU_MAX)
            val onLight = maxOf(p, (p + 0.84f) / 2, LIGHT_MENU_MIN)
            return onDark + (onLight - onDark) * light
        }

    // accent \\
    val ACCENT_RGB get() = accentFade.rgb
    val ACCENT get() = OPAQUE or ACCENT_RGB
    private val lightAccent get() = Oklab.lightness(ACCENT_RGB) >= LIGHT_ACCENT
    val ACCENT_FILL get() = if (lightAccent) ACCENT else OPAQUE or Oklab.shade(ACCENT_RGB, 0.7f)
    val HUD_ACCENT_RGB get() = lift(ACCENT_RGB)
    val HUD_ACCENT get() = OPAQUE or HUD_ACCENT_RGB

    // text on accent buttons
    val ON_ACCENT get() = if (lightAccent) OPAQUE or DARK_TEXT else 0xFFFFFFFF.toInt()

    // menu text, dark on a light menu \\
    val TEXT_RGB get() = Oklab.mix(HUD_TEXT_RGB, DARK_TEXT, light)
    val TEXT get() = OPAQUE or TEXT_RGB
    val HINT_RGB get() = Oklab.mix(TEXT_RGB, layer(BACKGROUND), HINT_FADE)
    val HINT get() = OPAQUE or HINT_RGB
    val SHADOW get() = menuL < SHADOW_BELOW

    // white hover/glow overlays, black on a light menu
    val INK_RGB get() = Oklab.mix(0xFFFFFF, 0x000000, light)

    // a status color you can read on any menu
    fun readable(c: Int) = OPAQUE or Oklab.mix(lift(c and 0xFFFFFF), Oklab.shade(c and 0xFFFFFF, 0.55f), light)

    // too dark colors get lifted so they can be read easily on dark
    private fun lift(c: Int) = Oklab.surface(c, maxOf(Oklab.lightness(c), DARK_TEXT_MIN), 1f)

    // backgrounds \\
    // a menu layer, base = its color on the default menu
    fun bg(alpha: Int, base: Int = BACKGROUND) = (alpha shl 24) or layer(base)

    // huds stay dark
    fun hudBg(alpha: Int) = ((alpha * ConfManager.config.general.hudOpacity / 100) shl 24) or tint(BACKGROUND)

    val OUTLINE get() = bg(0xFF, 0x34374E)
    val HUD_OUTLINE get() = OPAQUE or tint(0x34374E)
    val FIELD get() = bg(0xFF, 0x1A1C28)
    val PANEL get() = bg((0xCC + 0x2A * light).toInt())

    // the menu takes the picked brightness
    // every layer keeps its distance from it
    private fun layer(base: Int): Int {
        val step = Oklab.lightness(base) - BACKGROUND_L
        val l = menuL + step * (1 - 2 * light)
        return Oklab.surface(backgroundFade.rgb, l.coerceIn(0f, 1f), CHROMA)
    }

    // a hud layer
    private fun tint(base: Int) = Oklab.surface(backgroundFade.rgb, Oklab.lightness(base), CHROMA)

    // changes \\
    fun load(g: Conf.General, snap: Boolean = false) {
        accentFade.set(g.accent, snap)
        backgroundFade.set(g.background, snap)
        modeFade.set(mode(g.background), snap)
    }

    fun accent(rgb: Int?, snap: Boolean = false) = accentFade.set(rgb, snap)

    fun background(rgb: Int?, snap: Boolean = false) {
        backgroundFade.set(rgb, snap)
        modeFade.set(mode(rgb), false)
    }

    private fun mode(rgb: Int?): Int {
        val l = Oklab.lightness(rgb ?: BACKGROUND)
        val dark = if (modeFade.to == 0xFFFFFF) l > LIGHT_TEXT_AT else l >= DARK_TEXT_AT
        return if (dark) 0xFFFFFF else 0x000000
    }
}

private const val FADE_MS = 450f

// a color that fades smoothly to its new value
private class Fade(private val def: Int) {
    var to = def
        private set
    private var from = def
    private var since = 0L
    private var cacheAt = -1L
    private var cache = def

    val rgb: Int
        get() {
            val now = System.currentTimeMillis()
            if (now == cacheAt) return cache
            val t = ((now - since) / FADE_MS).coerceIn(0f, 1f)
            cache = if (t >= 1f) to else Oklab.mix(from, to, Fx.easeInOut(t))
            cacheAt = now
            return cache
        }

    fun set(c: Int?, snap: Boolean) {
        val target = c ?: def
        if (target == to) return
        from = if (snap) target else rgb
        to = target
        since = System.currentTimeMillis()
        cacheAt = -1L
    }
}