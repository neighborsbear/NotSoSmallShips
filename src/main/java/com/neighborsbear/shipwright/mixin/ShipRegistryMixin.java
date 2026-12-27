package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.Config;
import com.talhanation.smallships.api.ShipRegistry;
import com.talhanation.smallships.api.ShipType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 조선소에서 완성된 배가 바로 나오지 않게 한다. 수리와 업그레이드는 그대로 조선소에서 한다. */
@Mixin(value = ShipRegistry.class, remap = false)
public abstract class ShipRegistryMixin {
    @Inject(method = "isBuildable", at = @At("HEAD"), cancellable = true)
    private static void shipwright$onlyAtBerth(ShipType type, CallbackInfoReturnable<Boolean> cir) {
        if (Config.SERVER.isLoaded() && Config.DISABLE_INSTANT_BUILD.get()) cir.setReturnValue(false);
    }
}
