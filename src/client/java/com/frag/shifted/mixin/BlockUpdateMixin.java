package com.frag.shifted.mixin;

import com.frag.shifted.client.features.rift.CruxHelper;
import com.frag.shifted.client.features.vampire.ManiaHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// block change for mania and crux helper
@Mixin(ClientPacketListener.class)
public class BlockUpdateMixin {
    @Inject(method = "handleBlockUpdate", at = @At("HEAD"))
    private void shifted$blockUpdate(ClientboundBlockUpdatePacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) return;
        ManiaHelper.INSTANCE.feed(packet.getPos(), packet.getBlockState());
        CruxHelper.INSTANCE.feed(packet.getPos(), packet.getBlockState());
    }

    @Inject(method = "handleChunkBlocksUpdate", at = @At("HEAD"))
    private void shifted$sectionUpdate(ClientboundSectionBlocksUpdatePacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) return;
        packet.runUpdates((pos, state) -> {
            ManiaHelper.INSTANCE.feed(pos, state);
            CruxHelper.INSTANCE.feed(pos, state);
        });
    }
}