package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.BossTracker;
import com.frag.shifted.client.features.vampire.Hounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// hound, spring and ichor trails from particles
@Mixin(ClientPacketListener.class)
public class HoundTrailMixin {
    @Inject(method = "handleParticleEvent", at = @At("HEAD"), require = 0)
    private void shifted$houndTrail(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) return;
        if (packet.getParticle().getType() == ParticleTypes.HEART) BossTracker.INSTANCE.onHeart(packet.getX(), packet.getZ());
        // a spring's trail speed is 0.06, spread 0.2
        if (packet.getParticle().getType() == ParticleTypes.SMOKE && Math.abs(packet.getMaxSpeed() - 0.06f) < 0.001f && Math.abs(packet.getXDist() - 0.2f) < 0.001f) {
            BossTracker.INSTANCE.onSpringPuff(packet.getX(), packet.getY(), packet.getZ());
        }
        if (packet.getParticle().getType() != ParticleTypes.LARGE_SMOKE) return;
        // a hound's trail speed is -0.05, spread 0.1 (other large smoke uses -0.02 / -0.10)
        if (Math.abs(packet.getMaxSpeed() + 0.05f) > 0.001f || Math.abs(packet.getXDist() - 0.1f) > 0.001f) return;
        Hounds.INSTANCE.onPuff(packet.getX(), packet.getY(), packet.getZ());
    }
}