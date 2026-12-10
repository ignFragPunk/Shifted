package com.frag.shifted.mixin;

import com.frag.shifted.client.utils.DepthGlow;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// body, armor and skull outlines of our glow
@Mixin(ModelFeatureRenderer.class)
public abstract class ModelGlowMixin {
    @WrapOperation(method = "prepareModel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$Submit;renderType()Lnet/minecraft/client/renderer/rendertype/RenderType;"))
    private RenderType shifted$depth(ModelFeatureRenderer.Submit<?> submit, Operation<RenderType> original) {
        RenderType type = original.call(submit);
        return type.isOutline() && DepthGlow.INSTANCE.marked(submit.tintedColor()) ? DepthGlow.INSTANCE.of(type) : type;
    }
}