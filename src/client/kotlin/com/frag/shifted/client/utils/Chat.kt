package com.frag.shifted.client.utils

import com.frag.shifted.client.gui.Theme
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import java.util.Optional

object Chat {
    // the 16 chat colors
    val COLORS = intArrayOf(
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
    )

    // custom message color
    private val FROM get() = Theme.HUD_ACCENT_RGB
    private const val TO = 0x6FD3FF

    // [Shifted] prefix
    private val PREFIX: Component get() = Component.empty()
        .append(Component.literal("[").withColor(Theme.HUD_HINT_RGB))
        .append(gradient("Shifted", FROM, TO))
        .append(Component.literal("] ").withColor(Theme.HUD_HINT_RGB))

    // every hypixel chat line, no colors
    fun onMessage(handler: (String) -> Unit) {
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!overlay && Location.onHypixel()) handler(message.string.replace(Sidebar.COLOR, ""))
        }
    }

    // the text cut where its style changes
    fun pieces(text: Component) = buildList<Pair<Style, String>> {
        text.visit<Unit>({ style, part ->
            if (part.isNotEmpty()) add(style to part)
            Optional.empty()
        }, Style.EMPTY)
    }


    fun send(msg: Component) {
        Minecraft.getInstance().gui.hud.chat.addClientSystemMessage(Component.empty().append(PREFIX).append(msg))
    }

    fun gradient(text: String, from: Int, to: Int): MutableComponent {
        val out = Component.empty()
        val steps = (text.length - 1).coerceAtLeast(1)
        text.forEachIndexed { i, c ->
            out.append(Component.literal(c.toString()).withColor(mix(from, to, i / steps.toFloat())))
        }
        return out
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        val r = ((a shr 16 and 0xFF) + ((b shr 16 and 0xFF) - (a shr 16 and 0xFF)) * t).toInt()
        val g = ((a shr 8 and 0xFF) + ((b shr 8 and 0xFF) - (a shr 8 and 0xFF)) * t).toInt()
        val bl = ((a and 0xFF) + ((b and 0xFF) - (a and 0xFF)) * t).toInt()
        return (r shl 16) or (g shl 8) or bl
    }
}