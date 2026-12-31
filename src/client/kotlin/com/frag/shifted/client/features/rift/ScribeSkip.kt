package com.frag.shifted.client.features.rift

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.LandingBox
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.hud.Toasts
import com.frag.shifted.client.utils.Buffers
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// skip method found by aluniko, credits to him
object ScribeSkip {

    // constants \\
    private const val AWAY = 36.0
    private const val SEEN = 20.0
    private const val KEEP = 1200 // ticks
    private const val STALE = 600
    private const val LAND = 10
    private const val HURT = 7
    private const val SIDES = 96 // of the circle
    private const val DOWN = 1.9 // he floats, the circle is near the ground

    // state \\
    private class Hit(var pos: Vec3) {
        var up = false // floating
        var out = false // you were far enough
        var gone = 0 // ticks since you last saw it
    }

    private class Seen(val pos: Vec3, val tick: Long)

    private val clicked = HashMap<Int, Long>()
    private val hits = HashMap<Int, Hit>() // scribes you hit
    private val players = HashMap<String, Seen>() // where you last saw them
    private val cfg get() = ConfManager.config.crux

    fun mine(): Set<Int> = hits.keys

    fun register() {
        AttackEntityCallback.EVENT.register { _, lvl, _, target, _ ->
            if (target.id !in hits && Location.inRift() && scribe(target)) clicked[target.id] = lvl.gameTime
            InteractionResult.PASS
        }
        ClientTickEvents.END_CLIENT_TICK.register { tick(it) }
        LevelRenderEvents.COLLECT_SUBMITS.register { ctx -> render(ctx) }
    }

    private fun tick(mc: Minecraft) {
        val lvl = mc.level
        val me = mc.player?.position()
        if (lvl == null || me == null || !cfg.on || !cfg.scribeSkip || !Location.onHypixel() || !Location.inRift()) return clear()
        val now = lvl.gameTime
        clicked.values.removeIf { now - it > LAND }
        for (id in clicked.keys) {
            val e = lvl.getEntity(id) as? LivingEntity ?: continue
            if (e.hurtTime > HURT) hits.getOrPut(id) { Hit(e.position()) }
        }
        hits.entries.removeIf { (id, h) -> !update(h, lvl.getEntity(id), me) }
        val up = hits.values.filter { it.up }
        if (up.isEmpty()) return players.clear()
        for (p in lvl.players()) if (p !== mc.player && p.uuid.version() == 4) players[p.gameProfile.name()] = Seen(p.position(), now)
        players.values.removeIf { now - it.tick > STALE }
        for (h in up) if (h.pos.distanceTo(me) >= AWAY && near(h) == null) h.out = true
        val left = up.filter { !it.out }
        val dist = left.filter { near(it) == null }.minOfOrNull { it.pos.distanceTo(me) }
        val text = when {
            left.isEmpty() -> "go back" to Theme.READY
            dist == null -> "${near(left[0])} is too close" to Theme.DANGER
            else -> "run away" to Theme.HUD_TEXT
        }
        Toasts.hold("scribe", "Scribe", listOf(text), if (left.isEmpty()) 1f else ((dist ?: 0.0) / AWAY).toFloat())
    }

    // red = someone is too close
    private fun render(ctx: LevelRenderContext) {
        val left = hits.values.filter { it.up && !it.out }
        if (left.isEmpty()) return
        val vc = Buffers(ctx.submitNodeCollector()).getBuffer(RenderTypes.lines())
        val e = ctx.poseStack().last()
        val cam = Minecraft.getInstance().gameRenderer.mainCamera().position()
        for (h in left) {
            val c = h.pos.subtract(cam)
            val y = (c.y - DOWN).toFloat()
            val color = if (near(h) == null) Theme.HUD_ACCENT else Theme.DANGER
            val dots = (0..SIDES).map { it * 2 * PI / SIDES }.map { (c.x + cos(it) * AWAY).toFloat() to (c.z + sin(it) * AWAY).toFloat() }
            dots.zipWithNext { a, b -> LandingBox.line(vc, e, a.first, y, a.second, b.first, y, b.second, color, 2f) }
        }
    }

    // false = forget it
    private fun update(h: Hit, e: Entity?, me: Vec3): Boolean {
        if (e == null) return ++h.gone <= KEEP && (!h.up || h.pos.distanceTo(me) >= SEEN)
        h.up = e.position().distanceToSqr(h.pos) < 0.001 && floating(e)
        h.pos = e.position()
        h.out = false
        h.gone = 0
        return e.isAlive
    }

    private fun near(h: Hit) = players.entries.firstOrNull { it.value.pos.distanceTo(h.pos) < AWAY }?.key

    private fun floating(e: Entity) = e.level().noCollision(e, e.boundingBox.move(0.0, -2.0, 0.0))

    private fun scribe(e: Entity) = e.level().getEntitiesOfClass(ArmorStand::class.java, e.boundingBox.inflate(0.5, 1.5, 0.5)) {
        it.customName?.string?.replace(Sidebar.COLOR, "")?.startsWith("Scribe") == true
    }.isNotEmpty()

    private fun clear() {
        clicked.clear()
        hits.clear()
        players.clear()
    }
}