package com.frag.shifted.client.utils

import net.hypixel.data.type.GameType
import net.hypixel.modapi.HypixelModAPI
import net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket

// only used when the Hypixel mod api is installed
object HypixelLocation {
    fun register(onChange: (skyblock: Boolean, mode: String?) -> Unit) {
        val api = HypixelModAPI.getInstance()
        api.subscribeToEventPacket(ClientboundLocationPacket::class.java)
        api.createHandler(ClientboundLocationPacket::class.java) { packet ->
            onChange(packet.serverType.orElse(null) == GameType.SKYBLOCK, packet.mode.orElse(null))
        }
    }
}