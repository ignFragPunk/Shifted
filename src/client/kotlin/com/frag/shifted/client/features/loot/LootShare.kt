package com.frag.shifted.client.features.loot

import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.features.vampire.BossTracker
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Style
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.phys.Vec3
import java.util.Optional
import kotlin.math.abs
import kotlin.math.hypot

// own drop or loot share drop
object LootShare {

    enum class Share { OWN, SHARED, EITHER }

    // text \\
    private val FAILED = Regex("""^(Your Slayer Quest has been cancelled!|SLAYER QUEST FAILED!)""")
    private val DIANA = Regex("""(Minos Hunter|Minos Champion|Minos Inquisitor|King Minos|Cretan Bull|Stranded Nymph|Gaia Construct|Harpy|Minotaur|Sphinx|Manticore|Siamese Lynx)$""")

    // learning \\
    private const val LEARN_MIN = 5
    private const val LEARN_N = 20
    private const val SEARCH = 2
    private const val LEARN_CAP = 4.0

    private class Learned(val start: Double, val grow: Double, val floor: Double) {
        private val last = ArrayDeque<Double>()

        fun add(v: Double) {
            if (v > SEARCH * start) return
            last.addLast(v)
            if (last.size > LEARN_N) last.removeFirst()
        }

        fun get() = if (last.size < LEARN_MIN) start else maxOf(floor, grow * last.sorted()[last.size - 2])
    }

    private val ownMs = Learned(5_000.0, 1.5, 5_000.0)
    private val shareMs = Learned(5_000.0, 1.5, 5_000.0)
    private val dianaMs = Learned(1_500.0, 1.5, 1_500.0)
    private val tickMs = Learned(150.0, 1.5, 150.0)
    private val flipMs = Learned(2_000.0, 1.5, 1_000.0)
    private val link = Learned(0.6, 2.0, 0.3)
    private val side = Learned(1.5, 1.2, 0.5)
    private val up = Learned(1.0, 1.2, 0.5)

    private class Ground(val at: Long, val pos: Vec3, val name: String, val color: String, val count: Int)
    private class Death(val at: Long, val owner: String, val pos: Vec3, val body: Int) {
        val used = HashMap<String, Int>()
        var settled = false
    }

    private val items = LinkedHashMap<Int, Ground>()
    private val deaths = ArrayList<Death>()
    private val bodies = HashMap<Int, Int>()
    private var failAt = 0L
    private var slainAt = 0L
    private var alive = false
    private var level: ClientLevel? = null

