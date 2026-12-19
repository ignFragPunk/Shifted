package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Buffers
import com.frag.shifted.client.utils.Location
import com.mojang.blaze3d.vertex.VertexConsumer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToLong

// mania's safe blocks, read from packets
object ManiaHelper {

    // arena \\
    private val EDGE = doubleArrayOf(2.0, 5.0, 7.5, 10.0, 12.55, 14.5)
    private const val ARENA = 14.5
    private const val STOREY = 8
    private const val REACH = 26.0
    private const val FAR = 64
    private val STEPS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

    // batch \\
    private const val MIN_CELLS = 8
    private const val PURE = 0.8
    private const val TALLY_PURE = 0.95
    private const val KEEP = 0.5
    private const val COVER = 0.9
    private const val MISS = 0.03
    private const val UNSURE = -2

    // timing \\
    private const val TICK = 50L
    private const val OPEN_BAR = 24_950L
    private const val CYCLE_MS = 65 * TICK
    private const val STEP = 100L
    private const val BEAT_MS = 300L
    private const val SLOT_MS = 150L
    private const val NEAR_MS = 60L
    private const val GAP_MS = 10L
    private const val EARLY_MS = 150L
    private const val END_MS = 300L
    private val SLOTS = longArrayOf(0L, 25 * TICK, 45 * TICK) // terracotta, redstone, coal

    // drawing \\
    private const val GROW = 0.002
    private const val LIFT = 0.003

    // what others read \\
    var safe = listOf<BlockPos>() // the whole safe blocks
        private set(v) {
            field = v
            safeSet = v.toHashSet()
        }
    var ring = -1
        private set

    private var on = false
    private var safeSet = HashSet<BlockPos>()

    // arena \\
    private var bx = 0.0 // center block
    private var bz = 0.0
    private var fx = 0.0
    private var fz = 0.0
    private var floorY = 0
    private var yLo = 0
    private var yHi = 0
    private val tally = IntArray(9)
    private val floorOf = HashMap<Long, Int>()

    private val batch = ArrayList<BlockPos>()
    private var batchAt = 0L
    private val tickGreen = ArrayList<BlockPos>() // green paint this tick
    private val tickRed = ArrayList<BlockPos>()
    private val tickKind = Array(3) { ArrayList<BlockPos>() }
    private var tickAt = 0L
    private val painted = HashSet<Long>() // every column painted near own floor

    // timing, own and other manias \\
    private var anchor = 0L
    private var origin: Long? = null
    private val recent = ArrayDeque<Long>()
    private val ended = HashMap<Int, Pair<BossTracker.Mania, Long>>()
    private var seen = mapOf<Int, Vec3>()
    private var skew = 0L
    private val bars = HashMap<Int, ArrayDeque<LongArray>>()
    private val held = HashMap<Int, Int>()
    private val twice = HashMap<Long, Int>()
    private var decided = -1L
    private var lock: Long? = null
    private var unsure: Long? = null
    private var decidedAt = 0L
    private var repaintAt = 0L

    private class Early(val pos: BlockPos, val state: BlockState, val at: Long)
    private val early = ArrayDeque<Early>()

