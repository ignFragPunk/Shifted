package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.entity.player.Player

object MobHighlight {
    private const val THRALL_HP = 190f
    private const val SPLATTER_HP = 160f

    // not by name tag because hypixel only sends it up to 25 blocks
    fun ids(lvl: ClientLevel): List<Int> {
        if (!ConfManager.config.bosses.mobHighlight) return emptyList()
        return lvl.entitiesForRendering().filter { it.isAlive }.mapNotNull { e ->
            when {
                e is Player && e.gameProfile.name() == "Fledgling " -> e.id
                e is Zombie && !e.isInvisible && e.maxHealth == THRALL_HP -> e.id
                e is Zombie && e.isInvisible && e.maxHealth == SPLATTER_HP -> e.id + 1 // head
                else -> null
            }
        }
    }
}