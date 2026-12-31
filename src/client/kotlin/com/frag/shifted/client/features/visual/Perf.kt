package com.frag.shifted.client.features.visual

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Location
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.multiplayer.ClientPacketListener
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket
import net.minecraft.util.Util

// server tps and your ping
object Perf {
    private const val TICKS = 100 // 5 seconds
    private const val LATE = 100L // ms, a tick can come this late without lag
    private const val EVERY = 500L
    private const val LOST = 10_000L

    private val ticks = ArrayDeque<Long>()
    private var next = 0L
    @Volatile private var sent = 0L // 0 = answered
    @Volatile private var last: Long? = null
    var tps: Double? = null
        private set

    // increases while hypixel hasn't answered yet, so you see the lag immediately
    val ping: Long? get() {
        val asked = sent
        return last?.let { if (asked == 0L) it else maxOf(it, Util.getMillis() - asked) }
    }

    fun register() {
        ClientPlayConnectionEvents.JOIN.register { _, _, _ ->
            ticks.clear()
            sent = 0L
            last = null
        }
        ClientTickEvents.END_CLIENT_TICK.register { mc ->
            if (ConfManager.config.visual.perfHud && Location.onHypixel()) mc.connection?.let { update(it) }
        }
    }

    private fun update(net: ClientPacketListener) {
        val now = Util.getMillis()
        if (now < next) return
        next = now + EVERY
        tps = if (ticks.size < 20) null else minOf(20.0, (ticks.size - 1) * 1000.0 / (maxOf(ticks.last(), now - LATE) - ticks.first()))
        if (sent != 0L) {
            if (now - sent < LOST) return
            last = null
        }
        sent = now
        net.send(ServerboundPingRequestPacket(now)) // same one f3 uses
    }

    fun tick() {
        ticks.addLast(Util.getMillis())
        if (ticks.size > TICKS) ticks.removeFirst()
    }

    // other mods ask too, so only read ours
    fun pong(time: Long) {
        if (time != sent) return
        last = Util.getMillis() - time
        sent = 0L
    }
}