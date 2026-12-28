package com.neighborsbear.shipwright.ship;

import com.neighborsbear.shipwright.Config;
import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.net.Payloads;
import com.talhanation.smallships.config.SmallShipsConfig;
import com.talhanation.smallships.world.entity.ship.ContainerShip;
import com.talhanation.smallships.world.entity.ship.ShipUpgrade;
import com.talhanation.smallships.world.entity.ship.abilities.Ability;
import com.talhanation.smallships.world.entity.ship.abilities.Cannonable;
import com.talhanation.smallships.world.entity.ship.abilities.Sailable;
import com.talhanation.smallships.world.entity.ship.abilities.Seatable;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import com.talhanation.smallships.world.entity.ship.seat.ShipSeat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;

/** 설계도 하나로 움직이는 거대한 배. 항해, 전투, 침몰, 업그레이드는 Small Ships가 그대로 맡는다. */
public abstract class GiantShip extends ContainerShip implements Sailable, Cannonable, Seatable, Ability {
    protected GiantShip(EntityType<? extends Boat> type, Level level, int slots) {
        super(type, level, slots);
    }

    public abstract HullDesign design();

    protected static <T extends GiantShip> T place(T ship, double x, double y, double z) {
        ship.setPos(x, y, z);
        ship.xo = x;
        ship.yo = y;
        ship.zo = z;
        return ship;
    }

    /** 방금 사람이 손을 댄 자리와 그때. 타륜을 잡아야만 키를 잡게 하려고 기억한다. */
    private Vec3 touched;
    private long touchedAt = Long.MIN_VALUE;

    public void touch(Vec3 at) {
        touched = at;
        touchedAt = level().getGameTime();
    }

    private boolean awayFromHelm() {
        return touched != null && touchedAt == level().getGameTime() && !Helm.isAt(this, touched);
    }

    /** 사람이 타륜이 아닌 곳을 눌렀으면 키를 잡지 않고 가까운 자리에 앉는다. 다른 모드의 선원은 원래대로 한다. */
    @Override
    public ShipSeat findSeatAt(Vec3 at, boolean includeDriver) {
        return Seatable.super.findSeatAt(at, includeDriver && !awayFromHelm());
    }

    /** 배 안을 돌아다니다 벽을 눌러도 먼 자리로 끌려가 앉지 않게 한다 */
    @Override
    public boolean canAddPassenger(Entity entity) {
        if (entity instanceof Player && awayFromHelm() && Hulls.under(entity) == this) {
            ShipSeat seat = Seatable.super.findSeatAt(touched, false);
            if (seat == null || seat.getWorldPosition(this).add(0, 1.15, 0).distanceTo(touched) > 1.6) return false;
        }
        return super.canAddPassenger(entity);
    }

    /** 가운데에 있는 작은 상자가 선실을 가로막지 않게 한다. 맞는 일은 선체 상자들이 맡는다. */
    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return !Payloads.aiming && super.isPickable();
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        Hulls.add(this);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        Hulls.remove(this);
    }

    @Override
    public List<ShipPartEntity.Definition> getParts() {
        return design().parts;
    }

    @Override
    public List<ShipSeat> getSeats() {
        return design().seats;
    }

    @Override
    public CannonPosition getCannonPosition(int index) {
        return design().cannons.get(index);
    }

    @Override
    public byte getMaxCannonPerSide() {
        return (byte) design().gunsPerSide;
    }

    @Override
    public boolean isEffectedByCannonPenalty() {
        return false;
    }

    @Override
    public double getCannonAimY() {
        return design().deck + 2.5D;
    }

    @Override
    public BiomeModifierType getBiomeModifierType() {
        return BiomeModifierType.NONE;
    }

    @Override
    public float getRenderPoseHeight() {
        return HullDesign.POSE_HEIGHT;
    }

    @Override
    public float getCannonHeightOffset() {
        return HullDesign.CANNON_HEIGHT_OFFSET;
    }

    @Override
    public float getHeadWindMultiplier() {
        return 0.0F;
    }

    @Override
    public float getSideWindMultiplier() {
        return 0.8F;
    }

    @Override
    public float getTailWindMultiplier() {
        return 1.5F;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(design().length / 2 + 4, 40, design().length / 2 + 4);
    }

    @Override
    protected void waterSplash() {
        Vec3 forward = Vec3.directionFromRotation(0, getYRot());
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        HullDesign d = design();
        for (int i = 0; i < 8; i++) {
            double v = d.length / 2 - 2 - random.nextDouble() * d.length * 0.3;
            double h = (random.nextBoolean() ? 1 : -1) * (Math.max(0.5, d.halfWidth((float) v, 0)) + 0.3);
            level().addParticle(ParticleTypes.SPLASH, getX() + forward.x * v + side.x * h, getY() + 0.3, getZ() + forward.z * v + side.z * h, 0, 0.1, 0);
        }
    }

    public static class ShipOfTheLine extends GiantShip {
        public static final String ID = "ship_of_the_line";
        private static final Map<ShipUpgrade, Integer> COSTS = Map.of(ShipUpgrade.IRON_SCANTLINGS, 32, ShipUpgrade.COTTON_SAILS, 16, ShipUpgrade.COPPER_PLATING, 24);

        public ShipOfTheLine(EntityType<? extends Boat> type, Level level) {
            super(type, level, 54 * 8);
        }

        public static ShipOfTheLine summon(Level level, double x, double y, double z) {
            return place(new ShipOfTheLine(Content.SHIP_OF_THE_LINE.get(), level), x, y, z);
        }

        @Override
        public HullDesign design() {
            return Designs.LINE;
        }

        @Override
        public SmallShipsConfig.ShipAttributes getConfiguredAttributes() {
            return Config.LINE_ATTRIBUTES;
        }

        @Override
        public Map<ShipUpgrade, Integer> getUpgradeCosts() {
            return COSTS;
        }
    }

    public static class TreasureShip extends GiantShip {
        public static final String ID = "treasure_ship";
        private static final Map<ShipUpgrade, Integer> COSTS = Map.of(ShipUpgrade.IRON_SCANTLINGS, 64, ShipUpgrade.COTTON_SAILS, 32, ShipUpgrade.COPPER_PLATING, 48);

        public TreasureShip(EntityType<? extends Boat> type, Level level) {
            super(type, level, 54 * 16);
        }

        public static TreasureShip summon(Level level, double x, double y, double z) {
            return place(new TreasureShip(Content.TREASURE_SHIP.get(), level), x, y, z);
        }

        @Override
        public HullDesign design() {
            return Designs.TREASURE;
        }

        @Override
        public SmallShipsConfig.ShipAttributes getConfiguredAttributes() {
            return Config.TREASURE_ATTRIBUTES;
        }

        @Override
        public Map<ShipUpgrade, Integer> getUpgradeCosts() {
            return COSTS;
        }
    }
}
