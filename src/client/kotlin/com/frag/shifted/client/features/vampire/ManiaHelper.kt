package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Location
import com.mojang.blaze3d.vertex.VertexConsumer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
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
    private const val STOREY = 5
    private const val FAR = 64
    private val STEPS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

    // batch \\
    private const val MIN_CELLS = 8
    private const val PURE = 0.8
    private const val TALLY_PURE = 0.95
    private const val KEEP = 0.5

    // timing \\
    private const val FIRST_MS = 25_100L
    private const val CYCLE_MS = 3_280L
    private const val BEAT_MS = 300L
    private const val SLOT_MS = 150L
    private const val NEAR_MS = 60L
    private const val GAP_MS = 10L
    private val SLOTS = longArrayOf(70L, 1_320L, 2_340L)

    // drawing \\
    private const val GROW = 0.002
    private const val LIFT = 0.003

    private val QUADS: RenderType by lazy {
        RenderType.create("shifted_quads",
            RenderSetup.builder(RenderPipelines.DEBUG_QUADS).sortOnUpload()
                .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).createRenderSetup())
    }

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
    private var bx = 0.0 // centre block
    private var bz = 0.0
    private var fx = 0.0
    private var fz = 0.0
    private var floorY = 0
    private val tally = IntArray(9)
    private val floorOf = HashMap<Long, Int>()

    private val batch = ArrayList<BlockPos>()
    private var batchAt = 0L

    // timing, own and other manias \\
    private var anchor = 0L
    private val ends = HashMap<Int, ArrayList<Long>>()
    private val seen = HashMap<Int, Double>()
    private val held = HashMap<Int, Int>()
    private val twice = HashMap<Long, Int>()

    // standable blocks \\
    private var walk = HashSet<BlockPos>()
    private var walkFrom = -1


    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
        LevelRenderEvents.AFTER_TRANSLUCENT_TERRAIN.register { ctx -> render(ctx) }
    }

    private fun tick() {
        val boss = BossTracker.mine
        val b = ConfManager.config.bosses
        val bar = boss?.mechanics?.get("MANIA")
        val active = b.maniaHelper && Location.onHypixel() && Location.inRift() && bar != null
        if (active && !on && !start(bar)) return
        on = active
        if (!on) {
            safe = emptyList()
            ring = -1
            batch.clear()
            return
        }
        readBars()
        if (batch.isNotEmpty()) {
            decide(batch.toList(), batchAt)
            batch.clear()
        }
    }

    private fun start(bar: Double): Boolean {
        val feet = BossTracker.myBossFeet() ?: return false
        bx = floor(feet.x) + 0.5
        bz = floor(feet.z) + 0.5
        fx = feet.x
        fz = feet.z
        floorY = floor(feet.y).toInt()
        ends.clear()
        seen.clear()
        held.clear()
        twice.clear()
        anchor = System.currentTimeMillis() + (bar * 1000).toLong() - FIRST_MS
        tally.fill(0)
        floorOf.clear()
        walk = HashSet()
        walkFrom = -1
        safe = emptyList()
        ring = -1
        batch.clear()
        return true
    }

    private fun readBars() {
        val at = System.currentTimeMillis()
        for (o in BossTracker.bosses) {
            val s = o.mechanics["MANIA"] ?: continue
            if (seen.put(o.id, s) == s) continue
            val e = at + (s * 1000).toLong()
            val r = ends.getOrPut(o.id) { ArrayList() }
            if (r.isNotEmpty() && abs(e - r.last()) > 1_000L) r.clear()
            r += e
            if (r.size > 30) r.removeAt(0)
        }
    }

    // every block update
    fun feed(pos: BlockPos, state: BlockState) {
        if (!on) return
        val green = state.`is`(Blocks.GREEN_TERRACOTTA) || state.`is`(Blocks.LIME_TERRACOTTA)
        val paint = green || state.`is`(Blocks.RED_TERRACOTTA) || state.`is`(Blocks.REDSTONE_BLOCK) || state.`is`(Blocks.COAL_BLOCK)
        if (paint && abs(pos.y - floorY) <= STOREY && dist(pos.x, pos.z, bx, bz) < ARENA + 1.5) {
            floorOf[key(pos.x, pos.z)] = pos.y
        }
        if (green) {
            val now = System.currentTimeMillis()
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
        val manias = BossTracker.otherManias().filter { abs(it.feet.y - floorY) <= STOREY * 2 }
        val others = manias.filter { abs(it.feet.y - floorY) <= STOREY }.map { it.feet }
        fun mine(p: BlockPos, cx: Double, cz: Double): Boolean {
            if (abs(p.y - floorY) > STOREY) return false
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

        val who = whose(cells, t, manias)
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
        val arena = cells.filter { abs(it.y - floorY) <= STOREY && dist(it.x, it.z, cx, cz) < ARENA }
        if (arena.size < (if (cells.size < MIN_CELLS && (manias.isEmpty() || who == 1)) 1 else MIN_CELLS)) return
        var (b, share) = purest(arena, cx, cz)
        if (who == 1) {
            if (b !in 1..4 || share < PURE) {
                b = unmix(cells, cx, cz, manias)
                if (b !in 1..4) return
            }
            if (b != ring) anchor = t
            ring = b
            safe = ringBlocks(b, cx, cz)
            return
        }

        val k = ((t - anchor).toDouble() / CYCLE_MS).roundToLong()
        val onBeat = abs(t - anchor - k * CYCLE_MS) <= BEAT_MS
        val clean = b in 1..4 && share >= PURE && others.all { purest(arena, it.x, it.z).second < share || onBeat }
        if (!clean) {
            val c = cells.filter { mine(it, cx, cz) }
            if (c.size < MIN_CELLS || c.size < KEEP * arena.size) return
            val r = purest(c, cx, cz)
            b = r.first
            share = r.second
            if (b !in 1..4 || share < PURE) return
        }
        if (b != ring) {
            if (manias.any { fits(cells, it) } && !onBeat) return
            anchor = t
        }
        ring = b
        safe = ringBlocks(b, cx, cz)
    }

    private fun whose(cells: List<BlockPos>, t: Long, manias: List<BossTracker.Mania>): Int {
        if (manias.isEmpty()) return 0
        val myEnd = end(BossTracker.mine?.id) ?: return 0
        val (ms, dm) = slot(t, myEnd)
        val hits = manias.filter { fits(cells, it) }
            .mapNotNull { m -> end(m.id)?.let { slot(t, it) }?.takeIf { it.first >= 0 }?.let { Triple(m, it.first, it.second) } }
        if (hits.isEmpty()) return if (ms >= 0) 1 else 0
        if (ms < 0 || hits.minOf { it.third } + NEAR_MS < dm) {
            learn(cells, hits)
            return -1
        }
        val here = cells.filter { abs(it.y - floorY) <= STOREY && dist(it.x, it.z, bx, bz) < ARENA }
        if (here.size < MIN_CELLS) return -1
        val (b, share) = purest(here, bx, bz)
        if (b !in 1..4 || share < PURE) return -1
        if (ms != 0) return if (b == ring) 1 else -1
        if (dm + NEAR_MS < hits.minOf { it.third }) return 1
        if (hits.all { it.second == 0 }) return 0
        if (hits.none { it.second != 0 && held[it.first.id] == b }) return 1
        val key = ((t - (myEnd - FIRST_MS) - SLOTS[0]).toDouble() / CYCLE_MS).roundToLong() * 8 + b
        twice[key] = (twice[key] ?: 0) + 1
        return if (twice.getValue(key) >= 2) 1 else -1
    }

    private fun slot(t: Long, end: Long): Pair<Int, Long> {
        val x = (t - end + FIRST_MS).mod(CYCLE_MS)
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

    private fun end(id: Int?): Long? = id?.let { ends[it] }?.takeIf { it.isNotEmpty() }?.sorted()?.let { it[it.size / 2] }

    private fun fits(cells: List<BlockPos>, m: BossTracker.Mania): Boolean {
        val cx = floor(m.feet.x) + 0.5
        val cz = floor(m.feet.z) + 0.5
        val c = cells.filter { abs(it.y - m.feet.y) <= STOREY && dist(it.x, it.z, cx, cz) < ARENA }
        return c.size >= MIN_CELLS && purest(c, cx, cz).second >= PURE
    }

    private fun unmix(cells: List<BlockPos>, cx: Double, cz: Double, manias: List<BossTracker.Mania>): Int {
        for (m in manias) {
            val ox = floor(m.feet.x) + 0.5
            val oz = floor(m.feet.z) + 0.5
            val pool = cells.filter { abs(it.y - floorY) <= STOREY && (dist(it.x, it.z, cx, cz) < ARENA || dist(it.x, it.z, ox, oz) < ARENA) }
            if (pool.size < MIN_CELLS) continue
            val byR = (1..4).map { r ->
                r to (1..4).maxOf { o -> pool.count { band(dist(it.x, it.z, cx, cz)) == r || band(dist(it.x, it.z, ox, oz)) == o }.toDouble() / pool.size }
            }.sortedByDescending { it.second }
            if (byR[0].second >= 0.9 && byR[0].second - byR[1].second >= 0.1) return byR[0].first
        }
        return -1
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
        if (floorOf.size == walkFrom) return walk // the floor didn't grow, same answer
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
        val vc = ctx.bufferSource().getBuffer(QUADS)
        val m = ctx.poseStack().last().pose()
        val cam = Minecraft.getInstance().gameRenderer.mainCamera.position()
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
