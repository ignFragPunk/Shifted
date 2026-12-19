package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.ceil

// damage on someone else's boss for loot share
// ts took more than 100 tests to verify and calculate hits accurately, again thanks hypixel
object Assist {

    // constants \\
    private const val AGGRO = 0.05 // 5% for aggro
    private const val SHARE = 0.10 // 10% for loot share
    private const val RANGE = 30
    private const val NEAR = 3.0
    private const val MIN = 10.0
    private const val VALUES = 6
    private const val DRIFT = 16.0
    private const val RISE = 4.0 // players walking in, leggings give +1 or +2 each
    private const val REACH = 3.6 // 3 block hits, but the sound is rounded and late
    private const val NOT_ME = 1.0
    private val NUMBER = Regex("""[^\w-]{0,2}(\d[\d,]*)\W{0,2}""")

    // timings \\
    private const val MAX_CLICK = 12L
    private const val COOLDOWN_TICKS = 9L
    private const val WAIT_TICKS = 10L
    private const val DROP_TICKS = 2L
    private const val RTT_SAMPLES = 8
    private const val SLACK = 30L
    private const val LATE = 100L
    private const val TICK_MS = 50L
    private const val TRAIL = 8 // ticks of where you and the bosses were

    // state \\
    private class Pop(val boss: Int, val value: Double, val tick: Long, val ms: Long)
    private class Click(val tick: Long, val ms: Long, val weapon: String)
    private class Drop(val boss: Int, val amount: Double, val dead: Boolean, val tick: Long)
    private class Sound(val boss: Int, val tick: Long, val ms: Long, val pos: Vec3, val hurt: Boolean, val foreign: Boolean)
    private class Hit(val boss: Int, val pop: Pop, val value: Double, val weapon: String, val kill: Boolean) {
        val others = ArrayList<Pop>()
        val taps = ArrayList<Long>()
    }

    private val health = HashMap<Int, Float>()
    private val clicks = HashMap<Int, ArrayDeque<Click>>()
    private val stakeTick = HashMap<Int, Long>()
    private val pops = ArrayList<Pop>()
    private val seen = ArrayList<Pop>() // every number near a boss
    private val history = HashMap<Int, ArrayDeque<Click>>() // your boss clicks
    private val waiting = ArrayList<Hit>()
    private val closed = HashMap<Int, ArrayList<Hit>>()
    private val drops = ArrayList<Drop>()
    private val sounds = ArrayList<Sound>() // boss hurts and swings at bosses, in order
    private val boxes = HashMap<Int, ArrayDeque<AABB>>()
    private val path = ArrayDeque<Vec3>()
    private val dealt = HashMap<Int, Double>()
    private val hits = HashMap<Int, Int>()
    private val landedTick = HashMap<Int, Long>()
    private val rtt = ArrayDeque<Long>()
    private val ping = ArrayDeque<Long>()
    private val probeSeen = ArrayList<Pop>()
    private var probeId = -1
    private var probeAt = 0L
    private var probeMs = 0L
    private var probeDone = -100L
    private var clickAt = -100L

