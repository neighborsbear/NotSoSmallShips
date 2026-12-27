package com.neighborsbear.shipwright.ship;

import com.neighborsbear.shipwright.build.Stage;
import com.talhanation.smallships.world.entity.ship.abilities.Cannonable;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import com.talhanation.smallships.world.entity.ship.seat.ShipSeat;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * 거대한 배의 설계도. 모양, 충돌 상자, 좌석, 포 위치가 모두 이 숫자들에서 나온다.
 *
 * 좌표는 Small Ships와 같다. v는 뱃머리 쪽이 양수, h는 옆, y는 수면이 0이다. 단위는 블록.
 */
public final class HullDesign {
    public record Mast(float v, float top, float[] yardHeights, float[] yardHalfWidths) {}

    public final float length, beam, draft, deck, foreDeck, sternDeck, foreLength, sternLength;
    public final int gunsPerSide;
    public final List<Mast> masts;
    public final List<ShipPartEntity.Definition> parts;
    public final List<ShipSeat> seats;
    public final List<Cannonable.CannonPosition> cannons;

    /** 배의 기준 자세 높이. ShipCannon이 이 값으로 포 위치를 계산한다. */
    public static final float POSE_HEIGHT = 2.7F;
    public static final float CANNON_HEIGHT_OFFSET = 0.25F;

    public HullDesign(float length, float beam, float draft, float deck, float foreRise, float sternRise,
                      float foreLength, float sternLength, int gunsPerSide, float seatSpacing, List<Mast> masts) {
        this.length = length;
        this.beam = beam;
        this.draft = draft;
        this.deck = deck;
        this.foreDeck = deck + foreRise;
        this.sternDeck = deck + sternRise;
        this.foreLength = foreLength;
        this.sternLength = sternLength;
        this.gunsPerSide = gunsPerSide;
        this.masts = List.copyOf(masts);
        this.parts = buildParts();
        this.cannons = buildCannons();
        this.seats = buildSeats(seatSpacing);
    }

    public float deckAt(float v) {
        if (v < -length / 2 + sternLength) return sternDeck;
        if (v > length / 2 - foreLength) return foreDeck;
        return deck;
    }

    /** 그 자리에서 배의 반폭. 배 밖이면 0 이하. */
    public float halfWidth(float v, float y) {
        float top = deck;
        // 뱃머리는 위로 갈수록 앞으로 나온다
        float bowEnd = length / 2 - Math.max(0, top - y) * 0.45F;
        float sternEnd = -length / 2 + Math.max(0, -y) * 0.35F;
        if (v > bowEnd || v < sternEnd) return -1;
        float t = (v - sternEnd) / (bowEnd - sternEnd);
        float plan;
        if (t < 0.30F) plan = Mth.lerp(t / 0.30F, 0.74F, 1.0F);
        else if (t < 0.60F) plan = 1.0F;
        else plan = 1.0F - (float) Math.pow((t - 0.60F) / 0.40F, 2.3D);
        // 단면: 바닥은 둥글고 수면 근처에서 가장 넓다
        float u = Mth.clamp((y + draft) / (draft + 0.8F), 0, 1);
        float section = 0.22F + 0.78F * (float) Math.sqrt(1 - (1 - u) * (1 - u));
        // 고물 아래쪽은 키를 위해 좁아진다
        if (y < 0 && t < 0.28F) section *= Mth.lerp(t / 0.28F, 0.30F, 1.0F);
        // 위로 갈수록 살짝 오므라든다
        if (y > 1) section *= 1 - 0.018F * (y - 1);
        return beam / 2 * plan * section;
    }

    private List<ShipPartEntity.Definition> buildParts() {
        List<ShipPartEntity.Definition> out = new ArrayList<>();
        float step = Math.min(beam / 2, 5.0F);
        int stations = Math.round(length / step);
        float real = length / stations;
        for (int i = 0; i < stations; i++) {
            float v = -length / 2 + real * (i + 0.5F);
            float half = Math.min(halfWidth(v - real * 0.3F, 0.5F), halfWidth(v + real * 0.3F, 0.5F));
            if (half < 0.4F) half = 0.4F;
            float height = deckAt(v) + draft;
            float width = Math.min(real + 0.2F, half * 2);
            int rows = Math.max(1, Mth.ceil((half * 2 - 0.1F) / width));
            for (int r = 0; r < rows; r++) {
                float h = rows == 1 ? 0 : -half + width / 2 + (half * 2 - width) * r / (rows - 1);
                out.add(ShipPartEntity.Definition.hull(v, -draft, h, width, height));
            }
        }
        for (Mast mast : masts) out.add(ShipPartEntity.Definition.mast(mast.v, 0, 0.8F, mast.top));
        return List.copyOf(out);
    }

