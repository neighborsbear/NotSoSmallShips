package com.neighborsbear.shipwright.deck;

import com.neighborsbear.shipwright.build.SiteLayout;
import com.neighborsbear.shipwright.net.Payloads;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.neighborsbear.shipwright.ship.HullDesign;
import com.neighborsbear.shipwright.ship.Hulls;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 갑판에 선 사람과 동물과 물건을 배와 함께 옮기고 돌린다. 배 한 척에 하나씩, 서버와 클라이언트에 따로 있다.
 *
 * 사람의 위치는 그 사람의 클라이언트가 정하므로 거기서 옮긴다. 배와 사람의 위치는 저마다 다른 만큼 늦게 도착해서,
 * 그대로 두면 남의 화면에서는 뒤로 밀려 보인다. 그래서 배를 기준으로 한 자리를 따로 알려 준다.
 */
public final class DeckRide {
    /** 뛰어올라도 이 높이까지는 배에 탄 것으로 본다 */
    private static final double JUMP = 3;
    private static final int REPORT_TICKS = 10, AFTER_STOP = 20;

    private record Report(Ship ship, Vec3 local, long time) {}

    /** 서버: 사람마다 스스로 알려 온 배 위의 자리 */
    private static final Map<Player, Report> REPORTS = new WeakHashMap<>();

    private double x = Double.NaN, y, z;
    private float yaw;
    private long lastMoved = Long.MIN_VALUE / 2;
    private final Set<Integer> aboard = new HashSet<>();

    /** 배와 충돌 상자가 새 자리로 옮겨진 바로 뒤에 불린다 */
    public void moved(Ship ship) {
        double oldX = x, oldY = y, oldZ = z;
        float oldYaw = yaw;
        x = ship.getX();
        y = ship.getY();
        z = ship.getZ();
        yaw = ship.getYRot();
        if (Double.isNaN(oldX) || ship.isSinking() || ship.isSunken()) return;
        double dx = x - oldX, dy = y - oldY, dz = z - oldZ;
        float turn = Mth.wrapDegrees(yaw - oldYaw);
        // 순간이동한 배는 사람을 데려가지 않는다
        if (dx * dx + dy * dy + dz * dz > 64) {
            aboard.clear();
            return;
        }
        Level level = ship.level();
        // 물결에 조금씩 오르내릴 때도 옮겨야 바닥에 박혀 빠지지 않는다
        boolean moving = dx * dx + dy * dy + dz * dz > 1.0E-14 || Math.abs(turn) > 1.0E-3;
        if (moving) lastMoved = level.getGameTime();
        // 거대한 배의 서버는 멈춰 있을 때도 누가 어디 서 있는지 알아야 벽에 부딪힌 것으로 잘못 보지 않는다
        boolean still = level.getGameTime() - lastMoved > AFTER_STOP;
        if (still && !(level.isClientSide() && ship instanceof GiantShip && level.getGameTime() % 4 == 0)) {
            if (!(ship instanceof GiantShip)) aboard.clear();
            return;
        }

        List<AABB> hull = new ArrayList<>();
        AABB around = null;
        for (ShipPartEntity.Definition part : ship.getParts()) {
            if (part.mast()) continue;
            AABB box = part.boxAt(oldX, oldY, oldZ, oldYaw);
            hull.add(box);
            around = around == null ? box : around.minmax(box);
        }
        if (around == null) return;
        Set<Integer> before = new HashSet<>(aboard);
        aboard.clear();
        List<Payloads.Spot> spots = new ArrayList<>();
        double cos = Math.cos(Math.toRadians(-turn)), sin = Math.sin(Math.toRadians(-turn));
        for (Entity entity : level.getEntities(ship, around.inflate(0.5).expandTowards(0, JUMP, 0), DeckRide::rides)) {
            boolean stood = before.contains(entity.getId());
            if (!(ship instanceof GiantShip giant ? within(giant.design(), entity, new Vec3(oldX, oldY, oldZ), oldYaw, stood) : stands(entity, hull, stood))) continue;
            aboard.add(entity.getId());
            if (entity instanceof ServerPlayer) {
                Report report = REPORTS.get(entity);
                if (report != null && report.ship == ship && level.getGameTime() - report.time <= REPORT_TICKS) spots.add(new Payloads.Spot(entity.getId(), report.local.toVector3f()));
                continue;
            }
            if (level.isClientSide() && entity instanceof LivingEntity && !(entity instanceof Player player && player.isLocalPlayer())) continue;
            double rx = entity.getX() - oldX, rz = entity.getZ() - oldZ;
            Vec3 to = new Vec3(x + rx * cos + rz * sin, entity.getY() + dy, z + rz * cos - rx * sin);
            // 부두나 절벽에 막히면 배만 지나간다
            if (level.noBlockCollision(entity, entity.getBoundingBox().move(to.subtract(entity.position())).deflate(1.0E-4))) {
                entity.setPos(to);
                if (ship instanceof GiantShip giant && Math.abs(turn) > 0) unstick(giant, entity);
                entity.setYRot(entity.getYRot() + turn);
                if (entity instanceof LivingEntity living) {
                    living.setYHeadRot(living.getYHeadRot() + turn);
                    living.setYBodyRot(living.yBodyRot + turn);
                }
                entity.resetFallDistance();
            }
            Vec3 local = Deck.toLocal(ship, entity.position());
            if (!level.isClientSide()) spots.add(new Payloads.Spot(entity.getId(), local.toVector3f()));
            else if (entity instanceof Player) PacketDistributor.sendToServer(new Payloads.DeckReport(ship.getId(), local.toVector3f()));
        }
        if (!spots.isEmpty() && level.getGameTime() % 2 == 0) PacketDistributor.sendToPlayersTrackingEntity(ship, new Payloads.DeckSpots(ship.getId(), spots));
    }

