package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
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
// ts took more than 200 tests to verify and calculate hits accurately, again thanks hypixel
object Assist {

    // constants \\
    private const val AGGRO = 0.05 // 5% for aggro
    private const val SHARE = 0.10 // 10% for loot share
    private const val RANGE = 30
    private const val NEAR = 3.0
    private const val CROWD = 6.0 // players this close to a boss can hit it, assuming it was from a knockback
    private const val MIN = 10.0
    private const val VALUES = 6
    private const val DRIFT = 16.0
    private const val RISE = 4.0 // leggings give +1 or +2 each
    private const val REACH = 3.6 // 3 block hits, and the sound is rounded but late
    private const val NOT_ME = 1.0
    private val NUMBER = Regex("""[^\w-]{0,2}(\d[\d,]*)\W{0,2}""")

    // timings \\
    private const val MAX_CLICK = 12L
    private const val COOLDOWN_TICKS = 10L
    private const val WAIT_TICKS = 10L
    private const val DROP_TICKS = 2L
    private const val RTT_SAMPLES = 8
    private const val SLACK = 45L
    private const val LATE = 100L
    private const val TICK_MS = 50L
    private const val TRAIL = 8 // ticks of where you and the bosses were
    private const val SPOTS = 20 // ticks of exactly where you were, your swing sound comes back later

    // state \\
    private class Pop(val boss: Int, val value: Double, val tick: Long, val ms: Long)
    private class Click(val tick: Long, val ms: Long, val weapon: String)
    private class Drop(val boss: Int, val amount: Double, val dead: Boolean, val tick: Long)
    private class Sound(val boss: Int, val tick: Long, val ms: Long, val pos: Vec3, val hurt: Boolean, val foreign: Boolean, val door: Boolean, val exact: Boolean) {
        val swing: Boolean get() = !hurt && !door
    }
    private class Hit(val boss: Int, val pop: Pop, val value: Double, val weapon: String, val kill: Boolean) {
        val others = ArrayList<Pop>()
        val taps = ArrayList<Long>()
        var near = 0 // other players in reach when it landed
    }