    /** 포는 주갑판 양옆에 고르게 놓는다. 짝수 칸은 우현, 홀수 칸은 좌현. */
    private float gunV(int index) {
        float from = -length / 2 + sternLength + 1.5F, to = length / 2 - foreLength - 1.5F;
        return gunsPerSide == 1 ? (from + to) / 2 : to - (to - from) * index / (gunsPerSide - 1);
    }

    private List<Cannonable.CannonPosition> buildCannons() {
        List<Cannonable.CannonPosition> out = new ArrayList<>();
        for (int i = 0; i < gunsPerSide; i++) {
            float v = gunV(i);
            double x = -v / 1.3D;
            double y = (deck + 1.175D - POSE_HEIGHT) / 1.3D + CANNON_HEIGHT_OFFSET;
            double z = (halfWidth(v, deck) - 1.3D) / 1.3D;
            out.add(new Cannonable.CannonPosition(x, y, z, true));
            out.add(new Cannonable.CannonPosition(x, y, z, false));
        }
        return List.copyOf(out);
    }

    private List<ShipSeat> buildSeats(float spacing) {
        // 좌석 높이는 배가 알려 주는 갑판 높이(1.15) 위로 더해진다
        float main = deck - 1.15F, stern = sternDeck - 1.15F, fore = foreDeck - 1.15F;
        List<ShipSeat> out = new ArrayList<>();
        int id = 0;
        out.add(ShipSeat.driver(id++, -length / 2 + sternLength - 1.5F, stern, 0));
        for (int g = 0; g < gunsPerSide; g++) {
            float v = gunV(g), h = halfWidth(v, deck);
            for (int side = 0; side < 2; side++) {
                // ShipCannon의 우현은 h가 음수인 쪽인지 여부를 Small Ships 갤리온과 같게 맞춘다
                float sign = side == 0 ? 1 : -1;
                out.add(ShipSeat.cannon(id++, v, main, sign * (h - 1.3F), g * 2 + side));
                out.add(ShipSeat.gunner(id++, v, main, sign * (h - 2.5F), g * 2 + side));
            }
        }
        // 가운데 갑판, 고물 갑판, 이물 갑판의 승객 자리
        for (float v = -length / 2 + sternLength + 1.5F; v <= length / 2 - foreLength - 1.0F; v += spacing) {
            if (nearMast(v)) continue;
            for (float h = -(beam / 2 - 3.6F); h <= beam / 2 - 3.6F + 0.01F; h += 1.4F) out.add(ShipSeat.passenger(id++, v, main, h));
        }
        for (float v = -length / 2 + 1.5F; v < -length / 2 + sternLength - 2.4F; v += spacing) {
            if (nearMast(v)) continue;
            float half = halfWidth(v, deck) - 1.3F;
            for (float h = -half; h <= half + 0.01F; h += 1.6F) out.add(ShipSeat.passenger(id++, v, stern, h));
        }
        for (float v = length / 2 - foreLength + 1.0F; v < length / 2 - 2; v += spacing) {
            if (nearMast(v)) continue;
            float half = halfWidth(v, deck) - 1.2F;
            for (float h = -half; h <= half + 0.01F; h += 1.6F) out.add(ShipSeat.passenger(id++, v, fore, h));
        }
        return List.copyOf(out);
    }

    private boolean nearMast(float v) {
        for (Mast mast : masts) if (Math.abs(mast.v - v) < 0.9F) return true;
        return false;
    }

    /** 돛대까지 포함한 전체 높이 */
    public float topOf(Stage stage) {
        float top = 0;
        for (Mast mast : masts) top = Math.max(top, mast.top);
        return top;
    }
}
