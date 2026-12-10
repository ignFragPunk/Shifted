package com.frag.shifted.client.utils

import com.frag.shifted.Shifted
import com.frag.shifted.mixin.RenderSetupAccessor
import com.frag.shifted.mixin.RenderTypeAccessor
import com.frag.shifted.mixin.TextureBindingAccessor
import com.mojang.blaze3d.GpuFormat
import com.mojang.blaze3d.pipeline.DepthStencilState
import com.mojang.blaze3d.pipeline.RenderPipeline
import com.mojang.blaze3d.pipeline.TextureTarget
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.rendertype.LayeringTransform
import net.minecraft.client.renderer.rendertype.OutputTarget
import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType

// our glow only on what can be seen, never through walls
object DepthGlow {

    private const val MARK = 0xFE // alpha of our glow color

    private val CULL by lazy { pipeline("outline_depth_cull", true) }
    private val NO_CULL by lazy { pipeline("outline_depth_no_cull", false) }
    private val types = HashMap<RenderType, RenderType>()
    private var used = false
    private val blocks by lazy { TextureTarget("shifted_block_depth", 1, 1, true, GpuFormat.RGBA8_UNORM) }

    fun register() {
        LevelRenderEvents.AFTER_OPAQUE_TERRAIN.register { saveDepth() }
        LevelRenderEvents.AFTER_SOLID_FEATURES.register { copyDepth() }
    }

    fun mark(color: Int) = color and 0xFFFFFF or (MARK shl 24)
    fun marked(color: Int) = color ushr 24 == MARK

    // the same outline, hidden behind blocks
    fun of(outline: RenderType): RenderType {
        used = true
        return types.getOrPut(outline) {
            val textures = ((outline as RenderTypeAccessor).`shifted$state`() as RenderSetupAccessor).`shifted$textures`()
            val texture = (textures.values.first() as TextureBindingAccessor).`shifted$location`()
            RenderType.create("shifted_outline_depth", RenderSetup.builder(if (outline.pipeline() === RenderPipelines.OUTLINE_CULL) CULL else NO_CULL)
                .withTexture("Sampler0", texture)
                .setOutputTarget(OutputTarget.OUTLINE_TARGET)
                .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING) // armor is drawn a bit in front
                .setOutline(RenderSetup.OutlineProperty.IS_OUTLINE)
                .createRenderSetup())
        }
    }

    // the blocks' depth before entities and particles are drawn
    private fun saveDepth() {
        if (!used) return
        val main = Minecraft.getInstance().gameRenderer.mainRenderTarget()
        if (blocks.width != main.width || blocks.height != main.height) blocks.resize(main.width, main.height)
        blocks.copyDepthFrom(main)
    }

    // outlines test against the blocks only
    private fun copyDepth() {
        if (!used) return
        used = false
        Minecraft.getInstance().levelRenderer.entityOutlineTarget()?.copyDepthFrom(blocks)
    }

    private fun pipeline(name: String, cull: Boolean): RenderPipeline = RenderPipelines.register(
        RenderPipeline.builder(RenderPipelines.OUTLINE_SNIPPET)
            .withLocation(Shifted.id("pipeline/$name"))
            .withCull(cull)
            .withDepthStencilState(DepthStencilState(DepthStencilState.DEFAULT.depthTest(), false))
            .build()
    )
}