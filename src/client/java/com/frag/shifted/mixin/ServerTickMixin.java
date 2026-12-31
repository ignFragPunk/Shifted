package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.BossTracker;
import com.frag.shifted.client.features.visual.Perf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// hypixel tps
@Mixin(ClientCommonPacketListenerImpl.class)
public class ServerTickMixin {
    @Inject(method = "handlePing", at = @At("HEAD"), require = 0)
    private void shifted$serverTick(ClientboundPingPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread() || BossTracker.INSTANCE.getBundled()) return;
        BossTracker.INSTANCE.ping();
        Perf.INSTANCE.tick();
    }
}