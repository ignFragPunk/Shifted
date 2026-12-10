package com.frag.shifted.mixin;

import com.frag.shifted.client.utils.DepthGlow;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// blocks' depth for our glow
@Mixin(LevelRenderer.class)
public abstract class OutlineDepthMixin {
    @ModifyArg(method = "executeSolid", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;executeSolid(Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
    private RenderPass shifted$split(RenderPass pass) {
        return DepthGlow.INSTANCE.split(pass);
    }

    @ModifyVariable(method = "executeClassicTransparency", at = @At("HEAD"), argsOnly = true)
    private RenderPass shifted$pass(RenderPass pass) {
        return DepthGlow.INSTANCE.pass(pass);
    }

    @Inject(method = "executeOutline", at = @At("HEAD"))
    private void shifted$close(CallbackInfo ci) {
        DepthGlow.INSTANCE.close();
    }

    @Inject(method = "executeOit", at = @At("HEAD"))
    private void shifted$closeOit(CallbackInfo ci) {
        DepthGlow.INSTANCE.close();
    }

    @ModifyArg(method = "executeOutline", at = @At(value = "INVOKE",
            target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"),
            index = 3)
    private GpuTextureView shifted$depth(GpuTextureView depth) {
        return DepthGlow.INSTANCE.depth(depth);
    }
}