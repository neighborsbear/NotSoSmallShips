package com.neighborsbear.shipwright.client;

import com.neighborsbear.shipwright.deck.Deck;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.neighborsbear.shipwright.ship.Helm;
import com.neighborsbear.shipwright.ship.Hulls;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 바라보는 곳에 거대한 배의 벽, 바닥, 타륜이 먼저 닿는지 본다 */
public final class HullPick {
    @Nullable
    public static HitResult pick(Entity viewer, double range, float partial, HitResult found) {
        Vec3 eye = viewer.getEyePosition(partial), look = viewer.getViewVector(partial);
        double best = found.getType() == HitResult.Type.MISS ? range : Math.min(range, found.getLocation().distanceTo(eye));
        GiantShip hit = null;
        for (GiantShip ship : Hulls.in(viewer.level())) {
            if (!Hulls.near(ship, new AABB(eye, eye).inflate(range))) continue;
            Vec3 from = Deck.toLocal(ship, eye), way = Deck.toLocal(ship, eye.add(look)).subtract(from);
            double wheel = Helm.clip(ship, from, way, best), wall = ship.design().grid.clip(from, way, best);
            double t = wheel >= 0 && (wall < 0 || wheel < wall) ? wheel : wall;
            // 이미 타륜을 잡고 있으면 타륜 너머를 겨눈다
            if (wheel >= 0 && viewer.getVehicle() == ship) t = wall;
            if (t < 0 || t >= best) continue;
            best = t;
            hit = ship;
        }
        if (hit == null) return null;
        Vec3 at = eye.add(look.scale(best));
        GiantShip ship = hit;
        ShipPartEntity nearest = null;
        double least = Double.MAX_VALUE;
        for (ShipPartEntity part : viewer.level().getEntitiesOfClass(ShipPartEntity.class, new AABB(at, at).inflate(3), part -> part.getParent() == ship && !part.isMast())) {
            double far = part.getBoundingBox().distanceToSqr(at);
            if (far >= least) continue;
            least = far;
            nearest = part;
        }
        return nearest == null ? null : new EntityHitResult(nearest, at);
    }

    private HullPick() {
    }
}
