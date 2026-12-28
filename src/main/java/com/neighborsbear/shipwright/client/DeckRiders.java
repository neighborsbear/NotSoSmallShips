package com.neighborsbear.shipwright.client;

import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.deck.Deck;
import com.neighborsbear.shipwright.net.Payloads;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/** 남의 배 위 자리를 이 화면에 보이는 배에 맞춘다. 배와 따로 늦게 도착해서 뒤로 밀려 보이는 것을 막는다. */
@EventBusSubscriber(modid = Shipwright.ID, value = Dist.CLIENT)
public final class DeckRiders {
    private static final int KEEP = 8;

    private static final class Rider {
        int ship, left;
        Vec3 target, now;
    }

    private static final Map<Integer, Rider> RIDERS = new HashMap<>();

    public static void receive(Payloads.DeckSpots spots) {
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(spots.ship()) instanceof Ship ship)) return;
        for (Payloads.Spot spot : spots.spots()) {
            Entity entity = level.getEntity(spot.entity());
            if (entity == null || entity == Minecraft.getInstance().player || !(entity instanceof LivingEntity)) continue;
            Rider rider = RIDERS.computeIfAbsent(spot.entity(), id -> new Rider());
            if (rider.now == null || rider.ship != spots.ship()) rider.now = Deck.toLocal(ship, entity.position());
            rider.ship = spots.ship();
            rider.target = new Vec3(spot.at());
            rider.left = KEEP;
        }
    }

    /** 배가 이번 틱의 자리로 옮겨진 뒤, 그 위의 사람들을 다시 세운다 */
    public static void place(Ship ship) {
        if (ship instanceof GiantShip) WheelRenderer.tick(ship);
        if (RIDERS.isEmpty()) return;
        for (Iterator<Map.Entry<Integer, Rider>> it = RIDERS.entrySet().iterator(); it.hasNext(); ) {
            var one = it.next();
            Rider rider = one.getValue();
            Entity entity = ship.level().getEntity(one.getKey());
            if (entity == null) {
                it.remove();
                continue;
            }
            if (rider.ship != ship.getId()) continue;
            if (rider.left-- <= 0 || entity.isPassenger()) {
                it.remove();
                continue;
            }
            Vec3 step = rider.target.subtract(rider.now).scale(0.4);
            rider.now = rider.now.add(step);
            entity.setPos(Deck.toWorld(ship, rider.now.x, rider.now.y, rider.now.z));
            // 다리는 갑판 위에서 걸은 만큼만 움직인다
            if (entity instanceof LivingEntity living && step.horizontalDistance() > 0.01) living.walkAnimation.update(Math.min(1, (float) step.horizontalDistance() * 4), 0.4F);
        }
    }

    /** 바닐라가 늦게 온 위치로 끌고 가지 않게 하고, 고개와 몸의 방향만 따르게 둔다 */
    @SubscribeEvent
    public static void beforeTick(EntityTickEvent.Pre event) {
        if (!event.getEntity().level().isClientSide() || RIDERS.isEmpty() || !RIDERS.containsKey(event.getEntity().getId())) return;
        Entity entity = event.getEntity();
        entity.lerpTo(entity.getX(), entity.getY(), entity.getZ(), entity.lerpTargetYRot(), entity.lerpTargetXRot(), 2);
    }

    private DeckRiders() {
    }
}
