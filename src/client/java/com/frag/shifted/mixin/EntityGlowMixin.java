package com.frag.shifted.mixin;

import com.frag.shifted.client.features.slayers.Sven;
import com.frag.shifted.client.features.vampire.Hounds;
import com.frag.shifted.client.features.vampire.StakeAlert;
import com.frag.shifted.client.features.vampire.Tracers;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// outline glow for what has a tracer, sven 5 and a boss you can stake
@Mixin(Entity.class)
public abstract class EntityGlowMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void shifted$glow(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        int id = self.getId();
        if (Tracers.INSTANCE.glowing(id) || Sven.INSTANCE.glowing(id) || StakeAlert.INSTANCE.glowing(id)) cir.setReturnValue(true);
        else if (Sven.INSTANCE.noGlow(self) || Hounds.INSTANCE.isHound(self)) cir.setReturnValue(false); // hypixel's own glow on spawn and death
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void shifted$glowColor(CallbackInfoReturnable<Integer> cir) {
        int id = ((Entity) (Object) this).getId();
        int c = Tracers.INSTANCE.glowColor(id);
        if (c == -1) c = Sven.INSTANCE.glowColor(id);
        if (c == -1) c = StakeAlert.INSTANCE.glowColor(id);
        if (c != -1) cir.setReturnValue(c);
    }
}