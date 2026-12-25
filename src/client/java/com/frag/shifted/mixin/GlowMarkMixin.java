package com.frag.shifted.mixin;

import com.frag.shifted.client.features.slayers.Sven;
import com.frag.shifted.client.features.vampire.StakeAlert;
import com.frag.shifted.client.features.vampire.Tracers;
import com.frag.shifted.client.utils.DepthGlow;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// marks our glow so it's drawn only where it can be seen
@Mixin(value = EntityRenderer.class, priority = 2000) // after other mods
public abstract class GlowMarkMixin {
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void shifted$mark(Entity entity, EntityRenderState state, float partialTicks, CallbackInfo ci) {
        int id = entity.getId();
        if (Tracers.INSTANCE.glowing(id) || Sven.INSTANCE.glowing(id) || StakeAlert.INSTANCE.glowing(id))
            state.outlineColor = DepthGlow.INSTANCE.mark(entity.getTeamColor());
    }
}