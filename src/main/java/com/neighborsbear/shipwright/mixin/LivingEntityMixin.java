package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.ship.Hulls;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 뱃전에 늘어뜨린 줄사다리를 진짜 사다리처럼 오르내린다 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void shipwright$ladder(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!self.isSpectator() && !self.isPassenger() && Hulls.onLadder(self)) cir.setReturnValue(true);
    }
}
