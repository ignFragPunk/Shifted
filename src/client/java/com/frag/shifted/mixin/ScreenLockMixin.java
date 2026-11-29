package com.frag.shifted.mixin;

import com.frag.shifted.client.features.slayers.InvLock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// the inventory and ESC keys are locked here
@Mixin(Minecraft.class)
public class ScreenLockMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void shifted$lock(Screen screen, CallbackInfo ci) {
        if (InvLock.INSTANCE.blocks(screen)) ci.cancel();
    }
}