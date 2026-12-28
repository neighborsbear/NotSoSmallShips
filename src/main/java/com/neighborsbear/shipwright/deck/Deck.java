package com.neighborsbear.shipwright.deck;

import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.abilities.Seatable;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import com.talhanation.smallships.world.entity.ship.seat.SeatType;
import com.talhanation.smallships.world.entity.ship.seat.ShipSeat;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.INBTSerializable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** 배 한 척의 갑판에 놓인 것들. 배에 붙어서 배와 함께 저장된다. 서버에서만 쓴다. */
public class Deck implements INBTSerializable<CompoundTag> {
    /** 나란히 놓인 충돌 상자 사이의 틈도 갑판으로 본다 */
    private static final float SEAM = 0.1F;

    final List<DeckPiece> pieces = new ArrayList<>();

    public static Deck of(Ship ship) {
        return ship.getData(Content.DECK);
    }

    public List<DeckPiece> pieces() {
        return List.copyOf(pieces);
    }

    /** 큰 배일수록 많이 놓는다 */
    public static int limit(Ship ship) {
        float area = 0;
        for (ShipPartEntity.Definition part : ship.getParts()) if (!part.mast()) area += part.width() * part.width();
        return Mth.clamp(Math.round(area / 5), 2, 48);
    }

    /** 배 좌표(v = 앞, y, h = 옆)로 바꾼 자리 */
    public static Vec3 toLocal(Ship ship, Vec3 world) {
        double angle = Math.toRadians(-ship.getYRot() - 90), sin = Math.sin(angle), cos = Math.cos(angle);
        double x = world.x - ship.getX(), z = world.z - ship.getZ();
        return new Vec3(x * cos - z * sin, world.y - ship.getY(), x * sin + z * cos);
    }

    public static Vec3 toWorld(Ship ship, double v, double y, double h) {
        double angle = Math.toRadians(-ship.getYRot() - 90), sin = Math.sin(angle), cos = Math.cos(angle);
        return new Vec3(ship.getX() + v * cos + h * sin, ship.getY() + y, ship.getZ() + h * cos - v * sin);
    }

    /** 그 자리의 갑판 높이. 갑판이 아니면 NaN. */
    public static float deckAt(Ship ship, double v, double h) {
        float top = Float.NaN;
        for (ShipPartEntity.Definition part : ship.getParts()) {
            if (part.mast() || Math.abs(part.v() - v) > part.width() / 2 + SEAM || Math.abs(part.h() - h) > part.width() / 2 + SEAM) continue;
            float y = part.y() + part.height();
            if (Float.isNaN(top) || y > top) top = y;
        }
        return top;
    }

    /** 돛대, 키를 잡는 자리, 이미 놓인 것과 겹치지 않는지 */
    public boolean isFree(Ship ship, double v, double y, double h) {
        for (DeckPiece piece : pieces) if (Math.abs(piece.v - v) < 0.95 && Math.abs(piece.h - h) < 0.95 && Math.abs(piece.y - y) < 0.95) return false;
        for (ShipPartEntity.Definition part : ship.getParts()) {
            double gap = part.width() / 2 + 0.45;
            if (part.mast() && Math.abs(part.v() - v) < gap && Math.abs(part.h() - h) < gap) return false;
        }
        if (ship instanceof Seatable seatable) {
            for (ShipSeat seat : seatable.getSeats()) if (seat.type() == SeatType.DRIVER && Math.abs(seat.v() + 0.3 - v) < 1.2 && Math.abs(ship.getBbHeight() - 0.1 + seat.y() - y) < 1.5 && Math.abs(seat.h() - h) < 0.9) return false;
        }
        return true;
    }

    @Nullable
    public DeckPiece windlass() {
        for (DeckPiece piece : pieces) if (piece.kind() == DeckKind.WINDLASS) return piece;
        return null;
    }

    /** 서버에서 매 틱: 놓인 것마다 화면에 보이고 손이 닿는 엔티티를 유지하고, 화로와 양조기를 돌린다. */
    public void tick(Ship ship) {
        if (!(ship.level() instanceof ServerLevel level)) return;
        if (!settled) settle(ship);
        for (DeckPiece piece : pieces) {
            if (piece.entity == null || piece.entity.isRemoved()) DeckBlock.spawn(level, ship, piece);
            piece.tick(level, ship);
        }
    }

    private boolean settled;

    /** 거대한 배의 갑판 높이가 판올림으로 바뀌었으면, 전에 놓은 것을 새 갑판 위로 옮긴다 */
    private void settle(Ship ship) {
        settled = true;
        if (!(ship instanceof GiantShip giant)) return;
        for (DeckPiece piece : pieces) {
            float floor = giant.design().grid.floorBelow(piece.v, piece.y + 1, piece.h);
            if (floor > piece.y && floor - piece.y <= 1) piece.y = floor;
        }
    }

    /** 배가 부서지면 놓였던 것도 모두 떨어진다 */
    public void scatter(Ship ship) {
        for (DeckPiece piece : pieces()) remove(ship, piece, true);
    }

    public void remove(Ship ship, DeckPiece piece, boolean drop) {
        if (!pieces.remove(piece)) return;
        if (piece.kind() == DeckKind.WINDLASS) Anchor.raise(ship);
        piece.close(ship);
        if (drop) piece.drop(ship);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        for (DeckPiece piece : pieces) list.add(piece.save(registries));
        tag.put("Pieces", list);
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
        pieces.clear();
        for (Tag one : tag.getList("Pieces", Tag.TAG_COMPOUND)) {
            DeckPiece piece = DeckPiece.load((CompoundTag) one, registries);
            if (piece != null) pieces.add(piece);
        }
    }
}
