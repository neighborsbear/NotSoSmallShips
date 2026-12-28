package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.client.WheelRenderer;
import com.neighborsbear.shipwright.ship.Helm;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 두 손을 타륜에 올리고, 타륜이 도는 대로 번갈아 움직인다 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    @Shadow
    @Final
    public ModelPart rightArm;
    @Shadow
    @Final
    public ModelPart leftArm;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void shipwright$hands(LivingEntity entity, float walk, float speed, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (!Helm.isSteering(entity)) return;
        float sway = Mth.sin(WheelRenderer.angle((Ship) entity.getVehicle(), 1) * Mth.DEG_TO_RAD * 0.75F) * 0.35F;
        rightArm.xRot = -1.15F + sway;
        leftArm.xRot = -1.15F - sway;
        rightArm.yRot = -0.12F;
        leftArm.yRot = 0.12F;
        rightArm.zRot = leftArm.zRot = 0;
    }
}