    fun register() {
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!overlay && Location.onHypixel()) onChat(message.string.replace(Sidebar.COLOR, "").trim())
        }
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            val lvl = client.level
            if (lvl != null && Location.onHypixel()) tick(lvl)
        }
    }

    private fun onChat(text: String) {
        val now = System.currentTimeMillis()
        if (FAILED.containsMatchIn(text)) {
            failAt = now
            if (now - slainAt <= flipMs.get()) slainAt = 0L
        }
    }

    private fun tick(lvl: ClientLevel) {
        val now = System.currentTimeMillis()
        if (lvl !== level) {
            level = lvl
            items.clear()
            deaths.clear()
            bodies.clear()
        }
        for (e in lvl.entitiesForRendering()) {
            if (e is ItemEntity && e.id !in items) items[e.id] = Ground(now, e.positionCodec.base, nameOf(e), colorOf(e), e.item.count)
        }
        for ((tag, owner) in BossTracker.owners()) {
            val body = lvl.getEntity(bodies[tag] ?: -1) as? LivingEntity ?: findBody(lvl, tag) ?: continue
            if (body.isDeadOrDying && deaths.none { it.body == body.id }) deaths += Death(now, owner, body.position(), body.id)
        }
        val me = Minecraft.getInstance().player?.name?.string
        for (d in deaths) if (d.owner == me && !d.settled && now - d.at > SEARCH * tickMs.get()) {
            d.settled = true
            learn(d)
        }
        val wasAlive = alive
        alive = BossRate.bossAlive
        if (wasAlive && !alive && now - failAt > flipMs.get()) {
            slainAt = now
            deaths.lastOrNull { it.owner == me && now - it.at <= SEARCH * flipMs.get() }?.let { flipMs.add((now - it.at).toDouble()) }
        }
        val keep = SEARCH * maxOf(ownMs.get(), shareMs.get()) + flipMs.get()
        items.entries.removeIf { now - it.value.at > keep && lvl.getEntity(it.key) == null }
        deaths.removeIf { now - it.at > keep }
        bodies.keys.removeIf { lvl.getEntity(it) == null }
    }

    private fun findBody(lvl: ClientLevel, tagId: Int): LivingEntity? {
        val tag = lvl.getEntity(tagId) ?: return null
        return BossTracker.bodyUnder(lvl, tag)?.also { bodies[tagId] = it.id }
    }

    // slayer drop line
    fun slayer(name: String, color: String, count: Int): Share {
        val now = System.currentTimeMillis()
        val me = Minecraft.getInstance().player?.name?.string
        val mine = deaths.lastOrNull { it.owner == me && now - it.at in 0..ownMs.get().toLong() }
        val shareAgo = now - DropSource.sharedAt
        if (shareAgo > shareMs.get()) {
            deaths.lastOrNull { it.owner == me && now - it.at <= SEARCH * ownMs.get() }?.let { ownMs.add((now - it.at).toDouble()) }
            mine?.let { claim(it, name, color, count) }
            return Share.OWN
        }
        if (deaths.none { it.owner == me && now - it.at <= SEARCH * ownMs.get() }) shareMs.add(shareAgo.toDouble())
        if (mine == null) return if (unseenKill(now, me)) Share.EITHER else Share.SHARED
        return when (claim(mine, name, color, count)) {
            true -> Share.OWN
            false -> Share.SHARED
            null -> Share.EITHER
        }
    }

    // diana drop line
    fun diana(sources: List<DropData.Source>): Share {
        val shareAgo = System.currentTimeMillis() - DropSource.sharedAt
        val diana = sources.filter { DIANA.containsMatchIn(it.mob) }
        if (diana.isEmpty() || diana.any { DropSource.dugRecently(it.mob) }) return Share.OWN
        if (shareAgo <= SEARCH * dianaMs.get()) dianaMs.add(shareAgo.toDouble())
        return if (shareAgo <= dianaMs.get()) Share.SHARED else Share.OWN
    }

    private fun unseenKill(now: Long, me: String?): Boolean {
        val slain = now - slainAt <= ownMs.get() && deaths.none { it.owner == me && slainAt - it.at in 0..flipMs.get().toLong() }
        val hidden = alive && BossTracker.owners().values.none { it == me }
        return slain || hidden
    }

    private fun claim(death: Death, name: String, color: String, count: Int): Boolean? {
        val pile = pile(death) ?: return null
        val key = DropData.key(name)
        val have = pile.filter { same(it, key, color) }.sumOf { it.count }
        val used = death.used["$key|$color"] ?: 0
        if (have > used) { // any left
            death.used["$key|$color"] = used + count
            return true
        }
        if (key.startsWith("enchanted book (") && pile.any { it.name == "enchanted book" }) return null
        return false
    }

    private fun same(g: Ground, key: String, color: String) =
        g.name == key && (g.color.isEmpty() || color.isEmpty() || g.color == color)

    private fun pile(death: Death): List<Ground>? {
        val piles = piles(death, tickMs.get())
        if (piles.isEmpty()) return null
        val others = deaths.filter { it !== death && abs(it.at - death.at) <= 2 * tickMs.get() }
        if (others.isEmpty() && piles.size == 1) return piles[0]
        val near = piles.filter { within(death.pos, centre(it), side.get(), up.get()) }
        if (near.size != 1) return null
        if (others.any { within(it.pos, centre(near[0]), 2 * side.get(), 2 * up.get()) }) return null // theirs too
        return near[0]
    }

    // items of that tick, close ones joined
    private fun piles(death: Death, window: Double): List<List<Ground>> {
        val piles = ArrayList<List<Ground>>()
        for (g in items.values.filter { abs(it.at - death.at) <= window }) {
            val joined = piles.filter { p -> p.any { it.pos.distanceTo(g.pos) < link.get() } }
            piles.removeAll(joined)
            piles += joined.flatten() + g
        }
        return piles
    }

    private fun learn(death: Death) {
        val window = SEARCH * tickMs.get()
        if (deaths.any { it !== death && abs(it.at - death.at) <= window }) return
        val pile = piles(death, window).singleOrNull() ?: return
        val c = centre(pile)
        val s = hypot(death.pos.x - c.x, death.pos.z - c.z)
        val u = abs(death.pos.y - c.y)
        if (s > LEARN_CAP || u > LEARN_CAP) return
        tickMs.add(pile.maxOf { abs(it.at - death.at) }.toDouble())
        link.add(pile.maxOf { it.pos.distanceTo(c) })
        side.add(s)
        up.add(u)
    }

    private fun within(a: Vec3, b: Vec3, h: Double, v: Double) = hypot(a.x - b.x, a.z - b.z) <= h && abs(a.y - b.y) <= v

    private fun centre(pile: List<Ground>) = Vec3(pile.sumOf { it.pos.x } / pile.size, pile.sumOf { it.pos.y } / pile.size, pile.sumOf { it.pos.z } / pile.size)

    private fun nameOf(e: ItemEntity) = DropData.key(DropData.book(e.item.hoverName.string))

    // the name's color code
    private fun colorOf(e: ItemEntity): String {
        var code = ""
        e.item.hoverName.visit<Unit>({ style, piece ->
            if (code.isEmpty() && piece.isNotBlank()) code = DropChance.code(style)
            Optional.empty()
        }, Style.EMPTY)
        return code
    }
}