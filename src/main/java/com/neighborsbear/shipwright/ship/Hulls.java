package com.neighborsbear.shipwright.ship;

import com.neighborsbear.shipwright.deck.Deck;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 거대한 배의 벽과 바닥. Small Ships의 충돌 상자는 속이 꽉 차 있어서 안에 들어갈 수 없으므로,
 * 거대한 배만은 부딪히는 일을 여기서 맡는다. 배끼리 부딪히고 포탄을 맞는 것은 그대로 Small Ships의 상자가 한다.
 */
public final class Hulls {
    private static final Map<Level, Set<GiantShip>> SHIPS = java.util.Collections.synchronizedMap(new WeakHashMap<>());

    static void add(GiantShip ship) {
        SHIPS.computeIfAbsent(ship.level(), level -> ConcurrentHashMap.newKeySet()).add(ship);
    }

    static void remove(GiantShip ship) {
        Set<GiantShip> ships = SHIPS.get(ship.level());
        if (ships != null) ships.remove(ship);
    }

    public static Set<GiantShip> in(Level level) {
        return SHIPS.getOrDefault(level, Set.of());
    }

    public static boolean near(GiantShip ship, AABB box) {
        HullDesign d = ship.design();
        double reach = d.length / 2 + 2;
        return !ship.isRemoved() && box.maxX > ship.getX() - reach && box.minX < ship.getX() + reach && box.maxZ > ship.getZ() - reach && box.minZ < ship.getZ() + reach
                && box.maxY > ship.getY() - d.draft - 1 && box.minY < ship.getY() + d.sternDeck + 2;
    }

    /** 이 상자와 겹치는 선체 조각들. 배 자신과 다른 배, 그 배에 탄 사람에게는 없다. */
    public static List<VoxelShape> shapes(Level level, @Nullable Entity mover, AABB box) {
        Set<GiantShip> ships = in(level);
        if (ships.isEmpty() || mover instanceof Ship || mover instanceof ShipPartEntity) return List.of();
        List<VoxelShape> out = new ArrayList<>();
        for (GiantShip ship : ships) {
            if (!near(ship, box) || mover != null && mover.isPassengerOfSameVehicle(ship)) continue;
            ship.design().grid.boxes(ship, box, one -> {
                if (one.intersects(box)) out.add(Shapes.create(one));
            });
        }
        return out;
    }

    /** 올라 있는 거대한 배 */
    @Nullable
    public static GiantShip under(Entity entity) {
        for (GiantShip ship : in(entity.level())) {
            if (!near(ship, entity.getBoundingBox())) continue;
            Vec3 local = Deck.toLocal(ship, entity.position());
            if (ship.design().aboard(local.x, local.y, local.z, 3)) return ship;
        }
        return null;
    }

    public static boolean onLadder(Entity entity) {
        for (GiantShip ship : in(entity.level())) {
            if (!near(ship, entity.getBoundingBox())) continue;
            Vec3 local = Deck.toLocal(ship, entity.position());
            if (ship.design().onLadder(local.x, local.y, local.z)) return true;
        }
        return false;
    }

    private Hulls() {
    }
}
