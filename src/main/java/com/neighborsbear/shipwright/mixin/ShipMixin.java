package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.ice.IceBreaking;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Ship.class, remap = false)
public abstract class ShipMixin {
    @Inject(method = "canBreakThrough", at = @At("HEAD"), cancellable = true)
    private void shipwright$ice(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        Boolean pass = IceBreaking.canPass((Ship) (Object) this, state);
        if (pass != null) cir.setReturnValue(pass);
    }

    /** Small Ships가 얼음을 물로 바꾸기 전에 먼저 처리한다. 남는 것은 연잎뿐이다. */
    @Inject(method = "tickBreakThrough", at = @At("HEAD"))
    private void shipwright$breakIce(CallbackInfo ci) {
        IceBreaking.tick((Ship) (Object) this);
    }
}
