package com.frag.shifted.client.features.loot

import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.features.slayers.Slayer
import com.frag.shifted.client.features.slayers.Sven
import com.frag.shifted.client.utils.Chat
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import kotlin.math.abs

// which mob a drop came from
object DropSource {

    // text \\
    private val DUG = Regex("""^\s*(?:[A-Z][a-z]+(?: [A-Z][a-z]+)?! )?You dug out an? (.+?)!""")
    private val MOB = Regex("""^\[Lv\d+]\s+(.+?)\s+([\d,.]+[kKmMbB]?)/[\d,.]+[kKmMbB]?❤""")
    private val LYNX = Regex("""\b(?:Bagheera|Azrael)\b""")

    private const val RECENT_MS = 90_000L
    private const val KILL_MS = 3_000L
    private const val KILL_RANGE = 30.0
    private const val NEAR = 16.0
    private const val MAX_KILLS = 20
    private const val SHARE_MS = 5_000L
    private const val OWNER_MS = 600_000L

    private val LOOT_SHARE = Regex("""^LOOT SHARE!? You received loot for assisting (\w+)!""")
    private val OWNER = Regex("""^(\w+)'s SLAYER BOSS$""")
    private val TIER = Regex("""\b(I|II|III|IV|V)\b""")
    private val TIER_END = Regex(""" (I|II|III|IV|V)$""")

    private class Kill(val name: String, val at: Long)

    private val kills = ArrayDeque<Kill>()
    private val digs = ArrayDeque<Kill>()
    private var sea = ""
    private var seaAt = 0L
    private class Boss(val mob: String, val at: Long)
    private val owners = HashMap<String, Boss>()
    private var sharedFrom = ""
    var sharedAt = 0L
        private set
    private var scan = 0
    var lastHit = -1 // last mob that got hit

    fun register() {
        Chat.onMessage { chat(it.trim()) }
        ClientEntityEvents.ENTITY_UNLOAD.register { entity, _ -> unload(entity) }
        ClientTickEvents.END_CLIENT_TICK.register { if (++scan % 10 == 0 && Location.onHypixel()) findOwners() }
    }

    private fun chat(text: String) {
        DropData.seaCreature(text)?.let {
            sea = it
            seaAt = System.currentTimeMillis()
        }
        DUG.find(text)?.let {
            digs.addLast(Kill(it.groupValues[1], System.currentTimeMillis()))
            while (digs.size > MAX_KILLS) digs.removeFirst()
        }
        LOOT_SHARE.find(text)?.let {
            sharedFrom = it.groupValues[1]
            sharedAt = System.currentTimeMillis()
        }
    }

    private fun unload(entity: Entity) {
        val player = Minecraft.getInstance().player ?: return
        if (entity.customName == null) return
        val mob = tag(entity)?.let { name(it) } ?: return
        if (entity.distanceToSqr(player) > KILL_RANGE * KILL_RANGE) return
        kills.addLast(Kill(mob, System.currentTimeMillis()))
        while (kills.size > MAX_KILLS) kills.removeFirst()
    }

