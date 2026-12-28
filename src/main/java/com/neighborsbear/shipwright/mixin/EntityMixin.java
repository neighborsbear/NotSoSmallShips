package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.ship.Hulls;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 거대한 배 가까이에서는 선체 조각까지 넣고 바닐라와 같은 순서로 부딪힌다. 최적화 모드가 이 메서드의 안쪽을
 * 바꿔도 배를 뚫고 떨어지지 않게 하려고 앞에서 끝낸다. 배가 없는 곳에서는 아무것도 바뀌지 않는다.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Shadow
    private static List<VoxelShape> collectColliders(@Nullable Entity entity, Level level, List<VoxelShape> shapes, AABB box) {
        throw new AssertionError();
    }

    @Shadow
    private static float[] collectCandidateStepUpHeights(AABB box, List<VoxelShape> shapes, float step, float skip) {
        throw new AssertionError();
    }

    @Shadow
    private static Vec3 collideWithShapes(Vec3 way, AABB box, List<VoxelShape> shapes) {
        throw new AssertionError();
    }

    @Inject(method = "collide", at = @At("HEAD"), cancellable = true)
    private void shipwright$hull(Vec3 way, CallbackInfoReturnable<Vec3> cir) {
        Entity self = (Entity) (Object) this;
        if (Hulls.in(self.level()).isEmpty()) return;
        float step = self.maxUpStep();
        AABB box = self.getBoundingBox();
        // 계단을 오를 때 볼 곳까지 한 번에 모은다
        AABB around = box.expandTowards(way).expandTowards(0, step, 0).inflate(1.0E-4);
        if (Hulls.shapes(self.level(), self, around).isEmpty()) return;
        List<VoxelShape> solid = self.level().getEntityCollisions(self, around);
        Vec3 went = way.lengthSqr() == 0 ? way : Entity.collideBoundingBox(self, way, box, self.level(), solid);
        boolean landed = way.y != went.y && way.y < 0;
        if (step > 0 && (landed || self.onGround()) && (way.x != went.x || way.z != went.z)) {
            AABB from = landed ? box.move(0, went.y, 0) : box;
            AABB sweep = from.expandTowards(way.x, step, way.z);
            if (!landed) sweep = sweep.expandTowards(0, -1.0E-5F, 0);
            List<VoxelShape> all = collectColliders(self, self.level(), solid, sweep);
            for (float up : collectCandidateStepUpHeights(from, all, step, (float) went.y)) {
                Vec3 climbed = collideWithShapes(new Vec3(way.x, up, way.z), from, all);
                if (climbed.horizontalDistanceSqr() > went.horizontalDistanceSqr()) {
                    cir.setReturnValue(climbed.add(0, from.minY - box.minY, 0));
                    return;
                }
            }
        }
        cir.setReturnValue(went);
    }
}
