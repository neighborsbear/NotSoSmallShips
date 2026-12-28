package com.neighborsbear.shipwright.deck;

import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 양묘기: 닻을 내리면 배가 그 자리에 멈춘다. 끈으로 잡은 배를 묶어 끌고 갈 수도 있다. */
public final class Anchor {
    static final int MAX_DEPTH = 64;
    /** 내린 닻줄의 길이. 배의 업그레이드 묶음에 두어 저장과 동기화를 배에 맡긴다. */
    private static final String TAG = "ShipwrightAnchor";

    /** 내린 깊이(블록). 올려져 있으면 0. */
    public static float depth(Ship ship) {
        return ship.getData(Ship.UPGRADES).getFloat(TAG);
    }

    public static boolean isDown(Ship ship) {
        return depth(ship) > 0;
    }

    /** 닻은 단 자리에서 가까운 쪽 뱃전에 걸린다. 1이면 h가 양수인 쪽. */
    public static int side(double h) {
        return h >= 0 ? 1 : -1;
    }

    /** 충돌 상자로 본 그 자리의 뱃전. 화면에서는 실제로 그려진 선체를 먼저 따른다. */
    public static float rail(Ship ship, double v) {
        float edge = 0.5F;
        for (ShipPartEntity.Definition part : ship.getParts()) {
            if (!part.mast() && Math.abs(part.v() - v) <= part.width() / 2 + 0.1F) edge = Math.max(edge, Math.abs(part.h()) + part.width() / 2);
        }
        return edge;
    }

    static void use(ServerPlayer player, Ship ship, DeckPiece piece) {
        if (tie(player, ship, piece)) return;
        if (isDown(ship)) {
            raise(ship);
            ship.level().playSound(null, piece.entity, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 2, 0.6F);
            player.displayClientMessage(Component.translatable("message.shipwright.anchor_up"), true);
            return;
        }
        float depth = measure(ship, piece);
        if (depth <= 0) {
            player.displayClientMessage(Component.translatable("message.shipwright.anchor_deep"), true);
            return;
        }
        set(ship, depth);
        ship.level().playSound(null, piece.entity, SoundEvents.CHAIN_FALL, SoundSource.BLOCKS, 2, 0.6F);
        player.displayClientMessage(Component.translatable("message.shipwright.anchor_down"), true);
    }

    /** 끈으로 잡고 있는 다른 배나 동물을 이 배에 묶는다. 이미 묶인 것이 있고 웅크렸으면 다시 손에 쥔다. */
    private static boolean tie(ServerPlayer player, Ship ship, DeckPiece piece) {
        boolean tied = false;
        for (Entity near : player.level().getEntities(ship, new AABB(player.blockPosition()).inflate(16), e -> e instanceof Leashable l && l.isLeashed())) {
            Leashable rope = (Leashable) near;
            if (rope.getLeashHolder() == player) {
                rope.setLeashedTo(piece.entity, true);
                tied = true;
            } else if (rope.getLeashHolder() == piece.entity && player.isSecondaryUseActive()) {
                rope.setLeashedTo(player, true);
                tied = true;
            }
        }
        if (tied) player.level().playSound(null, piece.entity, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1, 1);
        return tied;
    }

    private static float measure(Ship ship, DeckPiece piece) {
        Level level = ship.level();
        Vec3 drop = Deck.toWorld(ship, piece.v, 0, side(piece.h) * (rail(ship, piece.v) + 0.3));
        BlockPos top = BlockPos.containing(drop.x, ship.getY() - 0.2, drop.z);
        for (int d = 0; d < MAX_DEPTH; d++) {
            BlockPos at = top.below(d);
            if (level.isOutsideBuildHeight(at)) return 0;
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return Math.max(0.5F, (float) (ship.getY() - at.getY() - 1));
        }
        return 0;
    }

    static void raise(Ship ship) {
        if (isDown(ship)) set(ship, 0);
    }

    private static void set(Ship ship, float depth) {
        CompoundTag tag = ship.getData(Ship.UPGRADES).copy();
        if (depth > 0) tag.putFloat(TAG, depth);
        else tag.remove(TAG);
        ship.setData(Ship.UPGRADES, tag);
    }

    /** 배가 스스로 움직이는 차례에 대신 불린다. 물결을 타고 오르내리기만 한다. */
    public static void hold(Ship ship) {
        ship.setSpeed(0);
        ship.setRotSpeed(0);
        ship.setDeltaMovement(0, ship.getDeltaMovement().y, 0);
    }

    private Anchor() {
    }
}
