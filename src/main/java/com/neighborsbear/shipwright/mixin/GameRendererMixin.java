package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.client.HullPick;
import com.neighborsbear.shipwright.net.Payloads;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 선실 안에서도 바라보는 것이 잡히게, 거대한 배는 실제 모양으로 겨눈다 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;", at = @At("HEAD"))
    private void shipwright$begin(Entity viewer, double blocks, double entities, float partial, CallbackInfoReturnable<HitResult> cir) {
        Payloads.aiming = true;
    }

    @Inject(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;", at = @At("RETURN"), cancellable = true)
    private void shipwright$end(Entity viewer, double blocks, double entities, float partial, CallbackInfoReturnable<HitResult> cir) {
        Payloads.aiming = false;
        HitResult hull = HullPick.pick(viewer, entities, partial, cir.getReturnValue());
        if (hull != null) cir.setReturnValue(hull);
    }
}