    private static boolean rides(Entity entity) {
        if (entity.isPassenger() || entity.isSpectator() || entity.noPhysics && !(entity instanceof Player)) return false;
        if (entity instanceof Player player) return !player.getAbilities().flying && !player.isFallFlying() && !player.isSleeping();
        return entity instanceof LivingEntity || entity instanceof ItemEntity || entity instanceof ExperienceOrb;
    }

    private static boolean within(HullDesign design, Entity entity, Vec3 ship, float yaw, boolean before) {
        double angle = Math.toRadians(-yaw - 90), sin = Math.sin(angle), cos = Math.cos(angle);
        double rx = entity.getX() - ship.x, rz = entity.getZ() - ship.z;
        return design.aboard(rx * cos - rz * sin, entity.getY() - ship.y, rx * sin + rz * cos, before && !entity.isInWater() ? JUMP : 0.1);
    }

    /** 벽에 붙어 선 채 배가 돌면 벽 조각의 모서리에 살짝 박힌다. 그대로 두면 벽을 뚫을 수 있어서 가장 가까운 빈자리로 뺀다. */
    private static void unstick(GiantShip ship, Entity entity) {
        AABB box = entity.getBoundingBox().deflate(1.0E-3);
        if (Hulls.shapes(entity.level(), entity, box).isEmpty()) return;
        for (double far = 0.03; far < 0.5; far += 0.03) {
            for (int i = 0; i < 16; i++) {
                double dx = Math.cos(i * Math.PI / 8) * far, dz = Math.sin(i * Math.PI / 8) * far;
                if (!Hulls.shapes(entity.level(), entity, box.move(dx, 0, dz)).isEmpty()) continue;
                entity.setPos(entity.getX() + dx, entity.getY(), entity.getZ() + dz);
                return;
            }
        }
    }

    /** 옮기기 전의 배 위에 서 있거나, 그 위에서 뛰어오른 채인지 */
    private static boolean stands(Entity entity, List<AABB> hull, boolean before) {
        AABB box = entity.getBoundingBox();
        for (AABB part : hull) {
            if (box.maxX <= part.minX || box.minX >= part.maxX || box.maxZ <= part.minZ || box.minZ >= part.maxZ) continue;
            double above = box.minY - part.maxY;
            if (above > -0.3 && above < (before && !entity.isInWater() ? JUMP : 0.1)) return true;
        }
        return false;
    }

    /** 서버: 사람이 알려 온 자리. 정말 그 배 위일 때만 받는다. */
    public static void report(ServerPlayer player, int shipId, Vec3 local) {
        if (!(player.level().getEntity(shipId) instanceof Ship ship)) return;
        SiteLayout hull = SiteLayout.of(ship.getParts());
        double reach = hull.bow() + 2;
        if (!(Math.abs(local.x) < reach && Math.abs(local.z) < hull.half() + 2 && local.y > hull.keel() && local.y < hull.deck() + JUMP + 2)) return;
        if (player.distanceToSqr(ship) > (reach + 12) * (reach + 12)) return;
        REPORTS.put(player, new Report(ship, local, player.level().getGameTime()));
    }

    /**
     * 서버: 이 사람이 움직이는 배나 멈춘 배의 갑판에 있는지. 배는 엔티티라서 바닐라의 이동 검사가
     * 갑판에 선 사람을 허공에 뜬 것으로 본다.
     */
    @Nullable
    public static Ship under(ServerPlayer player) {
        Report report = REPORTS.get(player);
        if (report != null && !report.ship.isRemoved() && report.ship.level() == player.level() && player.level().getGameTime() - report.time <= REPORT_TICKS) return report.ship;
        GiantShip giant = Hulls.under(player);
        if (giant != null) return giant;
        AABB below = player.getBoundingBox().inflate(0.3).expandTowards(0, -JUMP, 0);
        for (ShipPartEntity part : player.level().getEntitiesOfClass(ShipPartEntity.class, below)) if (!part.isMast()) return part.getParent();
        return null;
    }

    /** 서버: 배가 옮기는 중인 사람인지 */
    public static boolean isCarried(ServerPlayer player) {
        Report report = REPORTS.get(player);
        return report != null && under(player) == report.ship;
    }
}
