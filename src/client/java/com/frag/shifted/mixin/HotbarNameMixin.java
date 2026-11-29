package com.frag.shifted.mixin;

import com.frag.shifted.client.features.visual.ItemRenamer;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// shows rename on hotbar
@Mixin(Hud.class)
public class HotbarNameMixin {
    @ModifyExpressionValue(method = "extractSelectedItemName",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"),
            require = 0)
    private Component shifted$rename(Component name) {
        return ItemRenamer.INSTANCE.rename(name);
    }
}