    // the sources this drop could have come from
    fun of(item: DropData.Item, slayer: Boolean): List<DropData.Source> {
        val now = System.currentTimeMillis()
        val from = item.from.filter { slayer == (Slayer.fromBoard(it.mob) != null) }.ifEmpty { item.from }
        val all = from.filter { it.kind != "fishing" || now - seaAt < RECENT_MS }.ifEmpty { from }
        if (all.map { it.chance }.distinct().size <= 1) return all
        // the drop line comes right after the last hit, before the death
        val hit = { e: LivingEntity -> !slayer && e.hurtTime > 7 && !e.isDeadOrDying }
        for (mobs in listOf(named { it.id == lastHit && hit(it) }, named(hit), named { it.isDeadOrDying })) {
            all.filter { s -> mobs.any { same(s.mob, it) } }.let { if (it.isNotEmpty()) return it }
        }
        val recent = kills.filter { now - it.at < KILL_MS }
        recent.lastOrNull { k -> all.any { same(it.mob, k.name) } }?.let { last ->
            val killed = all.filter { s -> recent.any { last.at - it.at < 300L && same(s.mob, it.name) } }
            if (killed.isNotEmpty()) return killed
        }
        for (dyingOnly in listOf(true, false)) {
            val near = nearby(dyingOnly)
            val around = all.filter { s -> near.any { same(s.mob, it) } }
            if (around.isNotEmpty()) return around
        }
        shared(now)?.let { boss ->
            var match = all.filter { same(it.mob, boss) }.ifEmpty { all.filter { sameSlayer(it.mob, boss) } }
            if (owners[sharedFrom]?.mob == "Sven Packmaster") match = match.filter { !it.mob.endsWith(" V") }.ifEmpty { match }
            if (match.isNotEmpty()) return match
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
        digs.lastOrNull()?.let { if (now - it.at < RECENT_MS) add(it.name) }
    }

    private fun shared(now: Long): String? {
        if (now - sharedAt > SHARE_MS) return null
        return owners[sharedFrom]?.mob ?: BossRate.lastType?.boardNames?.first()
    }

    fun dug(mob: String): Boolean {
        val now = System.currentTimeMillis()
        return digs.any { now - it.at < RECENT_MS && same(mob, it.name) }
    }

    private fun findOwners() {
        val level = Minecraft.getInstance().level ?: return
        val now = System.currentTimeMillis()
        val stands = level.entitiesForRendering().filterIsInstance<ArmorStand>()
        for (tag in stands) {
            val owner = OWNER.find(text(tag))?.groupValues?.get(1) ?: continue
            val mob = stands.firstNotNullOfOrNull { s ->
                if (abs(s.x - tag.x) > 0.6 || abs(s.z - tag.z) > 0.6 || abs(s.y - tag.y) > 1.5) null else boss(text(s))
            } ?: continue
            owners[owner] = Boss(mob, now)
        }
        owners.values.removeIf { now - it.at > OWNER_MS }
    }

    private fun boss(name: String): String? {
        if (name.contains(Sven.SOUL)) return "Sven Packmaster V"
        val base = Slayer.fromBoard(name)?.boardNames?.first() ?: return null
        val tier = TIER.find(name.substringAfter(base))?.value ?: return base
        return "$base $tier"
    }

    private fun text(e: Entity) = e.customName?.string?.replace(Sidebar.COLOR, "")?.trim() ?: ""

    private fun nearby(dyingOnly: Boolean): Set<String> {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return emptySet()
        val level = mc.level ?: return emptySet()
        return level.entitiesForRendering()
            .filter { it.distanceToSqr(player) < NEAR * NEAR }
            .mapNotNull { tag(it) }
            .filter { !dyingOnly || it.groupValues[2] == "0" }
            .map { name(it) }
            .toSet()
    }

    // names of the mobs that match
    private fun named(match: (LivingEntity) -> Boolean): Set<String> {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return emptySet()
        val level = mc.level ?: return emptySet()
        val tags = level.entitiesForRendering().filter { it is ArmorStand && tag(it) != null }
        return level.entitiesForRendering()
            .filter { it is LivingEntity && it !is ArmorStand && match(it) && it.distanceToSqr(player) < KILL_RANGE * KILL_RANGE }
            .mapNotNull { body -> tags.firstOrNull { abs(it.x - body.x) < 0.6 && abs(it.z - body.z) < 0.6 && it.y - body.y in 0.0..3.5 } } // eman is tall
            .map { name(tag(it)!!) }
            .toSet()
    }

    // names \\
    private fun same(mob: String, hint: String): Boolean {
        val m = mob.substringBefore(" (").lowercase()
        val h = hint.lowercase()
        return m == h || m.endsWith(" $h")
    }

    private fun sameSlayer(mob: String, hint: String) =
        same(mob.substringBefore(" (").replace(TIER_END, ""), hint.replace(TIER_END, ""))

    private fun tag(e: Entity) = e.customName?.string?.replace(Sidebar.COLOR, "")?.let { MOB.find(it) }

    private fun name(m: MatchResult) = m.groupValues[1].trimStart { c -> !c.isLetter() }.replace(LYNX, "Siamese Lynx")
}
