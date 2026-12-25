package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.PhaseSkip;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// see through clots
@Mixin(LivingEntityRenderer.class)
public abstract class ClotFadeMixin {
    @Unique
    private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

    @Unique
    private static boolean shifted$faded(LivingEntityRenderState state) {
        return state instanceof AvatarRenderState a && PhaseSkip.INSTANCE.faded(a.id);
    }

    @ModifyVariable(method = "getRenderType", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean shifted$see(boolean transparent, LivingEntityRenderState state) {
        return transparent || shifted$faded(state);
    }

    @ModifyReturnValue(method = "getModelTint", at = @At("RETURN"))
    private int shifted$alpha(int tint, LivingEntityRenderState state) {
        return shifted$faded(state) ? PhaseSkip.INSTANCE.alpha() << 24 | tint & 0xFFFFFF : tint;
    }

    // armor and items can't fade
    @ModifyExpressionValue(method = SUBMIT, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"))
    private boolean shifted$layers(boolean show, @Local(argsOnly = true) LivingEntityRenderState state) {
        return show && !shifted$faded(state);
    }
}