package com.frag.shifted.client.utils

import com.frag.shifted.Shifted
import com.frag.shifted.mixin.RenderSetupAccessor
import com.frag.shifted.mixin.RenderTypeAccessor
import com.frag.shifted.mixin.TextureBindingAccessor
import com.mojang.blaze3d.pipeline.TextureTarget
import com.mojang.blaze3d.systems.RenderSystem
import com.mojang.renderpearl.api.GpuFormat
import com.mojang.renderpearl.api.commands.RenderPass
import com.mojang.renderpearl.api.pipeline.DepthStencilState
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import com.mojang.renderpearl.api.textures.GpuTextureView
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import java.util.Optional
import java.util.OptionalDouble

// our glow only on what can be seen, never through walls
object DepthGlow {

    private const val MARK = 0xFE // alpha of our glow color

    private val CULL by lazy { pipeline("outline_depth_cull", true) }
    private val NO_CULL by lazy { pipeline("outline_depth_no_cull", false) }
    private val types = HashMap<RenderType, RenderType>()
    private var used = false
    private var saved = false
    private var pass: RenderPass? = null
    private val blocks by lazy { TextureTarget("shifted_block_depth", 1, 1, null, GpuFormat.D32_FLOAT) }

    fun mark(color: Int) = color and 0xFFFFFF or (MARK shl 24)
    fun marked(color: Int) = color ushr 24 == MARK

    // hidden behind blocks
    fun of(outline: RenderType): RenderType {
        used = true
        return types.getOrPut(outline) {
            val textures = ((outline as RenderTypeAccessor).`shifted$state`() as RenderSetupAccessor).`shifted$textures`()
            val texture = (textures.values.first() as TextureBindingAccessor).`shifted$location`()
            RenderType.create("shifted_outline_depth", RenderSetup.builder(if (outline.pipeline() === RenderPipelines.OUTLINE_CULL) CULL else NO_CULL)
                .withTexture("Sampler0", texture)
                .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                .setOutline(RenderSetup.OutlineProperty.IS_OUTLINE)
                .createRenderSetup())
        }
    }

    fun split(main: RenderPass): RenderPass {
        saved = false
        if (!used || pass != null) return main
        val target = Minecraft.getInstance().gameRenderer.mainRenderTarget()
        if (blocks.width != target.width || blocks.height != target.height) blocks.resize(target.width, target.height)
        main.close()
        blocks.copyDepthFrom(target)
        val next = RenderSystem.getDevice().createCommandEncoder().createRenderPass({ "Main" }, target.colorTextureView!!, Optional.empty(), target.depthTextureView, OptionalDouble.empty())
        RenderSystem.bindDefaultUniforms(next)
        pass = next
        saved = true
        return next
    }

    fun pass(main: RenderPass) = pass ?: main

    fun close() {
        pass?.close()
        pass = null
    }

    fun depth(view: GpuTextureView?): GpuTextureView? {
        if (!used) return view
        used = false
        return if (saved) blocks.depthTextureView else view ?: Minecraft.getInstance().gameRenderer.mainRenderTarget().depthTextureView
    }

    private fun pipeline(name: String, cull: Boolean): RenderPipeline = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.OUTLINE_SNIPPET)
            .withLocation(Shifted.id("pipeline/$name"))
            .withCull(cull)
            .withDepthStencilState(DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
            .build()
    )
}