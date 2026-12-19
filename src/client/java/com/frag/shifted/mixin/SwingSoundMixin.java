package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.Assist;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// who swung at a boss
@Mixin(ClientPacketListener.class)
public class SwingSoundMixin {
    @Inject(method = "handleSoundEvent", at = @At("HEAD"), require = 0)
    private void shifted$swingSound(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) return;
        Assist.INSTANCE.onSound(packet.getSound().value(), new Vec3(packet.getX(), packet.getY(), packet.getZ()));
    }
}