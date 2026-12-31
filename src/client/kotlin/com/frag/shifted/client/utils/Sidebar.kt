package com.frag.shifted.client.utils

import net.minecraft.client.Minecraft
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.PlayerTeam

object Sidebar {
    val COLOR = Regex("§.")

    // sidebar lines top to bottom
    fun lines() = raw().map { it.replace(COLOR, "").trim() }

    // with the colors
    fun raw() = teams().map { text(it) }

    // each line is a team..
    fun teams(): List<PlayerTeam?> {
        val board = Minecraft.getInstance().level?.scoreboard ?: return emptyList()
        val objective = board.getDisplayObjective(DisplaySlot.SIDEBAR) ?: return emptyList()
        return board.listPlayerScores(objective)
            .sortedByDescending { it.value() }
            .map { board.getPlayersTeam(it.owner()) }
    }

    fun text(team: PlayerTeam?) = (team?.playerPrefix?.string ?: "") + (team?.playerSuffix?.string ?: "")
}