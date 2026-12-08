package com.frag.shifted.mixin;

import com.frag.shifted.client.features.slayers.ClickOrder;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// runs your presses in your order, one mc would move earlier waits 1 tick with everything after it
@Mixin(Minecraft.class)
public class ClickOrderMixin {
    @Shadow
    private int rightClickDelay;

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void shifted$startTick(CallbackInfo ci) {
        ClickOrder.INSTANCE.startTick();
        if (ClickOrder.INSTANCE.holdsUse() && rightClickDelay == 0) rightClickDelay = 1;
    }

    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V"))
    private void shifted$waitAttack(Minecraft mc, boolean down, Operation<Void> original) {
        if (!down || !ClickOrder.INSTANCE.holdsAttack()) original.call(mc, down);
    }

    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z"))
    private boolean shifted$hold(KeyMapping key, Operation<Boolean> original) {
        if (ClickOrder.INSTANCE.hold(key)) return false; // stays queued for the next tick
        return original.call(key);
    }
}