    // standable blocks \\
    private var walk = HashSet<BlockPos>()
    private var walkFrom = -1

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
        LevelRenderEvents.COLLECT_SUBMITS.register { ctx -> render(ctx) }
    }

    private fun tick() {
        val boss = BossTracker.mine
        val b = ConfManager.config.bosses
        val bar = boss?.mechanics?.get("MANIA")
        val active = b.maniaHelper && Location.onHypixel() && Location.inRift() && bar != null
        if (active && !on && !start()) return
        on = active
        if (!on) {
            safe = emptyList()
            ring = -1
            batch.clear()
            tickGreen.clear()
            tickRed.clear()
            tickKind.forEach { it.clear() }
            return
        }
        readBars()
        endings()
        clip()
        if (batch.isNotEmpty()) {
            decide(batch.toList(), batchAt)
            batch.clear()
        }
        if (tickGreen.isNotEmpty() || tickRed.isNotEmpty()) {
            if (repainted(tickGreen, tickRed)) repaintAt = tickAt
            colorPath(tickGreen.toList(), tickRed.toList(), tickAt)
            tickGreen.clear()
            tickRed.clear()
            tickKind.forEach { it.clear() }
        }
        hide()
    }

    private fun start(): Boolean {
        val feet = BossTracker.myBossFeet() ?: return false
        bx = floor(feet.x) + 0.5
        bz = floor(feet.z) + 0.5
        fx = feet.x
        fz = feet.z
        floorY = floor(feet.y).toInt()
        bars.clear()
        held.clear()
        twice.clear()
        anchor = 0L
        origin = null
        skew = 0L
        recent.clear()
        ended.clear()
        seen = emptyMap()
        tally.fill(0)
        floorOf.clear()
        walk = HashSet()
        walkFrom = -1
        safe = emptyList()
        ring = -1
        batch.clear()
        tickGreen.clear()
        tickRed.clear()
        tickKind.forEach { it.clear() }
        painted.clear()
        decided = -1
        lock = null
        unsure = null
        decidedAt = 0L
        repaintAt = 0L
        val now = now()
        for (e in early) if (now - e.at in 0L..EARLY_MS) paint(e.pos, e.state, e.at)
        early.clear()
        return true
    }

    private fun readBars() {
        for (o in BossTracker.bosses) {
            val s = ((o.mechanics["MANIA"] ?: continue) * 1000).roundToLong()
            val at = o.barTick * TICK
            val r = bars.getOrPut(o.id) { ArrayDeque() }
            if (r.lastOrNull()?.get(0) == s) continue
            if (r.isNotEmpty() && s > r.last()[0]) r.clear() // a new mania on that boss
            r.addLast(longArrayOf(s, at))
            if (r.size > 8) r.removeFirst()
        }
    }

    private fun endings() {
        val now = now()
        val live = BossTracker.otherManias().associate { it.id to it.feet }
        for ((id, f) in seen) if (id !in live) ended[id] = BossTracker.Mania(id, f) to now
        ended.values.removeIf { now - it.second > END_MS }
        seen = live
    }

    private fun clip() {
        yLo = floorY - STOREY
        yHi = floorY + STOREY
        for (m in BossTracker.otherManias()) {
            if (hypot(floor(m.feet.x) + 0.5 - bx, floor(m.feet.z) + 0.5 - bz) > REACH) continue
            val oy = floor(m.feet.y).toInt()
            if (oy - floorY >= STOREY) yHi = minOf(yHi, (floorY + oy) / 2)
            else if (floorY - oy >= STOREY) yLo = maxOf(yLo, (floorY + oy) / 2 + 1)
        }
    }

    private fun own(y: Int) = y in yLo..yHi

    private fun now() = BossTracker.serverTick * TICK

    private fun bar(id: Int?, t: Long): Long? {
        val r = id?.let { bars[it] } ?: return null
        val (s, at) = r.lastOrNull { it[1] <= t } ?: r.firstOrNull() ?: return null
        return OPEN_BAR - s + (t - at).coerceIn(0L, STEP)
    }

    private fun phase(id: Int?, t: Long): Long? {
        if (id == BossTracker.mine?.id) origin?.let { return t - it }
        return bar(id, t)?.let { it + skew }
    }

    private fun anchorAt(t: Long) {
        if (origin != null) return
        val p = bar(BossTracker.mine?.id, t) ?: return
        val step = near(p)
        if (abs(step - p) > SLOT_MS) return
        origin = t - step
        skew = step - p
    }

    // every block update
    fun feed(pos: BlockPos, state: BlockState) {
        val now = now()
        if (!on) {
            early.addLast(Early(pos.immutable(), state, now))
            while (now - early.first().at !in 0L..EARLY_MS) early.removeFirst()
            return
        }
        paint(pos, state, now)
    }

    private fun paint(pos: BlockPos, state: BlockState, now: Long) {
        val green = state.`is`(Blocks.DYED_TERRACOTTA.green()) || state.`is`(Blocks.DYED_TERRACOTTA.lime())
        val paint = green || state.`is`(Blocks.DYED_TERRACOTTA.red()) || state.`is`(Blocks.REDSTONE_BLOCK) || state.`is`(Blocks.COAL_BLOCK)
        if (paint && own(pos.y) && dist(pos.x, pos.z, bx, bz) < ARENA + 1.5) {
            floorOf[key(pos.x, pos.z)] = pos.y
        }
        if (paint && own(pos.y)) {
            if (tickGreen.isEmpty() && tickRed.isEmpty()) tickAt = now
            if (green) tickGreen += pos.immutable() else tickRed += pos.immutable()
            val kind = when {
                state.`is`(Blocks.DYED_TERRACOTTA.red()) -> 0
                state.`is`(Blocks.REDSTONE_BLOCK) -> 1
                state.`is`(Blocks.COAL_BLOCK) -> 2
                else -> -1
            }
            if (kind >= 0) tickKind[kind] += pos.immutable()
        }
        if (green) {
            if (batch.isNotEmpty() && now - batchAt > GAP_MS) {
                decide(batch.toList(), batchAt)
                batch.clear()
            }
            if (batch.isEmpty()) batchAt = now
            batch += pos.immutable()
        }
    }

    // deciding the ring
    private fun decide(cells: List<BlockPos>, t: Long) {
        val cyc = cycleOf(t)
        val manias = BossTracker.otherManias().filter { abs(it.feet.y - floorY) <= STOREY * 2 }
        val flat = cells.filter { own(it.y) }
        if (cyc != null && cyc == unsure && !late(flat, t, manias)) return
        if (ended.values.any { twin(it.first) || fits(cells, it.first) }) return
        val others = manias.filter { abs(it.feet.y - floorY) <= STOREY }.map { it.feet }
        fun mine(p: BlockPos, cx: Double, cz: Double): Boolean {
            if (!own(p.y)) return false
            val d = dist(p.x, p.z, cx, cz)
            return d < ARENA && others.none { dist(p.x, p.z, it.x, it.z) <= d }
        }
        fun theirs(i: Int): Boolean {
            if (i == 4) return false
            val cx = bx + i % 3 - 1
            val cz = bz + i / 3 - 1
            val me = hypot(cx - fx, cz - fz)
            return others.any { hypot(cx - it.x, cz - it.z) < me }
        }

        if (cells.size >= MIN_CELLS && recent.lastOrNull() != t) {
            recent.addLast(t)
            if (recent.size > 6) recent.removeFirst()
        }

        val who = whose(flat, t, manias)
        if (who < 0) return
        for (i in 0 until 9) {
            if (theirs(i) || (manias.isNotEmpty() && who != 1)) continue
            val cx = bx + i % 3 - 1
            val cz = bz + i / 3 - 1
            val c = cells.filter { mine(it, cx, cz) }
            if (c.size >= MIN_CELLS && purest(c, cx, cz).second >= TALLY_PURE) tally[i]++
        }
        val best = (0 until 9).filter { !theirs(it) }.maxBy { tally[it] * 2 + if (it == 4) 1 else 0 }
        val cx = bx + best % 3 - 1
        val cz = bz + best / 3 - 1
        val arena = cells.filter { own(it.y) && dist(it.x, it.z, cx, cz) < ARENA }
        if (arena.size < (if (cells.size < MIN_CELLS && (manias.isEmpty() || who == 1)) 1 else MIN_CELLS)) return
        var (b, share) = purest(arena, cx, cz)
        if (who == 1) {
            if (b !in 1..4 || share < PURE) {
                b = unmix(cells, cx, cz, manias)
                if (b !in 1..4) return
            }
            show(b, cx, cz, t)
            return
        }

        val p = phase(BossTracker.mine?.id, t) ?: return
        val k = ((p - anchor).toDouble() / CYCLE_MS).roundToLong()
        val onBeat = abs(p - anchor - k * CYCLE_MS) <= BEAT_MS
        val clean = b in 1..4 && share >= PURE && others.all { purest(arena, it.x, it.z).second < share || onBeat }
        if (!clean) {
            val c = cells.filter { mine(it, cx, cz) }
            if (c.size < MIN_CELLS || c.size < KEEP * arena.size) return
            val r = purest(c, cx, cz)
            b = r.first
            share = r.second
            if (b !in 1..4 || share < PURE) return
        }
        if (b != ring && manias.any { fits(cells, it) } && !onBeat) return
        show(b, cx, cz, t)
    }

    private fun show(b: Int, cx: Double, cz: Double, t: Long) {
        val k = cycleOf(t)
        if (b != ring && k != null && k == lock) return
        anchorAt(t)
        if (b != ring) anchor = phase(BossTracker.mine?.id, t) ?: anchor
        ring = b
        safe = ringBlocks(b, cx, cz)
        decided = k ?: decided
        decidedAt = t
    }

    private fun colorPath(green: List<BlockPos>, red: List<BlockPos>, t: Long) {
        val manias = BossTracker.otherManias().filter { abs(it.feet.y - floorY) <= STOREY * 2 }
        if (manias.isEmpty() || red.isEmpty() || ended.values.any { twin(it.first) || fits(green, it.first) }) return
        val k = cycleOf(t)
        var r = byKind(manias, t)
        if (r !in 1..4) {
            val mine = phase(BossTracker.mine?.id, t)?.let { mySlot(it).first >= 0 } ?: false
            val twins = manias.filter { mine && twin(it) && stepping(it, t) == true }
            if (twins.isNotEmpty()) {
                if (k != decided && !ours(twins, t)) safe = emptyList()
                return
            }
            r = colorFit(green, red, manias, t)
            if (r == UNSURE) {
                if (k != null && k != lock) {
                    unsure = k
                    safe = emptyList()
                }
                return
            }
            if (r !in 1..4) r = mineOnly(green, red, manias)
            if (r !in 1..4) return
        }
        anchorAt(t)
        if (r != ring) anchor = phase(BossTracker.mine?.id, t) ?: anchor
        ring = r
        safe = ringBlocks(r, bx, bz)
        lock = k
        decided = k ?: decided
        decidedAt = t
    }

    // own ring + any near boss at once
    private fun colorFit(green: List<BlockPos>, red: List<BlockPos>, manias: List<BossTracker.Mania>, t: Long): Int {
        fun away(m: BossTracker.Mania) = hypot(floor(m.feet.x) + 0.5 - bx, floor(m.feet.z) + 0.5 - bz)
        val near = manias.filter { abs(it.feet.y - floorY) <= STOREY && away(it) < ARENA * 2 }.sortedBy { away(it) }.take(3)
        if (near.isEmpty()) return -1
        val got = HashMap<Long, Int>() // column -> 1 green, 2 red, 3 both
        for (p in green) got.merge(key(p.x, p.z), 1, Int::or)
        for (p in red) got.merge(key(p.x, p.z), 2, Int::or)
        if (got.isEmpty()) return -1
        painted += got.keys
        val cx = doubleArrayOf(bx) + near.map { floor(it.feet.x) + 0.5 }
        val cz = doubleArrayOf(bz) + near.map { floor(it.feet.z) + 0.5 }
        fun bandIn(k: Long, i: Int): Int {
            val d = dist(colX(k), colZ(k), cx[i], cz[i])
            return if (d < ARENA) band(d) else -1
        }
        val kinds = HashMap<Int, Int>()
        for ((k, v) in got) {
            var p = v
            for (i in cx.indices) p = p or ((bandIn(k, i) + 1) shl (2 + i * 3))
            if (p shr 2 != 0) kinds.merge(p, 1, Int::plus)
        }
        if (kinds.isEmpty()) return -1
        val cover = DoubleArray(cx.size) { i ->
            val f = painted.filter { bandIn(it, i) >= 0 }
            f.count { it in got }.toDouble() / maxOf(1, f.size)
        }
        if (cover[0] < COVER) return -1
        val opts = List(cx.size) { i -> // 0 none, 1..4 opening, 5..8 resend (green only)
            when {
                i == 0 -> (0..4).toList()
                cover[i] >= COVER -> (0..8).toList()
                else -> listOf(0) + (5..8)
            }
        }
        val score = IntArray(5) { Int.MAX_VALUE }
        for (c in combos(opts)) {
            if (c.all { it == 0 }) continue
            var miss = 0
            for ((p, n) in kinds) {
                var want = 0
                for (i in c.indices) want = want or paints(((p shr (2 + i * 3)) and 7) - 1, c[i])
                if (want != (p and 3)) miss += n
            }
            if (miss < score[c[0]]) score[c[0]] = miss
        }
        val byR = (1..4).sortedBy { score[it] }
        if (score[byR[0]] > MISS * kinds.values.sum()) return -1
        val my = phase(BossTracker.mine?.id, t)
        val k = cycleOf(t)
        val due = my != null && k != null && mySlot(my).first == 0 && k > (lock ?: Long.MIN_VALUE)
        if (score[0] <= score[byR[0]] && !due) return -1 // timing decides here
        if (score[byR[1]] == score[byR[0]]) return UNSURE
        return byR[0]
    }

    private fun paints(b: Int, o: Int) = when {
        b < 0 || o == 0 -> 0
        o <= 4 -> if (b == o) 1 else 2
        else -> if (b == o - 4) 1 else 0
    }

    private fun mineOnly(green: List<BlockPos>, red: List<BlockPos>, manias: List<BossTracker.Mania>): Int {
        val cen = manias.filter { abs(it.feet.y - floorY) <= STOREY }.map { floor(it.feet.x) + 0.5 to floor(it.feet.z) + 0.5 }
        if (cen.isEmpty()) return -1
        fun only(p: BlockPos) = own(p.y) && dist(p.x, p.z, bx, bz) < ARENA &&
                cen.all { (ox, oz) -> dist(p.x, p.z, ox, oz) >= ARENA }
        val gb = green.filter { only(it) }.map { band(dist(it.x, it.z, bx, bz)) }.toSet()
        val rb = red.filter { only(it) }.map { band(dist(it.x, it.z, bx, bz)) }.toSet()
        if (gb.isEmpty() && rb.isEmpty()) return -1
        return (1..4).filter { r -> gb.all { it == r } && r !in rb }.singleOrNull() ?: -1
    }

    private fun cycleOf(t: Long): Long? =
        phase(BossTracker.mine?.id, t)?.let { (it - SLOTS[0] + (CYCLE_MS - SLOTS[2]) / 2).floorDiv(CYCLE_MS) }

    private fun hide() {
        val now = now()
        val p = phase(BossTracker.mine?.id, now) ?: return
        val k = cycleOf(now) ?: return
        if (k > decided && p - SLOTS[0] - k * CYCLE_MS > 0 && repaintAt > decidedAt && safe.isNotEmpty()) safe = emptyList()
    }

    private fun repainted(green: List<BlockPos>, red: List<BlockPos>): Boolean {
        if (red.isEmpty()) return false
        val now = (green + red).mapTo(HashSet()) { key(it.x, it.z) }
        val mine = floorOf.keys.filter { dist(colX(it), colZ(it), bx, bz) < ARENA }
        return mine.isNotEmpty() && mine.count { it in now }.toDouble() / mine.size >= COVER
    }

    private fun late(cells: List<BlockPos>, t: Long, manias: List<BossTracker.Mania>): Boolean {
        val my = phase(BossTracker.mine?.id, t) ?: return false
        if (mySlot(my).first < 1) return false
        return exact(cells, t, manias) || manias.none { fits(cells, it) && stepping(it, t) != false }
    }

    private fun exact(cells: List<BlockPos>, t: Long, manias: List<BossTracker.Mania>): Boolean {
        val o = origin ?: return false
        if ((t - o).mod(CYCLE_MS) !in SLOTS) return false
        if (manias.any { twin(it) && stepping(it, t) == true }) return false
        val here = cells.filter { dist(it.x, it.z, bx, bz) < ARENA }
        return here.size >= MIN_CELLS && purest(here, bx, bz).second >= TALLY_PURE
    }

    private fun whose(cells: List<BlockPos>, t: Long, manias: List<BossTracker.Mania>): Int {
        if (manias.isEmpty()) return 0
        val my = phase(BossTracker.mine?.id, t) ?: return 0
        val (ms, dm) = mySlot(my)
        val hits = ArrayList<Triple<BossTracker.Mania, Int, Long>>()
        for (m in manias) {
            if (!fits(cells, m)) continue
            val (i, d) = slot(phase(m.id, t) ?: continue)
            if (i >= 0) hits += Triple(m, i, d)
        }
        if (hits.isEmpty()) return if (ms >= 0) 1 else 0
        if (ms >= 0 && hits.any { twin(it.first) }) {
            if (!ours(hits.map { it.first }.filter { twin(it) }, t)) return -1
            if (hits.all { twin(it.first) }) return 1
        }
        if (exact(cells, t, manias)) return 1
        if (ms < 0 || hits.minOf { it.third } + NEAR_MS < dm) {
            learn(cells, hits)
            return -1
        }
        val here = cells.filter { dist(it.x, it.z, bx, bz) < ARENA }
        if (here.size < MIN_CELLS) return -1
        val (b, share) = purest(here, bx, bz)
        if (b !in 1..4 || share < PURE) return -1
        if (ms != 0) return if (b == ring) 1 else -1
        if (dm + NEAR_MS < hits.minOf { it.third }) return 1
        if (hits.all { it.second == 0 }) return 0
        if (hits.none { it.second != 0 && held[it.first.id] == b }) return 1
        val key = ((my - SLOTS[0]).toDouble() / CYCLE_MS).roundToLong() * 8 + b
        twice[key] = (twice[key] ?: 0) + 1
        return if (twice.getValue(key) >= 2) 1 else -1
    }

    private fun mySlot(p: Long): Pair<Int, Long> {
        val (i, off) = slot(p)
        return (if (origin != null && off > TICK) -1 else i) to off
    }

    private fun slot(p: Long): Pair<Int, Long> {
        val x = p.mod(CYCLE_MS)
        var best = -1
        var off = Long.MAX_VALUE
        for (i in SLOTS.indices) {
            val d = minOf(abs(x - SLOTS[i]), CYCLE_MS - abs(x - SLOTS[i]))
            if (d < off) {
                off = d
                best = i
            }
        }
        return (if (off <= SLOT_MS) best else -1) to off
    }

    private fun byKind(manias: List<BossTracker.Mania>, t: Long): Int {
        val my = phase(BossTracker.mine?.id, t) ?: return -1
        val i = mySlot(my).first
        if (i < 0 || manias.any { m -> phase(m.id, t)?.let { slot(it).first == i } ?: true }) return -1
        val got = IntArray(EDGE.size + 1)
        tickKind[i].mapTo(HashSet()) { key(it.x, it.z) }.forEach { got[band(dist(colX(it), colZ(it), bx, bz))]++ }
        val all = IntArray(EDGE.size + 1)
        floorOf.keys.forEach { all[band(dist(colX(it), colZ(it), bx, bz))]++ }
        val empty = (1..4).filter { got[it] <= all[it] * 0.05 }
        if (empty.size != 1) return -1
        val r = empty[0]
        return if ((1..4).all { it == r || (all[it] >= MIN_CELLS && got[it] >= all[it] * 0.5) }) r else -1
    }

    private fun stepping(m: BossTracker.Mania, t: Long) = phase(m.id, t)?.let { slot(it).first >= 0 }

    private fun twin(m: BossTracker.Mania) = floor(m.feet.x) + 0.5 == bx && floor(m.feet.z) + 0.5 == bz

    private fun ours(twins: List<BossTracker.Mania>, t: Long): Boolean {
        val my = phase(BossTracker.mine?.id, t) ?: return false
        val myStep = near(my)
        for (m in twins) {
            val th = phase(m.id, t) ?: return false
            val gap = (near(th) - th) - (myStep - my) // their step minus ours, the bar delay cancels
            if (abs(gap) < TICK) return false
            if (origin != null) continue
            val before = recent.any { it != t && abs(t - abs(gap) - it) < TICK / 2 }
            if (gap > 0 == before) return false
        }
        return origin == null || abs(myStep - my) < TICK
    }

    private fun near(p: Long): Long {
        val k = p.floorDiv(CYCLE_MS)
        return (k - 1..k + 1).flatMap { c -> SLOTS.map { c * CYCLE_MS + it } }.minBy { abs(it - p) }
    }

    private fun fits(cells: List<BlockPos>, m: BossTracker.Mania): Boolean {
        val cx = floor(m.feet.x) + 0.5
        val cz = floor(m.feet.z) + 0.5
        val c = cells.filter { own(it.y) && abs(it.y - m.feet.y) <= STOREY && dist(it.x, it.z, cx, cz) < ARENA }
        return c.size >= MIN_CELLS && purest(c, cx, cz).second >= PURE
    }

    private fun unmix(cells: List<BlockPos>, cx: Double, cz: Double, manias: List<BossTracker.Mania>): Int {
        val near = manias.take(3)
        if (near.isEmpty()) return -1
        val cen = near.map { floor(it.feet.x) + 0.5 to floor(it.feet.z) + 0.5 }
        val pool = cells.filter { p -> own(p.y) && (dist(p.x, p.z, cx, cz) < ARENA || cen.any { (ox, oz) -> dist(p.x, p.z, ox, oz) < ARENA }) }
        if (pool.size < MIN_CELLS) return -1
        val mine = pool.map { band(dist(it.x, it.z, cx, cz)) }
        val theirs = cen.map { (ox, oz) -> pool.map { band(dist(it.x, it.z, ox, oz)) } }
        val best = DoubleArray(5) { -1.0 }
        for (c in combos(List(near.size) { (1..4).toList() })) {
            val covered = BooleanArray(pool.size) { j -> theirs.indices.any { theirs[it][j] == c[it] } }
            for (r in 1..4) {
                val s = pool.indices.count { mine[it] == r || covered[it] }.toDouble() / pool.size
                if (s > best[r]) best[r] = s
            }
        }
        val byR = (1..4).sortedByDescending { best[it] }
        return if (best[byR[0]] >= 0.9 && best[byR[0]] - best[byR[1]] >= 0.1) byR[0] else -1
    }

    // every pick of one from each list
    private fun combos(opts: List<List<Int>>): List<IntArray> {
        var out = listOf(IntArray(0))
        for (o in opts) out = out.flatMap { a -> o.map { a + it } }
        return out
    }

    // remembers which ring another mania is holding
    private fun learn(cells: List<BlockPos>, hits: List<Triple<BossTracker.Mania, Int, Long>>) {
        for ((m, _, _) in hits) {
            val cx = floor(m.feet.x) + 0.5
            val cz = floor(m.feet.z) + 0.5
            val c = cells.filter { abs(it.y - m.feet.y) <= STOREY && dist(it.x, it.z, cx, cz) < ARENA }
            if (c.size < MIN_CELLS) continue
            val (b, share) = purest(c, cx, cz)
            if (share >= PURE) held[m.id] = b
        }
    }

    private fun purest(c: List<BlockPos>, cx: Double, cz: Double): Pair<Int, Double> {
        val (b, n) = c.groupingBy { band(dist(it.x, it.z, cx, cz)) }.eachCount().maxBy { it.value }
        return b to n.toDouble() / c.size
    }

    // safe blocks \\
    private fun ringBlocks(b: Int, cx: Double, cz: Double): List<BlockPos> {
        val lvl = Minecraft.getInstance().level ?: return emptyList()
        return walkable(lvl).filter { band(dist(it.x, it.z, cx, cz)) == b }
    }

    private fun walkable(lvl: ClientLevel): Set<BlockPos> {
        if (floorOf.size == walkFrom) return walk
        walkFrom = floorOf.size
        val seen = HashSet<BlockPos>()
        val queue = ArrayDeque<BlockPos>()
        for ((k, y) in floorOf) {
            val p = BlockPos(colX(k), onTop(lvl, colX(k), y, colZ(k)), colZ(k))
            if (seen.add(p)) queue += p
        }
        fun visit(n: BlockPos) {
            if (n !in seen && abs(n.y - floorY) <= FAR && dist(n.x, n.z, bx, bz) < ARENA && stand(lvl, n)) {
                seen += n
                queue += n
            }
        }
        while (queue.isNotEmpty()) {
            val p = queue.removeFirst()
            for ((sx, sz) in STEPS) {
                val x = p.x + sx
                val z = p.z + sz
                visit(BlockPos(x, p.y + 1, z))
                visit(BlockPos(x, p.y, z))     // same height
                if (!free(lvl, BlockPos(x, p.y + 1, z)) || !free(lvl, BlockPos(x, p.y + 2, z))) continue
                var y = p.y
                while (y > floorY - FAR && free(lvl, BlockPos(x, y, z))) y--
                visit(BlockPos(x, y, z))
            }
        }
        walk = seen
        return walk
    }

    private fun onTop(lvl: ClientLevel, x: Int, y0: Int, z: Int): Int {
        var y = y0
        while (y < y0 + 3 && !free(lvl, BlockPos(x, y + 1, z))) y++
        return y
    }

    private fun free(lvl: ClientLevel, p: BlockPos) = lvl.getBlockState(p).getCollisionShape(lvl, p).isEmpty

    private fun stand(lvl: ClientLevel, p: BlockPos) = !free(lvl, p) && free(lvl, p.above()) && free(lvl, p.above(2))

    // arena math \\
    private fun dist(x: Int, z: Int, cx: Double, cz: Double) = hypot(x + 0.5 - cx, z + 0.5 - cz)

    private fun band(d: Double): Int {
        for (i in EDGE.indices) if (d < EDGE[i]) return i
        return EDGE.size
    }

    private fun key(x: Int, z: Int) = (x.toLong() shl 32) or (z.toLong() and 0xFFFFFFFFL)
    private fun colX(k: Long) = (k shr 32).toInt()
    private fun colZ(k: Long) = k.toInt()

    private fun render(ctx: LevelRenderContext) {
        if (safe.isEmpty()) return
        val lvl = Minecraft.getInstance().level ?: return
        val vc = Buffers(ctx.submitNodeCollector()).getBuffer(Buffers.QUADS)
        val m = ctx.poseStack().last().pose()
        val cam = Minecraft.getInstance().gameRenderer.mainCamera().position()
        val color = (0x60 shl 24) or (LandingBox.color("MANIA") and 0xFFFFFF)
        for (p in safe) {
            val state = lvl.getBlockState(p)
            val full = state.isCollisionShapeFullBlock(lvl, p)
            val g = if (full) 0.0 else GROW
            val shape = state.getCollisionShape(lvl, p)
            val boxes = if (shape.isEmpty) listOf(AABB(0.0, 0.0, 0.0, 1.0, 1.0, 1.0)) else shape.toAabbs()
            for (a in boxes) {
                val x0 = (p.x + a.minX - g - cam.x).toFloat()
                val x1 = (p.x + a.maxX + g - cam.x).toFloat()
                val z0 = (p.z + a.minZ - g - cam.z).toFloat()
                val z1 = (p.z + a.maxZ + g - cam.z).toFloat()
                val y0 = (p.y + a.minY - LIFT - cam.y).toFloat()
                val y1 = (p.y + a.maxY + LIFT - cam.y).toFloat()
                face(vc, m, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, color) // top
                face(vc, m, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, color) // bottom
                if (!full || !joined(lvl, p.north())) face(vc, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, color)
                if (!full || !joined(lvl, p.south())) face(vc, m, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, color)
                if (!full || !joined(lvl, p.west())) face(vc, m, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, color)
                if (!full || !joined(lvl, p.east())) face(vc, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, color)
            }
        }
    }

    private fun joined(lvl: ClientLevel, n: BlockPos) = n in safeSet && lvl.getBlockState(n).isCollisionShapeFullBlock(lvl, n)

    private fun face(vc: VertexConsumer, m: Matrix4f, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                     cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, c: Int) {
        vc.addVertex(m, ax, ay, az).setColor(c)
        vc.addVertex(m, bx, by, bz).setColor(c)
        vc.addVertex(m, cx, cy, cz).setColor(c)
        vc.addVertex(m, dx, dy, dz).setColor(c)
    }
}