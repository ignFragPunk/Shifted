package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Buffers
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.util.Mth
import net.minecraft.world.phys.Vec3
import kotlin.math.sqrt

// boxes where clotgoyles and spring towers will land
object LandingBox {

    // sizes \\
    private const val HOUND_W = 0.6
    private const val HOUND_H = 1.8
    private const val TOWER_W = 0.7
    private const val TOWER_H = 3.4 // the 6 skulls
    private const val LINE_WIDTH = 3f

    fun register() {
        LevelRenderEvents.COLLECT_SUBMITS.register { ctx -> render(ctx) }
    }

    // boxes \\
    private fun render(ctx: LevelRenderContext) {
        val b = ConfManager.config.bosses
        if (!b.hud) return
        val hounds = if (b.clotBox && "CLOTGOYLES" !in b.hidden) Hounds.landings() else emptyList()
        val springs = if (b.springBox && "KILLER SPRING" !in b.hidden) BossTracker.landings() else emptyList()
        if (hounds.isEmpty() && springs.isEmpty()) return
        val vc = Buffers(ctx.submitNodeCollector()).getBuffer(RenderTypes.lines())
        val e = ctx.poseStack().last()
        val cam = Minecraft.getInstance().gameRenderer.mainCamera().position()
        for (p in hounds) box(vc, e, cam, p, HOUND_W, HOUND_H, color("CLOTGOYLES"))
        for (p in springs) box(vc, e, cam, p, TOWER_W, TOWER_H, color("KILLER SPRING"))
    }

    // w wide, h tall, standing on p
    fun box(vc: VertexConsumer, e: PoseStack.Pose, cam: Vec3, p: Vec3, w: Double, h: Double, color: Int) {
        val x0 = (p.x - w / 2 - cam.x).toFloat()
        val y0 = (p.y - cam.y).toFloat()
        val z0 = (p.z - w / 2 - cam.z).toFloat()
        val x1 = x0 + w.toFloat()
        val y1 = y0 + h.toFloat()
        val z1 = z0 + w.toFloat()
        for (y in floatArrayOf(y0, y1)) {
            line(vc, e, x0, y, z0, x1, y, z0, color)
            line(vc, e, x1, y, z0, x1, y, z1, color)
            line(vc, e, x1, y, z1, x0, y, z1, color)
            line(vc, e, x0, y, z1, x0, y, z0, color)
        }
        for (x in floatArrayOf(x0, x1)) for (z in floatArrayOf(z0, z1)) line(vc, e, x, y0, z, x, y1, z, color)
    }

    // helpers \\
    fun color(key: String): Int {
        val m = Bloodfiend.MECHANICS.first { it.key == key }
        return Theme.OPAQUE or (ConfManager.config.bosses.colors[key] ?: m.color)
    }

    fun floor(x: Double, z: Double, fromY: Double, fallback: Double): Double {
        val lvl = Minecraft.getInstance().level ?: return fallback
        val pos = BlockPos.MutableBlockPos()
        val bx = Mth.floor(x)
        val bz = Mth.floor(z)
        val top = Mth.floor(fromY) + 1 // + 1 for slab or staircase
        for (y in top downTo top - 8) {
            val shape = lvl.getBlockState(pos.set(bx, y, bz)).getCollisionShape(lvl, pos)
            if (shape.isEmpty) continue
            if (!lvl.getBlockState(pos.set(bx, y + 1, bz)).getCollisionShape(lvl, pos).isEmpty) continue
            return y + shape.max(Direction.Axis.Y)
        }
        return fallback
    }

    fun line(vc: VertexConsumer, e: PoseStack.Pose, ax: Float, ay: Float, az: Float,
             bx: Float, by: Float, bz: Float, color: Int, width: Float = LINE_WIDTH) {
        val len = sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az))
        if (len <= 0f) return
        val nx = (bx - ax) / len
        val ny = (by - ay) / len
        val nz = (bz - az) / len
        vc.addVertex(e.pose(), ax, ay, az).setColor(color).setNormal(e, nx, ny, nz).setLineWidth(width)
        vc.addVertex(e.pose(), bx, by, bz).setColor(color).setNormal(e, nx, ny, nz).setLineWidth(width)
    }
}
