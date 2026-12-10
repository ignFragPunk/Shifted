package com.frag.shifted.mixin;

import com.frag.shifted.client.utils.DepthGlow;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// held item outlines of our glow
@Mixin(ItemFeatureRenderer.class)
public abstract class ItemGlowMixin {
    @WrapOperation(method = "prepareOutlineSubmit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/ItemFeatureRenderer;getVertexBuilder(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"))
    private VertexConsumer shifted$depth(ItemFeatureRenderer self, RenderType type, Operation<VertexConsumer> original,
                                         @Local(argsOnly = true) ItemFeatureRenderer.Submit submit) {
        return original.call(self, DepthGlow.INSTANCE.marked(submit.outlineColor()) ? DepthGlow.INSTANCE.of(type) : type);
    }
}