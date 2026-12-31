package com.frag.shifted.client.features.visual

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Chat
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.network.chat.Component

// the 5 stash lines as one
object StashLine {
    private val COUNT = Regex("""^ *You have ([\d,]+) (items?|materials?) stashed away!""")
    private val TYPES = Regex("""^ *\(This totals ([\d,]+ types?) of""")
    private val CLICK = Regex("""^ *>>> CLICK HERE to pick (?:them|it) up!""")
    private val ADDED = Regex("""^One or more \w+ didn't fit in your inventory and were added to your \w+ stash!""")

    private const val MINUTE = 60_000L
    private const val EARLY = 30_000L

    private val shown = HashMap<String, Long>()
    private var count = ""
    private var what = ""
    private var types = ""
    private var ended = false // only the blank line after it is left

    fun register() = ClientReceiveMessageEvents.ALLOW_GAME.register { message, overlay ->
        overlay || !ConfManager.config.visual.stashLine || !Location.onHypixel() || !hide(message)
    }

    private fun hide(message: Component): Boolean {
        val text = message.string.replace(Sidebar.COLOR, "")
        val last = ended
        ended = false
        COUNT.find(text)?.let {
            count = it.groupValues[1]
            what = it.groupValues[2]
            types = ""
            return true
        }
        TYPES.find(text)?.let {
            types = " (${it.groupValues[1]})"
            return true
        }
        if (count.isNotEmpty() && CLICK.containsMatchIn(text)) {
            if (due()) send(message)
            count = ""
            ended = true
            return true
        }
        if (ADDED.containsMatchIn(text)) return true // the reminder usually comes within a minute
        return text == " " || last && text.isBlank() // hypixel puts a single space above it
    }

    // items, materials and the rift ones have diff timers
    private fun due(): Boolean {
        val key = "${what.first()}${Location.inRift()}"
        val now = System.currentTimeMillis()
        if (now - (shown[key] ?: 0L) < ConfManager.config.visual.stashEvery * MINUTE - EARLY) return false
        shown[key] = now
        return true
    }

    private fun send(message: Component) {
        val stash = if (Location.inRift()) "Rift stash" else "stash"
        Chat.send(Component.empty().withStyle(message.style)
            .append(Component.literal("You have ").withColor(Theme.HUD_TEXT_RGB))
            .append(Component.literal("$count $what").withColor(Theme.READY_RGB))
            .append(Component.literal(" in your $stash$types ").withColor(Theme.HUD_TEXT_RGB))
            .append(Component.literal("(click to pick up)").withColor(Theme.HUD_ACCENT_RGB)))
    }
}