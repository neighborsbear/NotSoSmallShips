package com.neighborsbear.shipwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.neighborsbear.shipwright.ship.GiantShip;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Small Ships는 밖에서 볼 때 배 가운데를 중심으로 돌게 하는데, 거대한 배에서는 타륜을 잡은 자신이 화면 밖으로 나간다.
 * 그래서 거대한 배만 타고 있는 사람을 중심에 둔다. 우선순위를 낮춰 Small Ships가 바꾼 값을 마지막에 되돌린다.
 */
@Mixin(value = Camera.class, priority = 500)
public abstract class CameraMixin {
    @WrapOperation(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(DDD)V", ordinal = 0))
    private void shipwright$aroundRider(Camera camera, double x, double y, double z, Operation<Void> original,
                                        @Local(argsOnly = true) Entity entity, @Local(argsOnly = true, ordinal = 0) boolean detached, @Local(argsOnly = true) float partial) {
        if (detached && entity.getVehicle() instanceof GiantShip) original.call(camera, Mth.lerp(partial, entity.xo, entity.getX()), y, Mth.lerp(partial, entity.zo, entity.getZ()));
        else original.call(camera, x, y, z);
    }
}
