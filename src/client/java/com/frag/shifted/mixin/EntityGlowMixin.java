package com.frag.shifted.mixin;

import com.frag.shifted.client.features.slayers.Sven;
import com.frag.shifted.client.features.vampire.Tracers;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// outline glow for what has a tracer and sven 5 too
@Mixin(Entity.class)
public abstract class EntityGlowMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void shifted$glow(CallbackInfoReturnable<Boolean> cir) {
        int id = ((Entity) (Object) this).getId();
        if (Tracers.INSTANCE.glowing(id) || Sven.INSTANCE.glowing(id)) cir.setReturnValue(true);
        else if (Sven.INSTANCE.resetGlow(id)) cir.setReturnValue(false);
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void shifted$glowColor(CallbackInfoReturnable<Integer> cir) {
        int id = ((Entity) (Object) this).getId();
        int c = Tracers.INSTANCE.glowColor(id);
        if (c == -1) c = Sven.INSTANCE.glowColor(id);
        if (c != -1) cir.setReturnValue(c);
    }
}