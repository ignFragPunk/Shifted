package com.frag.shifted.client.features.slayers

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.BossTracker
import com.frag.shifted.client.hud.Toasts
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.sounds.SoundEvents

// a notification when slayer spawns
object BossAlert {
    val JUST_SPAWNED = Regex("""^\d{1,2}:5[89]$""")
    private const val COOLDOWN_MS = 2_500L
    private var last = -1
    private var lastAt = 0L

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { _ ->
            val boss = BossTracker.own ?: return@register
            if (boss.id == last) return@register
            last = boss.id
            val now = System.currentTimeMillis()
            if (now - lastAt < COOLDOWN_MS) return@register
            if (JUST_SPAWNED.matches(boss.clock) && ConfManager.config.slayers.spawnAlert) {
                lastAt = now
                val name = listOfNotNull(BossRate.lastType?.display, BossRate.tier).joinToString(" ")
                Toasts.show("Boss spawned", name, extra = SoundEvents.BEACON_ACTIVATE)
            }
        }
    }
}