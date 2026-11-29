package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.BossTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

// boss tracker
@Mixin(ClientPacketListener.class)
public class BossTagMixin {
    @Inject(method = "handleSetEntityData", at = @At("HEAD"), require = 0)
    private void shifted$names(ClientboundSetEntityDataPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) return;   // HEAD runs twice, netty thread first then the game thread
        for (SynchedEntityData.DataValue<?> value : packet.packedItems()) {
            if (value.value() instanceof Optional<?> name && name.orElse(null) instanceof Component text) {
                BossTracker.INSTANCE.onName(packet.id(), text.getString());
            }
        }
    }
}