package com.frag.shifted.mixin;

import com.frag.shifted.client.features.loot.DropChance;
import com.frag.shifted.client.features.visual.ItemRenamer;
import com.frag.shifted.client.features.visual.SkillNumbers;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// item renames + drop chance + skill numbers
@Mixin(ChatComponent.class)
public class ChatDropMixin {
    @ModifyVariable(method = "addServerSystemMessage(Lnet/minecraft/network/chat/Component;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private Component shifted$renameDrop(Component message) {
        return SkillNumbers.INSTANCE.convert(DropChance.INSTANCE.add(message, ItemRenamer.INSTANCE.renameDropLine(message)));
    }
}