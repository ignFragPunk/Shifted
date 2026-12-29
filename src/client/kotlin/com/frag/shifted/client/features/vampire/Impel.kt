package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.EntityHitResult

// right click on the impel subtitle when something blocks left click
// hypixel checks a left click by where you looked last tick, so a click right after turning waits 1 tick
object Impel {
    private val IMPEL = Regex("""Impel:\s*CLICK (UP|DOWN)""")
    private val SUFFIX = Component.literal(" - RIGHT CLICK").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
    private const val LOOK = 52f  // idk but this angle works btw
    private const val SHOWN_MS = 250L

    private var side = 1 // -1 = up, 1 = down
    private var shownAt = 0L
    private var pitch = 0f // last tick

    fun modify(sub: Component?): Component? {
        if (sub == null || !Location.onHypixel() || !Location.inRift()) return sub
        val (dir) = IMPEL.find(sub.string.replace(Sidebar.COLOR, ""))?.destructured ?: return sub
        side = if (dir == "UP") -1 else 1
        shownAt = System.currentTimeMillis()
        val blocked = ConfManager.config.bosses.impelWarn && Minecraft.getInstance().hitResult is EntityHitResult
        return if (blocked) sub.copy().append(SUFFIX) else sub
    }

    // every tick before clicks
    fun waits(): Boolean {
        val old = pitch
        pitch = Minecraft.getInstance().player?.xRot ?: 0f
        if (!ConfManager.config.bosses.impelClick || System.currentTimeMillis() - shownAt > SHOWN_MS) return false
        if (Minecraft.getInstance().hitResult is EntityHitResult) return false // that's a hit, not an impel click
        return old * side < LOOK && pitch * side >= LOOK
    }
}