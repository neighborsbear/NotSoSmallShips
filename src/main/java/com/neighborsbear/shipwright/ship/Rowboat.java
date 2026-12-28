package com.neighborsbear.shipwright.ship;

import com.neighborsbear.shipwright.Config;
import com.neighborsbear.shipwright.Content;
import com.talhanation.smallships.config.SmallShipsConfig;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.ShipUpgrade;
import com.talhanation.smallships.world.entity.ship.abilities.Ability;
import com.talhanation.smallships.world.entity.ship.abilities.Paddleable;
import com.talhanation.smallships.world.entity.ship.abilities.Seatable;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import com.talhanation.smallships.world.entity.ship.seat.ShipSeat;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;

/** 노 젓는 작은 배. 돛이 없어 바람과 상관없이 가고, 큰 배 뒤에 묶어 끌고 다닐 수 있다. */
public class Rowboat extends Ship implements Paddleable, Seatable, Ability {
    public static final String ID = "rowboat";
    public static final float LENGTH = 4.4F, BEAM = 1.8F, DRAFT = 0.3F, DECK = 0.35F;

    private static final List<ShipPartEntity.Definition> PARTS = List.of(
            ShipPartEntity.Definition.hull(-1.4F, -DRAFT, 0, 1.5F, DRAFT + DECK),
            ShipPartEntity.Definition.hull(0, -DRAFT, 0, 1.7F, DRAFT + DECK),
            ShipPartEntity.Definition.hull(1.4F, -DRAFT, 0, 1.4F, DRAFT + DECK));
    /** 앉는 널빤지의 높이. 배가 알려 주는 갑판 높이(0.2) 위로 더해진다. */
    private static final float BENCH = 0.1F;
    private static final List<ShipSeat> SEATS = List.of(
            ShipSeat.driver(0, -0.1F, BENCH, 0), ShipSeat.passenger(1, -1.4F, BENCH, 0), ShipSeat.passenger(2, 1.2F, BENCH, 0));

    public Rowboat(EntityType<? extends Boat> type, Level level) {
        super(type, level);
    }

    public static Rowboat summon(Level level, double x, double y, double z) {
        Rowboat boat = new Rowboat(Content.ROWBOAT.get(), level);
        boat.setPos(x, y, z);
        boat.xo = x;
        boat.yo = y;
        boat.zo = z;
        return boat;
    }

    /** 앞뒤 자리마다 배의 반폭. 뱃머리는 뾰족하고 고물은 잘려 있다. */
    public static float halfWidth(float v) {
        float t = (v + LENGTH / 2) / LENGTH;
        if (t < 0.35F) return BEAM / 2 * (0.72F + 0.28F * t / 0.35F);
        return t < 0.55F ? BEAM / 2 : BEAM / 2 * (1 - (float) Math.pow((t - 0.55F) / 0.45F, 2.2));
    }

    @Override
    public List<ShipPartEntity.Definition> getParts() {
        return PARTS;
    }

    @Override
    public List<ShipSeat> getSeats() {
        return SEATS;
    }

    @Override
    public float getOarFactor() {
        return 1;
    }

    @Override
    public float getRenderPoseHeight() {
        return 0;
    }

    @Override
    public BiomeModifierType getBiomeModifierType() {
        return BiomeModifierType.NONE;
    }

    @Override
    public SmallShipsConfig.ShipAttributes getConfiguredAttributes() {
        return Config.ROWBOAT_ATTRIBUTES;
    }

    @Override
    public Map<ShipUpgrade, Integer> getUpgradeCosts() {
        return Map.of();
    }

    @Override
    protected void waterSplash() {
    }
}
