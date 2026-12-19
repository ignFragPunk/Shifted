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
        if (packet.particle().getType() == ParticleTypes.HEART) BossTracker.INSTANCE.onHeart(packet.x(), packet.z());
        // a spring's trail speed is 0.06, spread 0.2
        if (packet.particle().getType() == ParticleTypes.SMOKE && Math.abs(packet.xMaxSpeed() - 0.06f) < 0.001f && Math.abs(packet.xDist() - 0.2f) < 0.001f) {
            BossTracker.INSTANCE.onSpringPuff(packet.x(), packet.y(), packet.z());
        }
        if (packet.particle().getType() != ParticleTypes.LARGE_SMOKE) return;
        // a hound's trail speed is -0.05, spread 0.1 (other large smoke uses -0.02 / -0.10)
        if (Math.abs(packet.xMaxSpeed() + 0.05f) > 0.001f || Math.abs(packet.xDist() - 0.1f) > 0.001f) return;
        Hounds.INSTANCE.onPuff(packet.x(), packet.y(), packet.z());
    }
}