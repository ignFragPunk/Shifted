package com.frag.shifted.mixin;

import com.frag.shifted.client.features.visual.NauseaRemover;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// blocks nausea
@Mixin(ClientPacketListener.class)
public class NauseaMixin {
    @Inject(method = "handleUpdateMobEffect", at = @At("HEAD"), cancellable = true)
    private void shifted$noNausea(ClientboundUpdateMobEffectPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) return;
        if (MobEffects.NAUSEA.equals(packet.getEffect()) && NauseaRemover.INSTANCE.block(packet.getEntityId())) {
            ci.cancel();
        }
    }
}