package com.frag.shifted.client.utils

import net.hypixel.modapi.HypixelModAPI
import net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket

// only when hypixel mod api is installed
object HypixelLocation {
    fun register(onChange: (mode: String?) -> Unit) {
        val api = HypixelModAPI.getInstance()
        api.subscribeToEventPacket(ClientboundLocationPacket::class.java)
        api.createHandler(ClientboundLocationPacket::class.java) { packet ->
            onChange(packet.mode.orElse(null))
        }
    }
}