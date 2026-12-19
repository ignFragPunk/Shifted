package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.EntityHitResult

// adds " - RIGHT CLICK" to hypixel's Impel subtitle when an entity blocks left click
object Impel {
    private val IMPEL = Regex("""Impel:\s*CLICK (?:UP|DOWN)""")
    private val SUFFIX = Component.literal(" - RIGHT CLICK").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)

    fun modify(sub: Component?): Component? {
        if (sub == null || !ConfManager.config.bosses.impelWarn) return sub
        if (!Location.onHypixel() || !Location.inRift()) return sub
        if (!IMPEL.containsMatchIn(sub.string.replace(Sidebar.COLOR, ""))) return sub
        return if (Minecraft.getInstance().hitResult is EntityHitResult) sub.copy().append(SUFFIX) else sub
    }
}