package com.frag.shifted.client.features.rift

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Chat
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents

// reminds you when the Ubik's cube can be played again
object UbikReminder {

    private val GAME_END = Regex("""^\s*You earned [\d,]+ Motes in this match!""", RegexOption.MULTILINE)
    private val WAIT = Regex(
        """^\s*SPLIT! You need to wait (?:(\d+)h ?)?(?:(\d+)m ?)?(?:(\d+)s ?)?before you can play again""",
        RegexOption.MULTILINE
    )

    private const val COOLDOWN_MS = 2 * 60 * 60 * 1000L

    private var lastReminder = 0L

    fun register() {
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (overlay || !Location.onHypixel()) return@register
            val text = message.string.replace(Sidebar.COLOR, "")
            if (GAME_END.containsMatchIn(text)) startCooldown(System.currentTimeMillis())
            WAIT.find(text)?.let { onWait(it) }
        }
        ClientTickEvents.END_CLIENT_TICK.register { client -> tick(client) }
    }

    private fun tick(client: Minecraft) {
        val cfg = ConfManager.config.ubik
        val last = ConfManager.account.ubikLastPlayed
        if (cfg.mode == Conf.UbikMode.OFF || last == 0L || client.player == null || !Location.onHypixel()) return
        val now = System.currentTimeMillis()
        if (now < last + COOLDOWN_MS) return

        when (cfg.mode) {
            Conf.UbikMode.ONCE -> if (!ConfManager.account.ubikReminded) {
                ConfManager.account.ubikReminded = true
                ConfManager.saveAccount()
                lastReminder = now
                remind(client)
            }

            Conf.UbikMode.REPEAT -> if (now - lastReminder >= cfg.repeatMin * 60_000L) {
                lastReminder = now
                remind(client)
            }

            Conf.UbikMode.OFF -> {}
        }
    }

    private fun onWait(m: MatchResult) {
        val h = m.groupValues[1].toLongOrNull() ?: 0
        val min = m.groupValues[2].toLongOrNull() ?: 0
        val s = m.groupValues[3].toLongOrNull() ?: 0
        val leftMs = ((h * 60 + min) * 60 + s) * 1000
        if (leftMs > 0L) startCooldown(System.currentTimeMillis() - (COOLDOWN_MS - leftMs))
    }

    private fun startCooldown(playedAt: Long) {
        ConfManager.account.ubikLastPlayed = playedAt
        ConfManager.account.ubikReminded = false
        ConfManager.saveAccount()
        lastReminder = 0L
    }

    private fun remind(client: Minecraft) {
        Chat.send(Component.literal("Ubik's cube is ready!").withColor(Theme.READY_RGB))
        client.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.5f))
    }

    // null if no game seen yet
    fun timeLeftMs(): Long? {
        val last = ConfManager.account.ubikLastPlayed
        if (last == 0L) return null
        return (last + COOLDOWN_MS - System.currentTimeMillis()).coerceAtLeast(0)
    }
}