    fun probe(target: Entity) {
        val tick = BossTracker.serverTick
        val quiet = tick - clickAt > MAX_CLICK
        clickAt = tick
        if (!quiet || target !is LivingEntity || target is ArmorStand || target.hurtTime > 0) return
        val lvl = Minecraft.getInstance().level ?: return
        val me = Minecraft.getInstance().player ?: return
        if (probeId != -1 || tick - probeDone < COOLDOWN_TICKS) return
        val boss = BossTracker.bosses.any { b -> lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) } == target }
        if (!boss && lvl.players().any { it !== me && it !== target && it.uuid.version() == 4 && it.distanceToSqr(target) < 64.0 }) return
        probeId = target.id
        probeAt = tick
        probeMs = System.currentTimeMillis()
        probeSeen.clear()
    }

    fun click(boss: Int, weapon: String) {
        if ((BossTracker.bosses.firstOrNull { it.id == boss }?.mechanics?.get("MANIA") ?: 0.0) > 0.6) return
        val tick = BossTracker.serverTick
        val c = Click(tick, System.currentTimeMillis(), weapon)
        clicks.getOrPut(boss) { ArrayDeque() }.addLast(c)
        history.getOrPut(boss) { ArrayDeque() }.addLast(c)
        if ("Stake" in weapon) stakeTick[boss] = tick
    }

    // damage numbers are armorstands btw
    fun onName(id: Int, text: String) {
        val value = NUMBER.matchEntire(text)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return
        val lvl = Minecraft.getInstance().level ?: return
        val stand = lvl.getEntity(id)?.takeIf { it.tickCount <= 2 } ?: return
        val now = System.currentTimeMillis()
        val tick = BossTracker.serverTick
        val mob = if (probeId != -1) lvl.getEntity(probeId) else null
        if (value >= MIN && mob != null && mob.boundingBox.center.distanceToSqr(stand.position()) <= NEAR * NEAR) {
            probeSeen += Pop(probeId, value, tick, now)
        }
        if (clicks.isEmpty()) return
        val (b, body) = BossTracker.bosses.filter { it.id in clicks }
            .mapNotNull { b -> lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) }?.let { b to it } }
            .minByOrNull { it.second.boundingBox.center.distanceToSqr(stand.position()) } ?: return
        if (value < MIN || body.boundingBox.center.distanceToSqr(stand.position()) > NEAR * NEAR) return
        val pop = Pop(b.id, value, tick, now)
        seen += pop
        if (b.hp > 0.0 && value > b.hp && tick - (stakeTick[b.id] ?: -100L) > MAX_CLICK) return // someone else's stake
        pops += pop
    }

    // boss hurts and swings at bosses, to tell who landed a number
    fun onSound(sound: SoundEvent, pos: Vec3) {
        if (clicks.isEmpty()) return
        val hurt = sound.location() == SoundEvents.PLAYER_HURT.location()
        if (!hurt && sound.location() != SoundEvents.PLAYER_ATTACK_WEAK.location()) return
        val lvl = Minecraft.getInstance().level ?: return
        val boss = if (hurt) {
            // a boss's hurt sound packet plays inside it, nearer it than any player
            boxes.entries.firstOrNull { (_, trail) ->
                val box = trail.last()
                box.inflate(0.2).contains(pos) && lvl.players().none { it.uuid.version() == 4 && it.boundingBox.center.distanceToSqr(pos) < box.center.distanceToSqr(pos) }
            }
        } else {
            // in reach of where the boss was, knockback moves it before the sound comes
            boxes.entries.filter { (_, trail) -> trail.any { it.distanceToSqr(pos) <= REACH * REACH } }.minByOrNull { it.value.last().distanceToSqr(pos) }
        } ?: return
        val foreign = path.isNotEmpty() && path.none { it.distanceToSqr(pos) < NOT_ME * NOT_ME }
        sounds += Sound(boss.key, BossTracker.serverTick, System.currentTimeMillis(), pos, hurt, foreign)
    }

    fun tick() {
        val lvl = Minecraft.getInstance().level ?: return
        val me = Minecraft.getInstance().player ?: return
        val tick = BossTracker.serverTick
        path.keep(me.position(), TRAIL)
        // a probe counts only if its number landed alone
        if (probeId != -1 && tick - probeAt > MAX_CLICK + COOLDOWN_TICKS) {
            val first = probeSeen.firstOrNull()
            if (first != null && probeSeen.none { it !== first && it.tick - first.tick < COOLDOWN_TICKS }) {
                val dt = first.tick - probeAt
                if (dt in 1L..MAX_CLICK) {
                    rtt.keep(dt, RTT_SAMPLES)
                    ping.keep(first.ms - probeMs, RTT_SAMPLES)
                }
                probeDone = tick
            }
            probeId = -1
        }
        for (b in BossTracker.bosses) {
            val body = lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) } ?: continue
            boxes.getOrPut(b.id) { ArrayDeque() }.keep(body.boundingBox, TRAIL)
            val prev = health.put(b.id, body.health) ?: continue
            val amount = (prev - body.health).toDouble()
            if (amount > 0.5) drops += Drop(b.id, amount, body.health <= 0f, tick)
        }
        health.keys.retainAll(BossTracker.owners().keys)
        boxes.keys.retainAll(BossTracker.owners().keys)

        val base = rtt.takeIf { it.size >= 3 }?.sorted()?.let { it[(it.size - 1) / 4] }
        val floor = ping.takeIf { it.size >= 3 }?.sorted()?.let { it[it.size / 4] - SLACK - TICK_MS } ?: 0L
        val hiP = if (base != null) (base + 4L).coerceIn(5L, MAX_CLICK) else MAX_CLICK
        val used = HashSet<Drop>()
        for (d in drops) {
            val q = clicks[d.boss] ?: continue
            val near = pops.filter { it.boss == d.boss && d.tick - it.tick in -DROP_TICKS..WAIT_TICKS }
            // the number is the drop, or that tick's numbers add up to it
            // also a kill number is the stake hit, never smaller than the hp that was left
            val explained = near.filter { p -> (d.dead && p.value >= d.amount - 1.0) || abs(p.value - d.amount) <= 1.0 || abs(near.filter { it.tick == p.tick }.sumOf { it.value } - d.amount) <= 1.0 }
            val mine = explained.filter { p -> !foreign(p) && q.any { inTime(it, p, d, floor, hiP) && (d.dead || canDeal(d.boss, it.weapon, p.value, p.ms)) } }
            val first = mine.minByOrNull { it.tick } ?: continue
            val at = first.tick
            if (at - (landedTick[d.boss] ?: -100L) < COOLDOWN_TICKS) continue
            val weapon = q.last { inTime(it, first, d, floor, hiP) }.weapon
            q.removeIf { first.ms - it.ms >= floor }
            // two numbers at once the sound couldn't split, one is yours, so we take the smallest one here
            val value = minOf(mine.filter { it.tick == at }.minOf { it.value }, d.amount)
            dealt.merge(d.boss, value, Double::plus)
            hits.merge(d.boss, 1, Int::plus)
            waiting += Hit(d.boss, first, value, weapon, d.dead)
            landedTick[d.boss] = at
            used += d
            pops.removeIf { it.boss == d.boss && it.tick <= maxOf(at, d.tick) }
        }
        waiting.removeIf { h ->
            if (tick - h.pop.tick <= COOLDOWN_TICKS) return@removeIf false
            h.others += seen.filter { it !== h.pop && it.boss == h.boss && abs(it.tick - h.pop.tick) < COOLDOWN_TICKS && canDeal(h.boss, h.weapon, it.value, h.pop.ms) }
            h.taps += history[h.boss].orEmpty().map { it.ms }.filter { it in h.pop.ms - (MAX_CLICK + COOLDOWN_TICKS) * TICK_MS..h.pop.ms + COOLDOWN_TICKS * TICK_MS }
            closed.getOrPut(h.boss) { ArrayList() } += h
            true
        }
        drops.removeIf { it in used || tick - it.tick > DROP_TICKS }
        pops.removeIf { tick - it.tick > WAIT_TICKS }
        seen.removeIf { tick - it.tick > 2 * COOLDOWN_TICKS + WAIT_TICKS }
        sounds.removeIf { tick - it.tick > 2 * WAIT_TICKS }
        clicks.values.removeIf { q -> q.removeIf { tick - it.tick > MAX_CLICK + WAIT_TICKS }; q.isEmpty() }
        history.values.removeIf { q -> q.removeIf { tick - it.tick > 2 * (MAX_CLICK + COOLDOWN_TICKS) }; q.isEmpty() }
    }

    fun clear() {
        clicks.clear()
        stakeTick.clear()
        pops.clear()
        drops.clear()
        dealt.clear()
        hits.clear()
        health.clear()
        landedTick.clear()
        seen.clear()
        waiting.clear()
        history.clear()
        closed.clear()
        sounds.clear()
        boxes.clear()
        path.clear()
        probeSeen.clear()
        probeId = -1
        probeDone = -100L
        probeMs = 0L
    }

    fun hits(id: Int) = hits[id] ?: 0

    private fun inTime(c: Click, p: Pop, d: Drop, floor: Long, hiP: Long) =
        p.ms - c.ms >= floor && p.tick - c.tick in 0..hiP && d.tick - c.tick in 0..MAX_CLICK

    // the swings right after the boss hurt landed numbers, one each in order
    // one a block from everywhere you just were isn't yours
    private fun foreign(p: Pop): Boolean {
        val heard = sounds.filter { it.boss == p.boss }
        val hurt = heard.lastOrNull { it.hurt && abs(it.ms - p.ms) <= TICK_MS }
        val swings = if (hurt != null) heard.drop(heard.indexOf(hurt) + 1).filter { !it.hurt && it.tick == hurt.tick }
        else heard.filter { !it.hurt && it.ms - p.ms in -2 * TICK_MS..TICK_MS }
        val each = swings.filterIndexed { i, s -> i == 0 || s.pos != swings[i - 1].pos } // stacked copies of one swing
        val numbers = seen.filter { it.boss == p.boss && it.tick == p.tick }
        if (hurt != null && numbers.size > 1 && each.size == numbers.size) return each[numbers.indexOf(p)].foreign
        return each.isNotEmpty() && each.all { it.foreign }
    }

    private fun <T> ArrayDeque<T>.keep(item: T, max: Int) {
        if (size >= max) removeFirst()
        addLast(item)
    }

    private fun band(): LongRange? {
        val p = ping.takeIf { it.size >= 3 }?.sorted() ?: return null
        return p[p.size / 4] - SLACK..p[p.size / 2] + LATE
    }

    private fun fits(p: Pop, taps: List<Long>, band: LongRange) = taps.any { p.ms - it in band }

    private fun timingSure(h: Hit, band: LongRange) = fits(h.pop, h.taps, band) && h.others.none { fits(it, h.taps, band) }

    // a number you surely dealt earlier with that weapon here, anything until one is known
    // learned in order, a sure hit only teaches its number if it fits the ones before it
    private fun canDeal(boss: Int, weapon: String, value: Double, before: Long): Boolean {
        val band = band() ?: return true
        val known = ArrayList<Double>()
        val stake = "Stake" in weapon
        for (h in closed[boss].orEmpty()) {
            if (h.weapon != weapon || h.kill || h.pop.ms >= before || !timingSure(h, band)) continue
            if (known.isEmpty() || matches(h.value, known.takeLast(VALUES), stake)) known += h.value
        }
        return known.isEmpty() || matches(value, known.takeLast(VALUES), stake)
    }

    // a bit under a known number when buffs end, a bit over when players come near, stakes double after a stake kill
    private fun matches(value: Double, known: List<Double>, stake: Boolean) = known.any { value in it - DRIFT..it + RISE || stake && (value / 2 in it - DRIFT..it + RISE || value in it / 2 - DRIFT..it / 2 + RISE) }

    // your stake kill will 100% secure lootshare
    private fun staked(id: Int): Boolean {
        val band = band() ?: return false
        return closed[id].orEmpty().any { it.kill && "Stake" in it.weapon && timingSure(it, band) }
    }

    private fun sure(id: Int): Double {
        val band = band() ?: return 0.0
        return closed[id].orEmpty().filter { !it.kill && timingSure(it, band) && canDeal(id, it.weapon, it.value, it.pop.ms) }.sumOf { it.value }
    }

    fun aggroed(b: BossTracker.Boss): Boolean {
        val done = dealt[b.id] ?: return false
        val max = b.maxHp ?: return false
        return done >= AGGRO * max
    }

    fun parts(b: BossTracker.Boss, dist: Float): List<Pair<String, Int>> {
        val done = dealt[b.id]?.takeIf { it > 0 } ?: return emptyList()
        val max = b.maxHp ?: return emptyList()
        val left = ceil((SHARE * max - done) / (done / hits.getValue(b.id))).toInt()
        val share = when {
            staked(b.id) || sure(b.id) >= SHARE * max -> listOf("Lootshare " to Theme.HUD_TEXT, "✔" to Theme.READY)
            left <= 0 -> listOf("Lootshare " to Theme.HUD_TEXT, "checking" to Theme.HUD_HINT)
            else -> listOf("Lootshare $left" to Theme.HUD_TEXT)
        }
        return if (dist > RANGE) share + listOf(" · " to Theme.HUD_HINT, "get within $RANGE" to Theme.HUD_HINT) else share
    }

    fun progress(b: BossTracker.Boss): Float? {
        val done = dealt[b.id]?.takeIf { it > 0 } ?: return null
        val max = b.maxHp ?: return null
        return (done / (SHARE * max)).toFloat().coerceAtMost(1f)
    }

    fun done(b: BossTracker.Boss): Boolean {
        if (staked(b.id)) return true
        val max = b.maxHp ?: return false
        return sure(b.id) >= SHARE * max
    }
}