    private val health = HashMap<Int, Float>()
    private val clicks = HashMap<Int, ArrayDeque<Click>>()
    private val stakeTick = HashMap<Int, Long>()
    private val killed = HashSet<Int>() // the boss you staked
    private val secured = HashSet<Int>() // proven stays proven
    private val pops = ArrayList<Pop>()
    private val seen = ArrayList<Pop>() // every number near a boss
    private val named = LinkedHashSet<Int>()
    private val history = HashMap<Int, ArrayDeque<Click>>() // your boss clicks
    private val waiting = ArrayList<Hit>()
    private val closed = HashMap<Int, ArrayList<Hit>>()
    private val drops = ArrayList<Drop>()
    private val sounds = ArrayList<Sound>() // boss hurts and swings at bosses, in order
    private val boxes = HashMap<Int, ArrayDeque<AABB>>()
    private val path = ArrayDeque<Vec3>()
    private val spots = ArrayDeque<Vec3>() // every spot you sent, the server plays your swing on it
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
    fun nametag(id: Int, text: String) {
        val value = NUMBER.matchEntire(text)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return
        val lvl = Minecraft.getInstance().level ?: return
        val stand = lvl.getEntity(id)?.takeIf { it.tickCount <= 2 } ?: return
        // the name can come twice, from the packet and the 1s re-read
        if (!named.add(id)) return
        if (named.size > 64) named.remove(named.first())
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
    fun sound(sound: SoundEvent, pos: Vec3) {
        if (clicks.isEmpty()) return
        val hurt = sound.location() == SoundEvents.PLAYER_HURT.location()
        val door = sound.location() == SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR.location()
        if (!hurt && !door && sound.location() != SoundEvents.PLAYER_ATTACK_WEAK.location()) return
        val lvl = Minecraft.getInstance().level ?: return
        val boss = when {
            // stake kill sound, plays on the body block
            door -> boxes.entries.filter { (_, trail) -> trail.last().inflate(1.0).contains(pos) }.minByOrNull { it.value.last().center.distanceToSqr(pos) }
            // a boss's hurt sound packet plays inside that body block, closer to it than any player
            hurt -> boxes.entries.firstOrNull { (_, trail) ->
                val box = trail.last()
                box.inflate(0.2).contains(pos) && lvl.players().none { it.uuid.version() == 4 && it.boundingBox.center.distanceToSqr(pos) < box.center.distanceToSqr(pos) }
            }
            // in reach of where the boss was, knockback moves it before the sound comes
            else -> boxes.entries.filter { (_, trail) -> trail.any { it.distanceToSqr(pos) <= REACH * REACH } }.minByOrNull { it.value.last().distanceToSqr(pos) }
        } ?: return
        val foreign = path.isNotEmpty() && path.none { it.distanceToSqr(pos) < NOT_ME * NOT_ME }
        // your swing plays on the exact spot you sent, to 1/8 block
        val cell = { v: Vec3 -> Triple((v.x * 8).toInt(), (v.y * 8).toInt(), (v.z * 8).toInt()) }
        val exact = spots.any { cell(it) == cell(pos) }
        sounds += Sound(boss.key, BossTracker.serverTick, System.currentTimeMillis(), pos, hurt, foreign, door, exact)
    }

    fun tick() {
        val lvl = Minecraft.getInstance().level ?: return
        val me = Minecraft.getInstance().player ?: return
        val tick = BossTracker.serverTick
        // ping from last time, so a restart doesn't wait for new probes
        if (ping.isEmpty()) ConfManager.account.ping.takeLast(RTT_SAMPLES).forEach { ping.addLast(it) }
        if (rtt.isEmpty()) ConfManager.account.rtt.takeLast(RTT_SAMPLES).forEach { rtt.addLast(it) }
        path.keep(me.position(), TRAIL)
        spots.keep(me.position(), SPOTS)
        // a probe counts only if its number landed alone
        if (probeId != -1 && tick - probeAt > MAX_CLICK + COOLDOWN_TICKS) {
            val first = probeSeen.firstOrNull()
            if (first != null && probeSeen.none { it !== first && it.tick - first.tick < COOLDOWN_TICKS }) {
                val dt = first.tick - probeAt
                if (dt in 1L..MAX_CLICK) {
                    rtt.keep(dt, RTT_SAMPLES)
                    ping.keep(first.ms - probeMs, RTT_SAMPLES)
                    ConfManager.account.ping = ArrayList(ping)
                    ConfManager.account.rtt = ArrayList(rtt)
                    ConfManager.saveAccount()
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
            // the stake kill can happen right after another number, so no click or cooldown check for it
            if (d.dead) seen.firstOrNull { p -> p.boss == d.boss && p.value >= d.amount - 1.0 && killer(p) && history[d.boss].orEmpty().any { "Stake" in it.weapon && p.tick - it.tick in 0..MAX_CLICK } }?.let { killed += d.boss }
            val q = clicks[d.boss] ?: continue
            val near = pops.filter { it.boss == d.boss && d.tick - it.tick in -DROP_TICKS..WAIT_TICKS }
            // the number is the drop, or numbers a tick apart add up to it, they can share one hp drop
            // also a kill number is the stake hit, it shouldn't be smaller than the hp that was left
            val explained = near.filter { p -> (d.dead && p.value >= d.amount - 1.0) || abs(p.value - d.amount) <= 1.0 || abs(near.filter { abs(it.tick - p.tick) <= 1 }.sumOf { it.value } - d.amount) <= 1.0 }
            val mine = explained.filter { p -> (if (d.dead) killer(p) else !foreign(p)) && q.any { timed(it, p, d, floor, hiP) && (d.dead || deal(d.boss, it.weapon, p.value, p.ms)) } } // the kill is a stake
            // a number too soon after your last hit probably isn't yours, so it can't block a later one
            val first = mine.filter { it.tick - (landedTick[d.boss] ?: -100L) >= COOLDOWN_TICKS }.minByOrNull { it.tick } ?: continue
            val at = first.tick
            val weapon = q.last { timed(it, first, d, floor, hiP) }.weapon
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
            val box = boxes[h.boss]?.lastOrNull()
            val near = if (box == null) 99 else lvl.players().count { it !== me && it.uuid.version() == 4 && it.position().distanceToSqr(box.center) < CROWD * CROWD }
            val taps = history[h.boss].orEmpty().map { it.ms }.filter { it in h.pop.ms - (MAX_CLICK + COOLDOWN_TICKS) * TICK_MS..h.pop.ms + COOLDOWN_TICKS * TICK_MS }
            val fit = band()?.let { fits(h.pop, taps, it) } == true
            // no need to wait if 1 player in reach and your click fits, else the next number can be yours
            if (tick - h.pop.tick <= COOLDOWN_TICKS && (near > 1 || !fit)) return@removeIf false
            h.near = near
            h.others += seen.filter { it !== h.pop && it.boss == h.boss && abs(it.tick - h.pop.tick) < COOLDOWN_TICKS && deal(h.boss, h.weapon, it.value, h.pop.ms) }
            h.taps += taps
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
        killed.clear()
        secured.clear()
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
        spots.clear()
        probeSeen.clear()
        probeId = -1
        probeDone = -100L
        probeMs = 0L
    }

    fun hits(id: Int) = hits[id] ?: 0

    private fun timed(c: Click, p: Pop, d: Drop, floor: Long, hiP: Long) =
        p.ms - c.ms >= floor && p.tick - c.tick in 0..hiP && d.tick - c.tick in 0..MAX_CLICK

    // the swings right after the boss hurt landed numbers, one each in order
    // one a block from everywhere you just were isn't yours
    private fun foreign(p: Pop): Boolean {
        val heard = sounds.filter { it.boss == p.boss }
        // a hurt goes with the number nearest it, a number a tick later can't take it
        val hurt = heard.lastOrNull { h -> h.hurt && abs(h.ms - p.ms) <= TICK_MS && seen.none { it !== p && it.boss == p.boss && abs(it.ms - h.ms) < abs(p.ms - h.ms) } }
        val swings = if (hurt != null) heard.drop(heard.indexOf(hurt) + 1).filter { it.swing && it.tick == hurt.tick }
        else heard.filter { it.swing && it.ms - p.ms in -2 * TICK_MS..TICK_MS }
        val each = swings.filterIndexed { i, s -> i == 0 || s.pos != swings[i - 1].pos } // stacked copies of one swing
        val numbers = seen.filter { it.boss == p.boss && it.tick == p.tick }
        // 2 numbers in a tick, the swing order lies sometimes, the exact hp drop decides which one is yours
        return each.isNotEmpty() && each.all { it.foreign }
    }

    // a stake kill comes in one go: door, number, death, xp at the killer, then the killer's swing, nothing in between
    // only the one who staked hears the door, no door = not your stake
    private fun killer(p: Pop): Boolean {
        val door = sounds.lastOrNull { it.door && it.boss == p.boss && p.ms - it.ms in -TICK_MS..3 * TICK_MS } ?: return false
        return sounds.drop(sounds.indexOf(door) + 1).firstOrNull { it.swing }?.exact ?: true // door alone = you staked
    }
    private fun <T> ArrayDeque<T>.keep(item: T, max: Int) {
        if (size >= max) removeFirst()
        addLast(item)
    }

    private fun band(): LongRange? {
        val p = ping.sorted().takeIf { it.isNotEmpty() } ?: return null
        if (p.size < 3) return p.first() - LATE..p.last() + LATE // 1 or 2 probes, wider till we know more
        return p[p.size / 4] - SLACK..p[p.size / 2] + LATE
    }

    private fun fits(p: Pop, taps: List<Long>, band: LongRange) = taps.any { p.ms - it in band }

    private fun sure(h: Hit, band: LongRange) = fits(h.pop, h.taps, band) && h.others.none { fits(it, h.taps, band) }

    // a number you surely dealt earlier with that weapon here, anything until one is known
    // learned in order, a sure hit only teaches its number if it fits the ones before it
    private fun deal(boss: Int, weapon: String, value: Double, before: Long): Boolean {
        val band = band() ?: return true
        val known = ArrayList<Double>()
        val stake = "Stake" in weapon
        for (h in closed[boss].orEmpty()) {
            if (h.weapon != weapon || h.kill || h.pop.ms >= before || !sure(h, band)) continue
            if (known.isEmpty() || matches(h.value, known.takeLast(VALUES), stake)) known += h.value
        }
        return known.isEmpty() || matches(value, known.takeLast(VALUES), stake)
    }

    // a bit under a known number when buffs end, a bit over when players come near, and stakes double after a stake kill
    private fun matches(value: Double, known: List<Double>, stake: Boolean) = known.any { value in it - DRIFT..it + RISE || stake && (value / 2 in it - DRIFT..it + RISE || value in it / 2 - DRIFT..it / 2 + RISE) }

    // your stake kill will 100% secure lootshare
    private fun staked(id: Int) = id in killed

    private fun sure(id: Int): Double {
        val band = band() ?: return 0.0
        val last = HashMap<String, Double>() // your last proven number per weapon
        var sum = 0.0
        for (h in closed[id].orEmpty()) {
            if (h.kill || !deal(id, h.weapon, h.value, h.pop.ms)) continue
            // number we took doesn't fit your click = not yours, the one number next to it that fits is
            val pop = if (fits(h.pop, h.taps, band)) h.pop else h.others.singleOrNull { fits(it, h.taps, band) } ?: continue
            val value = if (pop === h.pop) h.value else pop.value
            // two numbers at once, yours is the one that matches your last number exactly
            val same = last[h.weapon]?.let { abs(value - it) < 1.0 } == true
            val rivals = h.others.filter { it !== pop && fits(it, h.taps, band) && !(same && abs(it.value - value) >= 1.0) }
            if (rivals.isEmpty()) {
                last[h.weapon] = value
                sum += value
                continue
            }
            // one player can't land 2 numbers under 9 ticks apart, more numbers than players in reach = one is yours
            val ticks = rivals.map { it.tick } + h.pop.tick
            if (ticks.max() - ticks.min() < COOLDOWN_TICKS && ticks.size > h.near) sum += minOf(h.value, rivals.minOf { it.value })
        }
        return sum
    }

    private fun proven(id: Int, max: Double): Boolean {
        if (id in secured) return true
        if (sure(id) < SHARE * max) return false
        secured += id
        return true
    }

    fun aggroed(b: BossTracker.Boss): Boolean {
        val done = dealt[b.id] ?: return false
        val max = b.maxHp ?: return false
        return done >= AGGRO * max
    }

    fun parts(b: BossTracker.Boss, dist: Float): List<Pair<String, Int>> {
        if (staked(b.id)) return listOf("Lootshare " to Theme.HUD_TEXT, "✔" to Theme.READY)
        val done = dealt[b.id]?.takeIf { it > 0 } ?: return emptyList()
        val max = b.maxHp ?: return emptyList()
        val have = if (band() == null) done else sure(b.id) // count down with proven hits, so the number only ends at ✔
        val left = ceil((SHARE * max - have) / (done / hits.getValue(b.id))).toInt().coerceAtLeast(1)
        val share = when {
            proven(b.id, max) -> listOf("Lootshare " to Theme.HUD_TEXT, "✔" to Theme.READY)
            band() == null && done >= SHARE * max -> listOf("Lootshare " to Theme.HUD_TEXT, "likely" to Theme.HUD_HINT) // no probes yet ? hmm can't prove it
            else -> listOf("Lootshare $left" to Theme.HUD_TEXT)
        }
        return if (dist > RANGE) share + listOf(" · " to Theme.HUD_HINT, "get within $RANGE" to Theme.HUD_HINT) else share
    }

    fun progress(b: BossTracker.Boss): Float? {
        val done = dealt[b.id]?.takeIf { it > 0 } ?: return null
        val max = b.maxHp ?: return null
        if (staked(b.id) || proven(b.id, max)) return 1f
        val have = if (band() == null) done else sure(b.id) // the bar fills with proven hits only
        return (have / (SHARE * max)).toFloat().coerceAtMost(1f)
    }

    fun done(b: BossTracker.Boss): Boolean {
        if (staked(b.id)) return true
        val max = b.maxHp ?: return false
        return proven(b.id, max)
    }
}