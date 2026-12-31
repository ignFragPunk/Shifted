package com.frag.shifted.mixin;

import com.frag.shifted.client.features.visual.Perf;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// answer to our ping
@Mixin(ClientPacketListener.class)
public class PongMixin {
    @Inject(method = "handlePongResponse", at = @At("HEAD"))
    private void shifted$pong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
        Perf.INSTANCE.pong(packet.time());
    }
}