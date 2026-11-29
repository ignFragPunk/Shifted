package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.Tracers;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// outline glow for what has a tracer
@Mixin(Entity.class)
public abstract class EntityGlowMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void shifted$glow(CallbackInfoReturnable<Boolean> cir) {
        if (Tracers.INSTANCE.glowing(((Entity) (Object) this).getId())) cir.setReturnValue(true);
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void shifted$glowColor(CallbackInfoReturnable<Integer> cir) {
        int c = Tracers.INSTANCE.glowColor(((Entity) (Object) this).getId());
        if (c != -1) cir.setReturnValue(c);
    }
}