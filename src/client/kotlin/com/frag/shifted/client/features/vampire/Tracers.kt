package com.frag.shifted.client.features.vampire

import com.frag.shifted.Shifted
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.rift.ScribeSkip
import com.frag.shifted.client.features.slayers.Sven
import com.frag.shifted.client.features.visual.PartyHighlight
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Buffers
import com.frag.shifted.client.utils.Location
import com.mojang.renderpearl.api.pipeline.ColorTargetState
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.client.renderer.state.level.CameraRenderState
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import org.joml.Vector3f
import java.util.Optional
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// lines from the crosshair to ichor and spring towers and clots
object Tracers {

    private const val NEAR = 0.2
    private const val WOLF_MID = 0.45
    private const val HOUND_MID = 0.9
    private const val SKULL_MID = 1.75

    // tracer line adapted from SkyHanni (LGPL-2.1), https://github.com/hannibal002/SkyHanni
    val ON_TOP: RenderType by lazy {
        val pipeline = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
                .withLocation(Shifted.id("pipeline/lines_on_top"))
                .withColorTargetState(ColorTargetState.DEFAULT)
                .withDepthStencilState(Optional.empty())
                .build()
        )
        RenderType.create("shifted_lines_on_top",
            RenderSetup.builder(pipeline).setLayeringTransform(LayeringTransform.NO_LAYERING).createRenderSetup())
    }

    private val glow = HashMap<Int, Int>() // entity id -> outline color

    fun glowing(id: Int) = id in glow
    fun glowColor(id: Int) = glow[id] ?: -1

    fun register() {
        LevelRenderEvents.COLLECT_SUBMITS.register { ctx -> render(ctx) }
        ClientTickEvents.END_CLIENT_TICK.register { refreshGlow() }
    }

    private fun on(key: String): Boolean {
        val b = ConfManager.config.bosses
        return b.hud && key in b.tracers && key !in b.hidden
    }

    private fun refreshGlow() {
        glow.clear()
        val lvl = Minecraft.getInstance().level ?: return
        if (!Location.onHypixel()) return
        for (id in PartyHighlight.ids(lvl)) glow[id] = PartyHighlight.color
        if (!Location.inRift()) return

        for (id in ScribeSkip.mine()) glow[id + 1] = Theme.HUD_ACCENT_RGB // head only
        for (id in MobHighlight.ids(lvl)) glow[id] = Theme.HUD_ACCENT_RGB // splatters are head only too
        if (on("ICHOR")) for (e in BossTracker.ownIchors()) glow[skull(lvl, e).id] = LandingBox.color("ICHOR") and 0xFFFFFF
        if (on("CLOTGOYLES")) for (e in Hounds.ownHounds()) if (!PhaseSkip.gone(e.id) && !PhaseSkip.faded(e.id)) glow[e.id] = LandingBox.color("CLOTGOYLES") and 0xFFFFFF
        if (on("KILLER SPRING")) for (top in BossTracker.ownSprings()) {
            for (id in top.id - 6 until top.id) {
                val s = lvl.getEntity(id) as? ArmorStand ?: continue
                if (abs(s.x - top.x) < 1.0 && abs(s.z - top.z) < 1.0) glow[id] = LandingBox.color("KILLER SPRING") and 0xFFFFFF
            }
        }
    }

    private fun skull(lvl: Level, timer: Entity): Entity {
        val s = lvl.getEntity(timer.id - 1) as? ArmorStand ?: return timer
        return if (abs(s.x - timer.x) < 0.3 && abs(s.z - timer.z) < 0.3) s else timer
    }

    // lines \\
    private fun render(ctx: LevelRenderContext) {
        if (!Location.onHypixel()) return
        val mc = Minecraft.getInstance()
        val lvl = mc.level ?: return
        val pt = mc.deltaTracker.getGameTimeDeltaPartialTick(true)
        val ends = ArrayList<Pair<Vec3, Int>>()
        if (Location.inRift()) {
            if (on("ICHOR")) for (e in BossTracker.ownIchors()) ends += skull(lvl, e).getPosition(pt).add(0.0, SKULL_MID, 0.0) to LandingBox.color("ICHOR")
            if (on("KILLER SPRING")) for (e in BossTracker.ownSprings()) {
                val p = e.getPosition(pt)
                ends += Vec3(p.x, towerMid(p), p.z) to LandingBox.color("KILLER SPRING")
            }
            if (on("CLOTGOYLES")) for (e in Hounds.ownHounds()) if (!PhaseSkip.gone(e.id) && !PhaseSkip.faded(e.id)) ends += e.getPosition(pt).add(0.0, HOUND_MID, 0.0) to LandingBox.color("CLOTGOYLES")
        } else if (ConfManager.config.slayers.svenTracer) {
            Sven.target(lvl)?.let { ends += it.getPosition(pt).add(0.0, WOLF_MID, 0.0) to (0xFF000000.toInt() or Sven.GLOW) }
        }
        if (ends.isEmpty()) return

        val camera = mc.gameRenderer.mainCamera()
        val cam = camera.position()
        val fwd = camera.forwardVector()
        val start = crosshair(ctx.levelState().cameraRenderState)
        val sx = start.x()
        val sy = start.y()
        val sz = start.z()
        val vc = Buffers(ctx.submitNodeCollector()).getBuffer(ON_TOP)
        val pose = ctx.poseStack().last()
        for ((p, color) in ends) {
            var ex = (p.x - cam.x).toFloat()
            var ey = (p.y - cam.y).toFloat()
            var ez = (p.z - cam.z).toFloat()
            val db = ex * fwd.x() + ey * fwd.y() + ez * fwd.z()
            if (db < NEAR) {
                val t = (1f - NEAR.toFloat()) / (1f - db)
                ex = sx + (ex - sx) * t
                ey = sy + (ey - sy) * t
                ez = sz + (ez - sz) * t
            }
            LandingBox.line(vc, pose, sx, sy, sz, ex, ey, ez, color)
        }
    }

    private fun towerMid(p: Vec3): Double {
        val top = p.y - 0.44 // the top skull
        val floor = LandingBox.floor(p.x, p.z, p.y, p.y - 3.84)
        return maxOf(floor + 0.25, (floor + top) / 2)
    }

    // where the crosshair is
    private fun crosshair(cam: CameraRenderState): Vector3f {
        val e = cam.entityRenderState
        val o = Minecraft.getInstance().options
        val sway = Matrix4f()
        if (e.isLiving) {
            if (e.isDeadOrDying) sway.rotateZ(rad(40f - 8000f / (min(e.deathTime, 20f) + 200f)))
            if (e.hurtTime >= 0f && e.hurtDuration > 0) {
                val h = e.hurtTime / e.hurtDuration
                val hurt = sin(h * h * h * h * PI.toFloat())
                sway.rotateY(rad(-e.hurtDir))
                sway.rotateZ(rad((-hurt * 14.0 * o.damageTiltStrength().get()).toFloat()))
                sway.rotateY(rad(e.hurtDir))
            }
        }
        if (o.bobView().get() && e.isPlayer) {
            val w = e.backwardsInterpolatedWalkDistance * PI.toFloat()
            val b = e.bob
            sway.translate(sin(w) * b * 0.5f, -abs(cos(w) * b), 0f)
            sway.rotateZ(rad(sin(w) * b * 3f))
            sway.rotateX(rad(abs(cos(w - 0.2f) * b) * 5f))
        }
        return sway.invert().transformPosition(Vector3f(0f, 0f, -1f)).rotate(cam.orientation)
    }

    private fun rad(deg: Float) = Math.toRadians(deg.toDouble()).toFloat()
}
