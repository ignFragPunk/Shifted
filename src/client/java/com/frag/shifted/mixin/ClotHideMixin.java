package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.PhaseSkip;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// fully hidden clots and their name tags
@Mixin(EntityRenderDispatcher.class)
public abstract class ClotHideMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void shifted$hide(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) Entity entity) {
        if (PhaseSkip.INSTANCE.gone(entity.getId())) cir.setReturnValue(false);
    }
}