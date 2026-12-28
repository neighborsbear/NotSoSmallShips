package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.ship.Hulls;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** 엔티티와 부딪히는지 묻는 모든 곳에 거대한 배의 벽과 바닥을 더한다 */
@Mixin(EntityGetter.class)
public interface EntityGetterMixin {
    @Inject(method = "getEntityCollisions", at = @At("RETURN"), cancellable = true)
    private void shipwright$hull(@Nullable Entity entity, AABB box, CallbackInfoReturnable<List<VoxelShape>> cir) {
        if (!(this instanceof Level level) || box.getSize() < 1.0E-7) return;
        List<VoxelShape> hull = Hulls.shapes(level, entity, box);
        if (hull.isEmpty()) return;
        List<VoxelShape> all = new ArrayList<>(cir.getReturnValue());
        all.addAll(hull);
        cir.setReturnValue(all);
    }
}
