package com.frag.shifted.client.features.loot

import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.Entity

// which mob a drop came from
object DropSource {

    // text \\
    private val DUG = Regex("""^\s*(?:[A-Z][a-z]+(?: [A-Z][a-z]+)?! )?You dug out an? (.+?)!""")
    private val MOB = Regex("""^\[Lv\d+]\s+(.+?)\s+([\d,.]+[kKmMbB]?)/[\d,.]+[kKmMbB]?❤""")
    private val LYNX = Regex("""\b(?:Bagheera|Azrael)\b""")

    private const val RECENT_MS = 90_000L
    private const val KILL_MS = 3_000L
    private const val KILL_RANGE = 24.0
    private const val NEAR = 16.0
    private const val MAX_KILLS = 20

    private class Kill(val name: String, val at: Long)

    private val kills = ArrayDeque<Kill>()
    private var sea = ""
    private var seaAt = 0L
    private var dug = ""
    private var dugAt = 0L

    fun register() {
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!overlay && Location.onHypixel()) onChat(message.string.replace(Sidebar.COLOR, "").trim())
        }
        ClientEntityEvents.ENTITY_UNLOAD.register { entity, _ -> onUnload(entity) }
    }

    private fun onChat(text: String) {
        DropData.seaCreature(text)?.let {
            sea = it
            seaAt = System.currentTimeMillis()
        }
        DUG.find(text)?.let {
            dug = it.groupValues[1]
            dugAt = System.currentTimeMillis()
        }
    }

    private fun onUnload(entity: Entity) {
        val player = Minecraft.getInstance().player ?: return
        if (entity.customName == null) return
        val mob = mobTag(entity)?.let { nameOf(it) } ?: return
        if (entity.distanceToSqr(player) > KILL_RANGE * KILL_RANGE) return
        kills.addLast(Kill(mob, System.currentTimeMillis()))
        while (kills.size > MAX_KILLS) kills.removeFirst()
    }

    // the sources this drop could have come from
    fun of(item: DropData.Item): List<DropData.Source> {
        val now = System.currentTimeMillis()
        val all = item.from.filter { it.kind != "fishing" || now - seaAt < RECENT_MS }.ifEmpty { item.from }
        if (all.map { it.chance }.distinct().size <= 1) return all
        val killed = all.filter { s -> kills.any { now - it.at < KILL_MS && same(s.mob, it.name) } }
        if (killed.isNotEmpty()) return killed
        for (dyingOnly in listOf(true, false)) {
            val near = nearbyMobs(dyingOnly)
            val around = all.filter { s -> near.any { same(s.mob, it) } }
            if (around.isNotEmpty()) return around
        }
        for (hint in hints(now)) {
            val match = all.filter { same(it.mob, hint) }
            if (match.isNotEmpty()) return match
        }
        return all
    }

    private fun hints(now: Long) = buildList {
        val slayer = BossRate.lastType
        if (slayer != null && (BossRate.questActive || now - BossRate.lastKillAt < RECENT_MS)) {
            add(slayer.boardNames.first() + (BossRate.tier?.let { " $it" } ?: ""))
        }
        if (now - seaAt < RECENT_MS) add(sea)
        if (now - dugAt < RECENT_MS) add(dug)
    }

    private fun nearbyMobs(dyingOnly: Boolean): Set<String> {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return emptySet()
        val level = mc.level ?: return emptySet()
        return level.entitiesForRendering()
            .filter { it.distanceToSqr(player) < NEAR * NEAR }
            .mapNotNull { mobTag(it) }
            .filter { !dyingOnly || it.groupValues[2] == "0" }
            .map { nameOf(it) }
            .toSet()
    }

    // names \\
    private fun same(mob: String, hint: String): Boolean {
        val m = mob.substringBefore(" (").lowercase()
        val h = hint.lowercase()
        return m == h || m.endsWith(" $h")
    }

    private fun mobTag(e: Entity) = e.customName?.string?.replace(Sidebar.COLOR, "")?.let { MOB.find(it) }

    private fun nameOf(m: MatchResult) = m.groupValues[1].trimStart { c -> !c.isLetter() }.replace(LYNX, "Siamese Lynx")
}
