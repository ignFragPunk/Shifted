package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.slayers.BossAlert
import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel

// spawn + mania + phase fail callouts to party
object Broadcast {

    // chat text \\
    private val NO_PARTY = Regex("""^\s*You are not in a party""", RegexOption.MULTILINE)
    private val IN_PARTY = Regex("""^\s*(?:Party > |Party Leader: |Party Members \(|You have joined .+'s party!|(?:\[[^\]]+] )?\w{1,16} (?:joined the party\.|invited (?:\[[^\]]+] )?\w{1,16} to the party!))""", RegexOption.MULTILINE) // invites and /p list count too
    private val LEFT_PARTY = Regex("""^\s*(?:You left the party|.+ has disbanded the party|The party was disbanded|You have been kicked from the party)""", RegexOption.MULTILINE)
    private val SPACES = Regex("\\s+")

    // timings \\
    private const val GAP_MS = 2_500L
    private const val LANDED_S = 1.5
    private const val CONFIRM_MS = 1_000L

    private val cfg get() = ConfManager.config.broadcast

    private var bossId = -1
    private var fromStart = false // seen from spawn
    private var manias = 0
    private var maniaOn = false
    private var stoneLast = 0.0
    private var stoneAt = 0L
    private var lastSent = 0L
    private var noParty = false
    private val shared = HashSet<Int>()
    private val queue = ArrayDeque<String>()
    private var level: ClientLevel? = null

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!overlay && Location.onHypixel()) chat(message.string.replace(Sidebar.COLOR, ""))
        }
    }

    private fun tick() {
        lootshare()
        val boss = BossTracker.own
        if (boss == null || !Location.onHypixel() || !Location.inRift()) {
            stoneAt = 0L
            stoneLast = 0.0
            flush()
            return
        }
        if (boss.id != bossId) spawn(boss)
        val mania = "MANIA" in boss.mechanics
        if (mania && !maniaOn) {
            manias++
            send(cfg.mania, fill(cfg.maniaMsg))
        }
        maniaOn = mania
        phase(boss, mania)
        flush()
    }

    private fun chat(text: String) {
        when {
            IN_PARTY.containsMatchIn(text) -> noParty = false
            NO_PARTY.containsMatchIn(text) || LEFT_PARTY.containsMatchIn(text) -> noParty = true
        }
    }

    // events \\
    private fun lootshare() {
        val lvl = Minecraft.getInstance().level
        if (lvl !== level) {
            shared.clear()
            level = lvl
        }
        if (!Location.onHypixel() || !Location.inRift()) return
        val me = Minecraft.getInstance().player?.name?.string ?: return
        for (b in BossTracker.bosses) {
            if (b.owner == me || b.id in shared || !Assist.done(b)) continue
            if (send(cfg.loot, fill(cfg.lootMsg.replace("{owner}", b.owner)))) shared += b.id
        }
    }

    private fun spawn(boss: BossTracker.Boss) {
        bossId = boss.id
        fromStart = BossAlert.JUST_SPAWNED.matches(boss.clock)
        manias = 0
        maniaOn = "MANIA" in boss.mechanics
        stoneLast = 0.0
        stoneAt = 0L
        if (fromStart) send(cfg.spawn, fill(cfg.spawnMsg))
    }

    private fun phase(boss: BossTracker.Boss, mania: Boolean) {
        val now = System.currentTimeMillis()
        val stone = boss.mechanics["STONEWRATH"]
        if (stone != null) stoneLast = stone
        else if (stoneLast > 0.0) {
            if (stoneLast <= LANDED_S && !mania && BossTracker.myBossUp()) stoneAt = now
            stoneLast = 0.0
        }
        if (stoneAt == 0L) return
        if (mania || !BossTracker.myBossUp()) stoneAt = 0L
        else if (now - stoneAt >= CONFIRM_MS) {
            stoneAt = 0L
            send(cfg.phase, fill(cfg.phaseMsg))
        }
    }

    private fun fill(msg: String): String {
        val boss = listOfNotNull(BossRate.lastType?.display, BossRate.tier).joinToString(" ").ifEmpty { "Boss" }
        val n = if (fromStart) manias.toString() else ""
        val p = Minecraft.getInstance().player?.blockPosition()
        return msg.replace("{boss}", boss).replace("{n}", n)
            .replace("{coords}", p?.let { "x: ${it.x}, y: ${it.y}, z: ${it.z}" } ?: "")
            .replace("{x}", p?.x?.toString() ?: "").replace("{y}", p?.y?.toString() ?: "").replace("{z}", p?.z?.toString() ?: "")
            .replace(SPACES, " ").trim()
    }

    private fun send(ch: Conf.Channel, text: String): Boolean {
        if (!cfg.on || text.isBlank() || ch == Conf.Channel.OFF) return false
        if (noParty) return false
        if (queue.size >= 4) return false
        queue.addLast("pc $text")
        return true
    }

    private fun flush() {
        if (queue.isEmpty()) return
        if (!cfg.on || !Location.onHypixel()) return queue.clear()
        val now = System.currentTimeMillis()
        if (now - lastSent < GAP_MS) return
        val conn = Minecraft.getInstance().connection ?: return
        lastSent = now
        conn.sendCommand(queue.removeFirst())
    }
}
