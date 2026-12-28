package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.net.Payloads;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 거대한 배의 선체 상자는 속이 차 있어서, 몸이 부딪히고 손이 닿는 일은 실제 모양에 맡긴다. 돛대는 그대로다. */
@Mixin(value = ShipPartEntity.class, remap = false)
public abstract class ShipPartMixin {
    @Shadow
    public abstract Ship getParent();

    @Shadow
    public abstract boolean isMast();

    @Inject(method = "canBeCollidedWith", at = @At("HEAD"), cancellable = true)
    private void shipwright$hollow(CallbackInfoReturnable<Boolean> cir) {
        if (!isMast() && getParent() instanceof GiantShip) cir.setReturnValue(false);
    }

    @Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
    private void shipwright$aim(CallbackInfoReturnable<Boolean> cir) {
        if (Payloads.aiming && !isMast() && getParent() instanceof GiantShip) cir.setReturnValue(false);
    }
}
