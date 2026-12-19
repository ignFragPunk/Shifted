package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents

// a ping + state when mania reaches the end
object ManiaWarning {
    private const val LAST_RING = 2.0

    var length = 0.0 // the full mania's length
        private set
    private var warned = false

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            val left = BossTracker.mine?.mechanics?.get("MANIA")
            if (left == null) { // mania is over
                warned = false
                length = 0.0
                return@register
            }
            length = maxOf(length, left)
            if (!warned && active()) {
                warned = true
                client.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 2.0f))
            }
        }
    }

    fun active(): Boolean {
        if (!ConfManager.config.bosses.maniaLastRing) return false
        val left = BossTracker.mine?.mechanics?.get("MANIA") ?: return false
        return left <= LAST_RING
    }
}