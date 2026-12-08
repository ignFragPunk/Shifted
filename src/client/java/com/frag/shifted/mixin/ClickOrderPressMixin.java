package com.frag.shifted.mixin;

import com.frag.shifted.client.features.slayers.ClickOrder;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// sees every key and mouse press, so ClickOrder knows what came first
@Mixin(KeyMapping.class)
public class ClickOrderPressMixin {
    @Inject(method = "click", at = @At("HEAD"))
    private static void shifted$press(InputConstants.Key key, CallbackInfo ci) {
        ClickOrder.INSTANCE.onPress(key);
    }
}