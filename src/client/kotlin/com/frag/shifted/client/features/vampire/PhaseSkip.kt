package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Buffers
import com.frag.shifted.client.utils.Location
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot

// helps you hit the boss between manias
object PhaseSkip {

    // constants \\
    private const val NEAR = 14.0
    private const val AIM = 20.0 // yellow works this far
    private const val STEPS = 16
    private const val STEP_UP = 1.3
    private const val ROOM = 2.6 // 2 blocks and half space between two clots
    private val WIDTHS = listOf(1.1, 0.7) // 1.1 = half a block off a clot
    private const val MAX_BEND = 0.4
    private val STEP_AT = listOf(2, 5, 8) // 8 = halfway to the boss
    private val STEP_OUT = listOf(0.4, 0.8, 1.2, 1.6, 2.0)
    private const val REACH = 3.0
    private const val UP = 5.0 // higher than this = stonewrath
    private const val STAY = 2.0 // keep your side unless the other is this much shorter
    private const val EASE = 0.35
    private val STRAIGHT = List(STEPS + 1) { 0.0 }
    private const val BORDER = 0xC0000000.toInt()
    val AIMS = mapOf("boss" to 0x33FF55, "clot" to 0xFF3030, "too far" to 0xFFDD33)

    // state \\
    private var boss: LivingEntity? = null
    private var mania1 = -1
    private var clots = listOf<Entity>()
    private val gone = HashSet<Int>()
    private val faded = HashSet<Int>()
    private var bend: List<Double>? = null
    private var lastBend: List<Double>? = null
    private var turn = 0 // the side you go around
    private val cfg get() = ConfManager.config.skip

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { tick(it) }
        LevelRenderEvents.COLLECT_SUBMITS.register { ctx -> render(ctx) }
    }

    fun gone(id: Int) = id in gone
    fun faded(id: Int) = id in faded
    fun alpha() = 255 * cfg.clotOpacity / 100
    fun hiding() = boss != null && cfg.hideClots && cfg.clotOpacity < 100
    private fun color(key: String) = Theme.OPAQUE or (cfg.colors[key] ?: AIMS[key] ?: Theme.HUD_ACCENT_RGB)

    private fun tick(mc: Minecraft) {
        gone.clear()
        faded.clear()
        clots = emptyList()
        lastBend = bend
        bend = null
        val b = find(mc)
        boss = b
        val lvl = mc.level
        if (b == null || lvl == null) return
        clots = Hounds.ownHounds()
        if (hiding()) {
            val near = lvl.entitiesForRendering().filter { it.distanceToSqr(b) < NEAR * NEAR }
            (if (cfg.clotOpacity == 0) gone else faded) += near.filter { it in clots || Hounds.isHound(it) && (it as LivingEntity).isDeadOrDying }.map { it.id }
            if (near.none { Hounds.isHound(it) && it.id !in gone && it.id !in faded }) {
                gone += near.filter { it is ArmorStand && it.customName?.string?.contains("Clotgoyle") == true }.map { it.id }
            }
        }
        if (cfg.line) bend = route(mc, b)
    }

    // your boss after its first mania
    private fun find(mc: Minecraft): LivingEntity? {
        if (!cfg.on || !Location.inRift()) return null
        val lvl = mc.level ?: return null
        val b = BossTracker.own ?: return null
        val mania = "MANIA" in b.mechanics
        if (mania) mania1 = b.id
        if (mania || b.id != mania1) return null
        return lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) }?.takeIf { !it.isDeadOrDying && it.y - (mc.player?.y ?: it.y) < UP }
    }

    fun crosshair(ctx: GuiGraphicsExtractor) {
        val mc = Minecraft.getInstance()
        if (!cfg.crosshair || !mc.options.cameraType.isFirstPerson) return
        val c = aim(mc) ?: return
        val x = (ctx.guiWidth() - 15) / 2 + 7
        val y = (ctx.guiHeight() - 15) / 2 + 7
        ctx.fill(x - 6, y - 1, x + 7, y + 2, BORDER)
        ctx.fill(x - 1, y - 6, x + 2, y + 7, BORDER)
        ctx.fill(x - 5, y, x + 6, y + 1, c)
        ctx.fill(x, y - 5, x + 1, y + 6, c)
    }

    private fun aim(mc: Minecraft): Int? {
        val b = boss ?: return null
        val me = mc.player ?: return null
        (mc.hitResult as? EntityHitResult)?.entity?.let { return if (it === b) color("boss") else if (Hounds.isHound(it)) color("clot") else null }
        val pt = mc.deltaTracker.getGameTimeDeltaPartialTick(true)
        val eye = me.getEyePosition(pt)
        val box = b.boundingBox.move(b.getPosition(pt).subtract(b.position()))
        val hit = box.clip(eye, eye.add(me.getViewVector(pt).scale(AIM))).orElse(null) ?: return null
        return if (wall(mc, eye, hit)) null else color("too far")
    }

    // line \\
    private class Spot(val along: Double, val off: Double, val pos: Vec3)

    // straight or around the clots
    private fun route(mc: Minecraft, b: LivingEntity): List<Double>? {
        val me = mc.player ?: return null
        if (clots.isEmpty()) return null.also { turn = 0 }
        val here = me.position()
        val way = b.position().subtract(here).multiply(1.0, 0.0, 1.0)
        val side = way.normalize().yRot(PI.toFloat() / 2)
        val spots = clots.map { it.position() }.filter { gap(it, here) > 0.5 && gap(it, b.position()) > 0.8 }
            .map { Spot(it.subtract(here).dot(way) / way.lengthSqr(), it.subtract(here).dot(side), it) }.filter { it.along in 0.05..0.95 }
        val hit = cHit(mc, b, here)
        if (!hit && way.length() < REACH) sidestep(mc, b, here)?.let { return it }
        for (width in WIDTHS) {
            val ways = listOf(1, -1).map { it to around(spots, it, width) }
            if (ways.all { widest(it.second) == 0.0 }) return ease(STRAIGHT)
            val best = ways.filter { widest(it.second) <= MAX_BEND * way.length() && walkable(mc, path(here, b.position(), it.second)) }
                .minByOrNull { widest(it.second) - if (it.first == turn) STAY else 0.0 } ?: continue
            turn = best.first
            return ease(best.second)
        }
        return if (hit) ease(STRAIGHT) else sidestep(mc, b, here)
    }

    // can't hit ? step to the side
    private fun sidestep(mc: Minecraft, b: LivingEntity, here: Vec3): List<Double>? {
        val len = gap(here, b.position())
        val steps = STEP_AT.flatMap { i -> STEP_OUT.flatMap { listOf(i to it, i to -it) } }
            .sortedBy { (i, out) -> hypot(len * i / STEPS, out) - if (out * turn > 0) STAY else 0.0 }
        for ((i, out) in steps) {
            val to = (0..STEPS).map { if (it <= i) out * it / i else out * (STEPS - it) / (STEPS - i) }
            val walk = path(here, b.position(), to).take(i + 1)
            if (walk.any { p -> clots.any { gap(p, it.position()) < minOf(WIDTHS.last(), gap(here, it.position())) } }) continue
            if (!walkable(mc, walk) || !cHit(mc, b, walk.last())) continue
            turn = if (out > 0) 1 else -1
            return ease(to)
        }
        return null
    }

    // boss in reach from there, with no clot or wall in the way
    private fun cHit(mc: Minecraft, b: LivingEntity, from: Vec3): Boolean {
        val eye = from.add(0.0, mc.player?.eyeHeight?.toDouble() ?: return false, 0.0)
        val hit = b.boundingBox.clip(eye, b.boundingBox.center).orElse(eye)
        return eye.distanceTo(hit) <= REACH && clots.none { it.boundingBox.contains(eye) || it.boundingBox.clip(eye, hit).isPresent } && !wall(mc, eye, hit)
    }

    private fun ease(to: List<Double>): List<Double> {
        val now = lastBend ?: return to
        return to.zip(now) { a, b -> if (abs(a) > abs(b) || a * b < 0) a else b + (a - b) * EASE }
    }

    private fun around(spots: List<Spot>, side: Int, width: Double): List<Double> {
        val group = LinkedHashSet<Spot>()
        val ends = listOf(0.0 to 0.0, 1.0 to 0.0) // you and the boss
        var pts = ends
        while (true) {
            val miss = { s: Spot -> s.off - side * band(pts, s.along) }
            // too close, or they will be able to hit or kb you
            val hit = spots.filter { s -> s !in group && (abs(miss(s)) < width || spots.any { gap(it.pos, s.pos) < ROOM && miss(it) * miss(s) < 0 }) }
            if (hit.isEmpty()) return (0..STEPS).map { side * band(pts, it / STEPS.toDouble()) }
            val todo = ArrayDeque(hit)
            while (todo.isNotEmpty()) {
                val s = todo.removeFirst()
                if (group.add(s)) todo += spots.filter { it !in group && gap(it.pos, s.pos) < ROOM }
            }
            pts = ends + group.map { it.along to (side * it.off + width).coerceAtLeast(0.0) }
        }
    }

    // a rubber band around the clots
    private fun band(pts: List<Pair<Double, Double>>, t: Double) = pts.filter { it.first <= t }.maxOf { (a, x) ->
        pts.filter { it.first >= t }.maxOf { (b, y) -> if (a == b) x else x + (y - x) * (t - a) / (b - a) }
    }

    private fun widest(bend: List<Double>) = bend.maxOf { abs(it) }

    // no sharp corners, only for drawing
    private fun smooth(bend: List<Double>) = bend.indices.map { i ->
        val r = minOf(2, i, STEPS - i)
        bend.subList(i - r, i + r + 1).average()
    }

    private fun path(from: Vec3, to: Vec3, bend: List<Double>): List<Vec3> {
        val side = to.subtract(from).multiply(1.0, 0.0, 1.0).normalize().yRot(PI.toFloat() / 2)
        return (0..STEPS).map { i ->
            val t = i / STEPS.toDouble()
            from.lerp(to, t).add(side.scale(bend[i])).let { Vec3(it.x, LandingBox.floor(it.x, it.z, it.y, it.y), it.z) }
        }
    }

    private fun walkable(mc: Minecraft, path: List<Vec3>): Boolean {
        val me = mc.player ?: return false
        return path.zipWithNext().all { (p, q) -> q.y - p.y < STEP_UP } &&
                path.all { mc.level?.noCollision(me, me.boundingBox.move(it.add(0.0, 0.01, 0.0).subtract(me.position()))) == true }
    }

    private fun gap(a: Vec3, b: Vec3) = a.subtract(b).horizontalDistance()

    private fun wall(mc: Minecraft, from: Vec3, to: Vec3): Boolean {
        val me = mc.player ?: return false
        return mc.level?.clip(ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me))?.type == HitResult.Type.BLOCK
    }

    private fun render(ctx: LevelRenderContext) {
        val b = boss ?: return
        val mc = Minecraft.getInstance()
        val me = mc.player ?: return
        val pt = mc.deltaTracker.getGameTimeDeltaPartialTick(true)
        val cam = mc.gameRenderer.mainCamera().position()
        val pose = ctx.poseStack().last()
        val buffers = Buffers(ctx.submitNodeCollector())
        // hidden clots still block your hits
        if (cfg.hideClots && clots.isNotEmpty()) {
            val vc = buffers.getBuffer(RenderTypes.lines())
            val aimed = (mc.hitResult as? EntityHitResult)?.entity?.takeIf { cfg.clotHitbox }
            for (e in clots) if (e === aimed || e.id in gone) {
                val h = if (e === aimed) e.bbHeight.toDouble() else 0.3
                LandingBox.box(vc, pose, cam, e.getPosition(pt), 0.6, h, LandingBox.color("CLOTGOYLES"))
            }
        }
        val now = bend ?: return
        // jumps to the other side, never slides over the clots
        val k = smooth(lastBend?.zip(now) { a, b -> if (a * b < 0) b else a + (b - a) * pt } ?: now)
        val feet = b.getPosition(pt)
        val path = path(me.getPosition(pt), feet, k)
        val up = feet.y - path.last().y
        val line = path.mapIndexed { i, p -> p.subtract(cam).add(0.0, 0.07 + up * i / STEPS, 0.0) }
        val vc = buffers.getBuffer(Tracers.ON_TOP)
        for ((p, q) in line.zipWithNext()) {
            LandingBox.line(vc, pose, p.x.toFloat(), p.y.toFloat(), p.z.toFloat(), q.x.toFloat(), q.y.toFloat(), q.z.toFloat(), color("line"), 8f)
        }
    }
}