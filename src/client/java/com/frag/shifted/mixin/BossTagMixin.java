package com.frag.shifted.mixin;

import com.frag.shifted.client.features.loot.DropSource;
import com.frag.shifted.client.features.slayers.BossRate;
import com.frag.shifted.client.features.vampire.BossTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

// name tags, deaths and hits
@Mixin(ClientPacketListener.class)
public class BossTagMixin {
    @Inject(method = "handleSetEntityData", at = @At("HEAD"), require = 0)
    private void shifted$names(ClientboundSetEntityDataPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) return; // this runs twice, netty first then the game thread
        for (SynchedEntityData.DataValue<?> value : packet.packedItems()) {
            if (value.value() instanceof Optional<?> name && name.orElse(null) instanceof Component text) {
                BossTracker.INSTANCE.nametag(packet.id(), text.getString());
            }
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("TAIL"), require = 0)
    private void shifted$death(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        Entity entity = packet.getEntity(Minecraft.getInstance().level);
        if (entity != null && packet.getEventId() == 3) BossRate.INSTANCE.died(entity.getId()); // 3 = death
    }

    @Inject(method = "handleHurtAnimation", at = @At("TAIL"), require = 0)
    private void shifted$hit(ClientboundHurtAnimationPacket packet, CallbackInfo ci) {
        DropSource.INSTANCE.setLastHit(packet.id());
    }
}