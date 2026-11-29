package com.frag.shifted.client.features.visual

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Location
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.world.effect.MobEffects

object NauseaRemover {
    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { client -> tick(client) }
    }

    private fun tick(client: Minecraft) {
        if (!ConfManager.config.visual.noNausea || !Location.onHypixel()) return
        val player = client.player ?: return
        if (player.hasEffect(MobEffects.NAUSEA)) player.removeEffectNoUpdate(MobEffects.NAUSEA)
    }
}