package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.LivingEntity
import kotlin.math.ceil

// own damage on someone else's boss for loot share
object Assist {

    // constants \\
    private const val AGGRO = 0.05 // 5% for aggro
    private const val SHARE = 0.10 // 10% for loot share
    private const val RANGE = 30
    private const val NEAR = 2.0
    private const val MIN = 10.0
    private val NUMBER = Regex("""[^\w-]{0,2}(\d[\d,]*)[^\w]{0,2}""")

    // timings \\
    private val CLICK_MS = 20L..400L
    private const val COOLDOWN_MS = 520L
    private const val WAIT_MS = 500L

    // state \\
    private class Pop(val boss: Int, val body: LivingEntity, val hp: Float, val value: Double, val at: Long)

    private val health = HashMap<Int, Float>()
    private val clicks = HashMap<Int, ArrayDeque<Long>>()
    private val stakeAt = HashMap<Int, Long>() // a stake number is bigger than the hp left
    private val pops = ArrayList<Pop>()
    private val dealt = HashMap<Int, Double>()
    private val hits = HashMap<Int, Int>()
    private val landedAt = HashMap<Int, Long>()

    fun click(boss: Int?, stake: Boolean) {
        if (boss == null) return clicks.clear()
        if ((BossTracker.bosses.firstOrNull { it.id == boss }?.mechanics?.get("MANIA") ?: 0.0) > 0.6) return
        val now = System.currentTimeMillis()
        clicks.getOrPut(boss) { ArrayDeque() }.addLast(now)
        if (stake) stakeAt[boss] = now
    }

    // damage numbers are armorstands btw
    fun onName(id: Int, text: String) {
        if (clicks.isEmpty()) return
        val value = NUMBER.matchEntire(text)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return
        val lvl = Minecraft.getInstance().level ?: return
        val stand = lvl.getEntity(id)?.takeIf { it.tickCount <= 2 } ?: return
        val now = System.currentTimeMillis()
        val (b, body) = BossTracker.bosses.filter { it.id in clicks }
            .mapNotNull { b -> lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) }?.let { b to it } }
            .minByOrNull { it.second.boundingBox.center.distanceToSqr(stand.position()) } ?: return
        if (value < MIN || body.boundingBox.center.distanceToSqr(stand.position()) > NEAR * NEAR) return
        if (value > b.hp && now - (stakeAt[b.id] ?: 0L) > CLICK_MS.last) return // someone else's stake
        pops += Pop(b.id, body, health[b.id] ?: body.health, minOf(value, b.hp), now)
    }

    fun tick() {
        val now = System.currentTimeMillis()
        for ((boss, group) in pops.filter { it.body.health < it.hp }.groupBy { it.boss }) {
            val at = group.minOf { it.at }
            val q = clicks[boss] ?: continue
            if (at - (landedAt[boss] ?: 0L) < COOLDOWN_MS || q.none { at - it in CLICK_MS }) continue
            q.removeIf { at - it >= CLICK_MS.first }
            // two numbers at once, one is yours, so we take the smallest one here
            dealt.merge(boss, group.minOf { it.value }, Double::plus)
            hits.merge(boss, 1, Int::plus)
            landedAt[boss] = at
        }
        pops.removeIf { it.body.health < it.hp || now - it.at > WAIT_MS }
        clicks.values.removeIf { q -> q.removeIf { now - it > CLICK_MS.last + WAIT_MS }; q.isEmpty() }
        val lvl = Minecraft.getInstance().level ?: return
        health.clear()
        for (b in BossTracker.bosses) if (b.id in clicks) {
            lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) }?.let { health[b.id] = it.health }
        }
    }

    fun clear() {
        clicks.clear()
        stakeAt.clear()
        pops.clear()
        dealt.clear()
        hits.clear()
        health.clear()
        landedAt.clear()
    }

    fun hits(id: Int) = hits[id] ?: 0

    fun aggroed(b: BossTracker.Boss): Boolean {
        val done = dealt[b.id] ?: return false
        val max = b.maxHp ?: return false
        return done >= AGGRO * max
    }

    // the toast's lootshare part
    fun parts(b: BossTracker.Boss, dist: Float): List<Pair<String, Int>> {
        val done = dealt[b.id]?.takeIf { it > 0 } ?: return emptyList()
        val max = b.maxHp ?: return emptyList()
        val left = ceil((SHARE * max - done) / (done / hits.getValue(b.id))).toInt()
        val share = if (left <= 0) listOf("Lootshare " to Theme.HUD_TEXT, "✔" to Theme.READY) else listOf("Lootshare $left" to Theme.HUD_TEXT)
        return if (dist > RANGE) share + listOf(" · " to Theme.HUD_HINT, "get within $RANGE" to Theme.HUD_HINT) else share
    }

    // how close to loot share, 0..1
    fun progress(b: BossTracker.Boss): Float? {
        val done = dealt[b.id]?.takeIf { it > 0 } ?: return null
        val max = b.maxHp ?: return null
        return (done / (SHARE * max)).toFloat().coerceAtMost(1f)
    }

    fun done(b: BossTracker.Boss) = (progress(b) ?: 0f) >= 1f
}