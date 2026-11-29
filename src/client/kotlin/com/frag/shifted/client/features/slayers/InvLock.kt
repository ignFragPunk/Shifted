package com.frag.shifted.client.features.slayers

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.BossTracker
import com.frag.shifted.client.utils.Chat
import net.minecraft.ChatFormatting
import net.minecraft.client.gui.screens.PauseScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.Component

// locks the inventory and ESC keys during boss fight
object InvLock {
    private const val TELL_MS = 3_000L

    private var told = 0L

    fun blocks(screen: Screen?): Boolean {
        if (screen !is InventoryScreen && screen !is PauseScreen) return false
        val mode = ConfManager.config.slayers.lockMode
        if (mode == Conf.LockMode.OFF || !BossTracker.myBossUp()) return false
        if (mode == Conf.LockMode.VAMPIRE && BossRate.lastType != Slayer.VAMPIRE) return false
        val now = System.currentTimeMillis()
        if (now - told > TELL_MS) {
            told = now
            Chat.send(Component.literal("Inventory locked until your boss dies").withStyle(ChatFormatting.RED))
        }
        return true
    }
}
