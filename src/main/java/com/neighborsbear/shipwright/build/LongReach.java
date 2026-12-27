package com.neighborsbear.shipwright.build;

import com.neighborsbear.shipwright.Shipwright;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** 물 위의 큰 배에 손이 닿게, 짓는 배 곁에서 그 재료를 들고 있는 동안만 팔을 길게 한다. 배를 짓는 것 말고는 쓸 수 없다. */
@EventBusSubscriber(modid = Shipwright.ID)
public final class LongReach {
    private static final double EXTRA = 28;
    private static final double NEAR = 48;
    private static final AttributeModifier MODIFIER = new AttributeModifier(Shipwright.id("shipbuilding_reach"), EXTRA, AttributeModifier.Operation.ADD_VALUE);
    /** 짓는 중인 건조대. 서버 것만 담는다. */
    private static final Map<BerthBlockEntity, Boolean> ACTIVE = new WeakHashMap<>();

    static void track(BerthBlockEntity berth) {
        ACTIVE.put(berth, true);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 5 != 0) return;
        AttributeInstance reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        if (reach == null) return;
        boolean want = false;
        for (BerthBlockEntity berth : ACTIVE.keySet()) {
            if (berth.isRemoved() || berth.getLevel() != player.level() || !berth.isBuilding() || berth.isFinished()) continue;
            if (player.distanceToSqr(berth.spot().getCenter()) > NEAR * NEAR || !berth.accepts(player.getMainHandItem())) continue;
            want = true;
            break;
        }
        if (want != reach.hasModifier(MODIFIER.id())) {
            if (want) reach.addTransientModifier(MODIFIER);
            else reach.removeModifier(MODIFIER.id());
        }
    }

    private static boolean tooFar(Player player, net.minecraft.world.entity.Entity target) {
        AttributeInstance reach = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        return reach != null && reach.hasModifier(MODIFIER.id()) && !(target instanceof BuildSite)
                && !target.getBoundingBox().inflate(reach.getValue() - EXTRA + 1).contains(player.getEyePosition());
    }

    @SubscribeEvent
    public static void attack(AttackEntityEvent event) {
        if (tooFar(event.getEntity(), event.getTarget())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (tooFar(event.getEntity(), event.getTarget())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void interactAt(PlayerInteractEvent.EntityInteractSpecific event) {
        if (tooFar(event.getEntity(), event.getTarget())) event.setCanceled(true);
    }

    private LongReach() {
    }
}
