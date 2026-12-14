package com.frag.shifted.client.features.rift

import com.frag.shifted.Shifted
import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Buffers
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import com.mojang.blaze3d.vertex.VertexConsumer
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.player.LocalPlayer
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.oit.OitPipelineSet
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import java.util.Optional
import kotlin.math.abs

// blocks rift entities places for you
object CruxHelper {

    private const val SCRIBE_XZ = 20
    private const val SHELL_MIN = 8
    private const val GROW = 0.002
    private const val SCRIBE_RGB = 0xFFAA00
    private const val ICE_RGB = 0x00E5FF

    private val ON_TOP: RenderType by lazy {
        val pipeline = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                .withLocation(Shifted.id("pipeline/quads_on_top"))
                .withCull(false)
                .withDepthStencilState(Optional.empty())
                .build()
        )
        val oit = RenderPipelines.register(
            OitPipelineSet.builder("shifted_quads_on_top", RenderPipeline.builder(RenderPipelines.OIT_DEBUG_FILLED_SNIPPET))
                .withoutDepthTest()
                .build()
        )
        RenderType.create("shifted_quads_on_top",
            RenderSetup.builder(pipeline).setOitPipelines(oit).sortOnUpload().setLayeringTransform(LayeringTransform.NO_LAYERING).createRenderSetup())
    }

    // state \\
    private class Mob(val scribe: Boolean, val x: Double, val z: Double)

    private val mobs = ArrayList<Mob>() // scribes and frozilles near you
    private val coal = HashSet<BlockPos>() // a scribe's coal
    private val ice = HashSet<BlockPos>() // a frozille's shell, until it's broken
    private val shell = ArrayList<BlockPos>() // this tick's ice

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
        LevelRenderEvents.COLLECT_SUBMITS.register { ctx -> render(ctx) }
    }

    private fun tick() {
        val mc = Minecraft.getInstance()
        val lvl = mc.level
        val player = mc.player
        val c = ConfManager.config.crux
        mobs.clear()
        if (lvl == null || player == null || !c.on || !Location.onHypixel() || !Location.inRift()) {
            coal.clear()
            ice.clear()
            shell.clear()
            return
        }
        keepShells()
        forgetDone(lvl, c)
        findMobs(lvl, player)
    }

    // every block update
    fun feed(pos: BlockPos, state: BlockState) {
        if (mobs.isEmpty()) return
        val lvl = Minecraft.getInstance().level ?: return
        if (lvl.getBlockState(pos) == state) return
        val c = ConfManager.config.crux
        if (c.scribe && state.`is`(Blocks.COAL_BLOCK) && mobs.any { it.scribe && near(pos, it) }) coal += pos.immutable()
        if (c.frozille && state.`is`(Blocks.ICE) && mobs.any { !it.scribe }) shell += pos.immutable()
    }

    private fun near(p: BlockPos, m: Mob) = abs(p.x + 0.5 - m.x) <= SCRIBE_XZ && abs(p.z + 0.5 - m.z) <= SCRIBE_XZ

    // ice landing together = one shell
    private fun keepShells() {
        val left = shell.toHashSet()
        shell.clear()
        while (left.isNotEmpty()) {
            val start = left.first()
            left.remove(start)
            val group = ArrayList<BlockPos>()
            val todo = ArrayDeque<BlockPos>()
            todo += start
            while (todo.isNotEmpty()) {
                val p = todo.removeFirst()
                group += p
                for (dx in -1..1) for (dy in -1..1) for (dz in -1..1) {
                    val n = p.offset(dx, dy, dz)
                    if (left.remove(n)) todo += n
                }
            }
            if (group.size >= SHELL_MIN) ice += group
        }
    }

    private fun forgetDone(lvl: ClientLevel, c: Conf.Crux) {
        coal.removeIf { !c.scribe || !lvl.getBlockState(it).`is`(Blocks.COAL_BLOCK) } // gold = done
        ice.removeIf { !c.frozille || !lvl.getBlockState(it).`is`(Blocks.ICE) } // broken
    }

    private fun findMobs(lvl: ClientLevel, player: LocalPlayer) {
        for (e in lvl.entitiesForRendering()) {
            if (e !is ArmorStand || e.distanceToSqr(player) > 64.0 * 64.0) continue
            val name = e.customName?.string?.replace(Sidebar.COLOR, "") ?: continue
            val scribe = name.startsWith("Scribe")
            if (scribe || name.startsWith("Frozille")) mobs += Mob(scribe, e.x, e.z)
        }
    }

    private fun render(ctx: LevelRenderContext) {
        if (coal.isEmpty() && ice.isEmpty()) return
        val m = ctx.poseStack().last().pose()
        val cam = Minecraft.getInstance().gameRenderer.mainCamera().position()
        if (coal.isNotEmpty()) {
            val type = if (ConfManager.config.crux.scribeT) ON_TOP else Buffers.QUADS
            draw(Buffers(ctx.submitNodeCollector()).getBuffer(type), m, cam, coal, SCRIBE_RGB)
        }
        if (ice.isNotEmpty()) draw(Buffers(ctx.submitNodeCollector()).getBuffer(Buffers.QUADS), m, cam, ice, ICE_RGB)
    }

    // filled faces only
    private fun draw(vc: VertexConsumer, m: Matrix4f, cam: Vec3, set: Set<BlockPos>, rgb: Int) {
        val c = (0x60 shl 24) or rgb
        for (p in set) {
            val x0 = (p.x - GROW - cam.x).toFloat()
            val x1 = (p.x + 1 + GROW - cam.x).toFloat()
            val y0 = (p.y - GROW - cam.y).toFloat()
            val y1 = (p.y + 1 + GROW - cam.y).toFloat()
            val z0 = (p.z - GROW - cam.z).toFloat()
            val z1 = (p.z + 1 + GROW - cam.z).toFloat()
            if (p.above() !in set) face(vc, m, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, c)
            if (p.below() !in set) face(vc, m, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, c)
            if (p.north() !in set) face(vc, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, c)
            if (p.south() !in set) face(vc, m, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, c)
            if (p.west() !in set) face(vc, m, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, c)
            if (p.east() !in set) face(vc, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, c)
        }
    }

    private fun face(vc: VertexConsumer, m: Matrix4f, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                     cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, c: Int) {
        vc.addVertex(m, ax, ay, az).setColor(c)
        vc.addVertex(m, bx, by, bz).setColor(c)
        vc.addVertex(m, cx, cy, cz).setColor(c)
        vc.addVertex(m, dx, dy, dz).setColor(c)
    }
}
