package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.BossTracker;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// bundled pings aren't server ticks
@Mixin(ClientPacketListener.class)
public class PingMixin {
    @WrapOperation(method = "handleBundlePacket", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/Packet;handle(Lnet/minecraft/network/PacketListener;)V"))
    private void shifted$bundled(Packet<?> packet, PacketListener listener, Operation<Void> original) {
        BossTracker.INSTANCE.setBundled(packet instanceof ClientboundPingPacket);
        try {
            original.call(packet, listener);
        } finally {
            BossTracker.INSTANCE.setBundled(false);
        }
    }
}