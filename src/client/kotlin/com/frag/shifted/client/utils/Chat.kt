package com.frag.shifted.client.utils

import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent

object Chat {
    // custom message color
    private val FROM get() = Theme.HUD_ACCENT_RGB
    private const val TO = 0x6FD3FF

    // [Shifted] prefix
    private val PREFIX: Component get() = Component.empty()
        .append(Component.literal("[").withColor(Theme.HUD_HINT_RGB))
        .append(gradient("Shifted", FROM, TO))
        .append(Component.literal("] ").withColor(Theme.HUD_HINT_RGB))

    fun send(msg: Component) {
        Minecraft.getInstance().gui.hud.chat.addClientSystemMessage(Component.empty().append(PREFIX).append(msg))
    }

    fun gradient(text: String, from: Int, to: Int): MutableComponent {
        val out = Component.empty()
        val steps = (text.length - 1).coerceAtLeast(1)
        text.forEachIndexed { i, c ->
            out.append(Component.literal(c.toString()).withColor(lerpRgb(from, to, i / steps.toFloat())))
        }
        return out
    }

    private fun lerpRgb(a: Int, b: Int, t: Float): Int {
        val r = ((a shr 16 and 0xFF) + ((b shr 16 and 0xFF) - (a shr 16 and 0xFF)) * t).toInt()
        val g = ((a shr 8 and 0xFF) + ((b shr 8 and 0xFF) - (a shr 8 and 0xFF)) * t).toInt()
        val bl = ((a and 0xFF) + ((b and 0xFF) - (a and 0xFF)) * t).toInt()
        return (r shl 16) or (g shl 8) or bl
    }
}