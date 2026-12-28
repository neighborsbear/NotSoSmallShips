package com.neighborsbear.shipwright.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.neighborsbear.shipwright.ship.Helm;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 타륜을 잡은 사람은 앉지 않고 선다 */
@Mixin(LivingEntityRenderer.class)
public abstract class StandingMixin {
    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/model/EntityModel;riding:Z", opcode = Opcodes.PUTFIELD))
    private void shipwright$stand(EntityModel<?> model, boolean riding, Operation<Void> original, @Local(argsOnly = true) LivingEntity entity) {
        original.call(model, riding && !Helm.isSteering(entity));
    }
}
