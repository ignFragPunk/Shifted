package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Buffers
import com.frag.shifted.client.utils.Buffers.Companion.face
import com.frag.shifted.client.utils.Location
import com.mojang.blaze3d.vertex.VertexConsumer
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f

// boss's hitbox
object BossHitbox {
    private const val FILL = 0x40 // how solid the sides are, 0xFF = fully

    private val cfg get() = ConfManager.config.bosses

    fun register() {
        LevelRenderEvents.COLLECT_SUBMITS.register { ctx -> render(ctx) }
    }

    private fun render(ctx: LevelRenderContext) {
        if (!cfg.bossHitbox || !Location.inRift()) return
        val b = BossTracker.bossBody() ?: return
        val mc = Minecraft.getInstance()
        val buf = Buffers(ctx.submitNodeCollector())
        val e = ctx.poseStack().last()
        val cam = mc.gameRenderer.mainCamera().position()
        val feet = b.getPosition(mc.deltaTracker.getGameTimeDeltaPartialTick(true))
        val w = b.bbWidth.toDouble()
        val h = b.bbHeight.toDouble()
        LandingBox.box(buf.getBuffer(RenderTypes.lines()), e, cam, feet, w, h, Theme.HUD_ACCENT)
        if (cfg.hitboxFull) fill(buf.getBuffer(Buffers.QUADS), e.pose(), feet.subtract(cam), w, h)
    }

    private fun fill(vc: VertexConsumer, m: Matrix4f, p: Vec3, w: Double, h: Double) {
        val c = (FILL shl 24) or Theme.HUD_ACCENT_RGB
        val x0 = (p.x - w / 2).toFloat()
        val x1 = (p.x + w / 2).toFloat()
        val y0 = p.y.toFloat()
        val y1 = (p.y + h).toFloat()
        val z0 = (p.z - w / 2).toFloat()
        val z1 = (p.z + w / 2).toFloat()
        face(vc, m, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, c) // top
        face(vc, m, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, c) // bottom
        face(vc, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, c)
        face(vc, m, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, c)
        face(vc, m, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, c)
        face(vc, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, c)
    }
}