package com.frag.shifted.client.utils

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import org.joml.Matrix4f

class Buffers(private val collector: SubmitNodeCollector) {
    private val identity = PoseStack()

    companion object {
        val QUADS: RenderType by lazy {
            RenderType.create("shifted_quads",
                RenderSetup.builder(RenderPipelines.DEBUG_QUADS).setOitPipelines(RenderPipelines.OIT_DEBUG_QUADS).sortOnUpload()
                    .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).createRenderSetup())
        }

        fun face(vc: VertexConsumer, m: Matrix4f, ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
                 cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float, c: Int) {
            vc.addVertex(m, ax, ay, az).setColor(c)
            vc.addVertex(m, bx, by, bz).setColor(c)
            vc.addVertex(m, cx, cy, cz).setColor(c)
            vc.addVertex(m, dx, dy, dz).setColor(c)
        }
    }

    fun getBuffer(type: RenderType): VertexConsumer {
        val r = Recorder()
        collector.submitCustomGeometry(identity, type) { _, vc -> r.replay(vc) }
        return r
    }

    private class Recorder : VertexConsumer {
        private val ops = ArrayList<(VertexConsumer) -> Unit>()

        fun replay(vc: VertexConsumer) = ops.forEach { it(vc) }

        override fun addVertex(x: Float, y: Float, z: Float) = apply { ops += { it.addVertex(x, y, z) } }
        override fun setColor(r: Int, g: Int, b: Int, a: Int) = apply { ops += { it.setColor(r, g, b, a) } }
        override fun setColor(argb: Int) = apply { ops += { it.setColor(argb) } }
        override fun setUv(u: Float, v: Float) = apply { ops += { it.setUv(u, v) } }
        override fun setUv1(u: Int, v: Int) = apply { ops += { it.setUv1(u, v) } }
        override fun setUv2(u: Int, v: Int) = apply { ops += { it.setUv2(u, v) } }
        override fun setUv3(u: Float, v: Float) = apply { ops += { it.setUv3(u, v) } }
        override fun setNormal(x: Float, y: Float, z: Float) = apply { ops += { it.setNormal(x, y, z) } }
        override fun setLineWidth(w: Float) = apply { ops += { it.setLineWidth(w) } }
    }
}