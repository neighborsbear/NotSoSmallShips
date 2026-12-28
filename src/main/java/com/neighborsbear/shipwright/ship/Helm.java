package com.neighborsbear.shipwright.ship;

import com.neighborsbear.shipwright.deck.Deck;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.abilities.Seatable;
import com.talhanation.smallships.world.entity.ship.seat.SeatType;
import com.talhanation.smallships.world.entity.ship.seat.ShipSeat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 타륜. 배를 모는 자리 바로 앞에 서 있고, 모는 사람은 앉지 않고 서서 잡는다. */
public final class Helm {
    /** 모는 자리에서 타륜까지, 타륜 축의 높이, 손잡이 끝까지의 반지름 */
    public static final float AHEAD = 0.75F, HUB = 0.95F, RADIUS = 0.68F;

    @Nullable
    public static ShipSeat seat(Ship ship) {
        if (ship instanceof Rowboat || !(ship instanceof Seatable seatable)) return null;
        for (ShipSeat seat : seatable.getSeats()) if (seat.type() == SeatType.DRIVER) return seat;
        return null;
    }

    /** 타륜 받침이 선 바닥의 배 좌표 */
    public static Vec3 foot(Ship ship, ShipSeat seat) {
        return new Vec3(seat.v() + AHEAD, ship.getBbHeight() - 0.1 + seat.y(), seat.h());
    }

    /** 타륜을 잡고 서 있는지 */
    public static boolean isSteering(Entity entity) {
        if (!(entity.getVehicle() instanceof Ship ship) || ship instanceof Rowboat || !(ship instanceof Seatable seatable)) return false;
        ShipSeat seat = seatable.getSeatOf(entity);
        return seat != null && seat.type() == SeatType.DRIVER;
    }

    /** 배 좌표의 선이 타륜에 닿는 거리. 닿지 않으면 음수. */
    public static double clip(Ship ship, Vec3 from, Vec3 way, double range) {
        ShipSeat seat = seat(ship);
        if (seat == null) return -1;
        Vec3 foot = foot(ship, seat);
        for (double t = 0; t < range; t += 0.05) {
            Vec3 at = from.add(way.scale(t)).subtract(foot);
            if (Math.abs(at.x) < 0.2 && Math.abs(at.z) < RADIUS && at.y > 0 && at.y < HUB + RADIUS) return t;
        }
        return -1;
    }

    /** 세계 좌표의 이 자리가 타륜인지 */
    public static boolean isAt(Ship ship, Vec3 world) {
        ShipSeat seat = seat(ship);
        return seat != null && Deck.toLocal(ship, world).subtract(foot(ship, seat).add(0, HUB * 0.7, 0)).length() < 1.1;
    }

    private Helm() {
    }
}
