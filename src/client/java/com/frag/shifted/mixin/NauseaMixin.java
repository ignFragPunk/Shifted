package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.Aggro;
import com.frag.shifted.client.features.visual.NauseaRemover;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// nausea tells aggro you're in the mania, then gets blocked
@Mixin(ClientPacketListener.class)
public class NauseaMixin {
    @Inject(method = "handleUpdateMobEffect", at = @At("HEAD"), cancellable = true)
    private void shifted$nausea(ClientboundUpdateMobEffectPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) return;
        if (!MobEffects.NAUSEA.equals(packet.getEffect())) return;
        Aggro.INSTANCE.nausea(packet.getEntityId());
        if (NauseaRemover.INSTANCE.block(packet.getEntityId())) ci.cancel();
    }
}