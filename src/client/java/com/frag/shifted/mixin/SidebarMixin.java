package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.QuestXp;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// hypixel changed the kills line
@Mixin(ClientPacketListener.class)
public class SidebarMixin {
    @Inject(method = "handleSetPlayerTeamPacket", at = @At("TAIL"))
    private void shifted$line(ClientboundSetPlayerTeamPacket packet, CallbackInfo ci) {
        packet.getParameters().ifPresent(p -> {
            if ((p.playerPrefix().getString() + p.playerSuffix().getString()).replaceAll("§.", "").contains("Kills")) QuestXp.INSTANCE.line();
        });
    }
}