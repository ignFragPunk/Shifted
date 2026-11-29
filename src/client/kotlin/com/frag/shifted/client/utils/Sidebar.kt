package com.frag.shifted.client.utils

import net.minecraft.client.Minecraft
import net.minecraft.world.scores.DisplaySlot

object Sidebar {
    val COLOR = Regex("§.")

    // sidebar lines top to bottom
    fun lines(): List<String> {
        val board = Minecraft.getInstance().level?.scoreboard ?: return emptyList()
        val objective = board.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return emptyList()
        return board.listPlayerScores(objective)
            .sortedByDescending { it.value() }
            .map { entry ->
                val team = board.getPlayersTeam(entry.owner())
                ((team?.playerPrefix?.string ?: "") + (team?.playerSuffix?.string ?: "")).replace(COLOR, "").trim()
            }
    }
}