package com.frag.shifted.mixin;

import com.frag.shifted.client.features.vampire.Impel;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// impel right click on the subtitle
@Mixin(Hud.class)
public class SubtitleMixin {
    @WrapOperation(
            method = "extractTitle",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Hud;subtitle:Lnet/minecraft/network/chat/Component;", opcode = Opcodes.GETFIELD)
    )
    private Component shifted$impel(Hud instance, Operation<Component> original) {
        return Impel.INSTANCE.modify(original.call(instance));
    }
}