package com.frag.shifted.mixin;

import com.frag.shifted.client.features.visual.FrontView;
import net.minecraft.client.CameraType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// f5 goes from the back view straight to first person
@Mixin(CameraType.class)
public class FrontViewMixin {
    @Inject(method = "cycle", at = @At("RETURN"), cancellable = true)
    private void shifted$skipFront(CallbackInfoReturnable<CameraType> cir) {
        cir.setReturnValue(FrontView.INSTANCE.next(cir.getReturnValue()));
    }
}