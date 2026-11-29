package com.frag.shifted.mixin;

import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// skull glow
@Mixin(ArmorStandRenderer.class)
public abstract class ArmorStandOutlineMixin {
    @Inject(method = "getRenderType(Lnet/minecraft/client/renderer/entity/state/ArmorStandRenderState;ZZZ)Lnet/minecraft/client/renderer/rendertype/RenderType;",
            at = @At("HEAD"), cancellable = true)
    private void shifted$skullOnly(ArmorStandRenderState state, boolean bodyVisible, boolean transparent, boolean glowing,
                                   CallbackInfoReturnable<RenderType> cir) {
        if (!bodyVisible && !transparent && glowing) cir.setReturnValue(null);
    }
}