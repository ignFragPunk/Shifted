package com.frag.shifted.client.utils

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft

// where you are on hypixel and in the rift
object Location {
    private var apiSkyblock: Boolean? = null
    private var apiIsland: String? = null
    private var tabArea = ""
    private var tabReadAt = 0L

    fun register() {
        if (FabricLoader.getInstance().isModLoaded("hypixel-mod-api")) {
            HypixelLocation.register { skyblock, mode ->
                apiSkyblock = skyblock
                apiIsland = mode
            }
        }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ ->
            apiSkyblock = null
            apiIsland = null
        }
    }

    fun onHypixel(): Boolean {
        if (FabricLoader.getInstance().isDevelopmentEnvironment) return true
        val server = Minecraft.getInstance().currentServer ?: return false
        return server.ip.lowercase().contains("hypixel.net")
    }

    fun inRift(): Boolean {
        return FabricLoader.getInstance().isDevelopmentEnvironment || apiIsland?.let { it == "rift" } ?: tabArea().contains("rift", ignoreCase = true)
    }

    // the tab list
    fun tabArea(): String {
        val now = System.currentTimeMillis()
        if (now - tabReadAt < 500) return tabArea
        tabReadAt = now
        tabArea = ""
        val conn = Minecraft.getInstance().connection ?: return tabArea
        for (info in conn.listedOnlinePlayers) {
            val text = info.tabListDisplayName?.string?.replace(Sidebar.COLOR, "")?.trim() ?: continue
            if (text.startsWith("Area:", ignoreCase = true)) {
                tabArea = text.substringAfter(':').trim()
                break
            }
        }
        return tabArea
    }
}
