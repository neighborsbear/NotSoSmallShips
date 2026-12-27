package com.neighborsbear.shipwright.build;

import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * 배를 단계마다 몇 군데로 나눠 짓는지. 용골과 늑골과 갑판은 길이를 따라, 외판은 양옆으로,
 * 돛대와 돛은 돛대마다 나눈다. 선체 상자만 보고 정하므로 다른 애드온의 배에도 그대로 쓴다.
 */
public record SiteLayout(float stern, float bow, float half, float keel, float deck, int sections, List<Float> masts) {
    /** 손이 닿는 상자. v = 앞뒤, h = 옆, y = 받침대에 올라간 배 기준 높이 */
    public record Box(float v, float h, float y, float width, float height) {}

    public static SiteLayout of(List<ShipPartEntity.Definition> hull) {
        float keel = 0, bow = 1, stern = -1, half = 0.5F, deck = 1;
        List<Float> masts = new ArrayList<>();
        for (ShipPartEntity.Definition part : hull) {
            if (part.mast()) {
                if (masts.stream().noneMatch(v -> Math.abs(v - part.v()) < 0.5F)) masts.add(part.v());
                continue;
            }
            keel = Math.min(keel, part.y());
            bow = Math.max(bow, part.v() + part.width() / 2);
            stern = Math.min(stern, part.v() - part.width() / 2);
            half = Math.max(half, Math.abs(part.h()) + part.width() / 2);
            deck = Math.max(deck, part.y() + part.height());
        }
        if (masts.isEmpty()) masts.add((bow + stern) / 2);
        return new SiteLayout(stern, bow, half, keel, deck, Mth.clamp(Math.round((bow - stern) / 3), 2, 14), List.copyOf(masts));
    }

    /** 받침대 위에서 배가 물 위로 들려 있는 높이 */
    public float lift() {
        return -keel + 0.6F;
    }

    public int count(Stage stage) {
        return switch (stage) {
            case KEEL, FRAME, DECK -> sections;
            case PLANKING -> sections * 2;
            case MAST, RIGGING -> masts.size();
        };
    }

    /** 배의 한 점이 어느 자리에 속하는지 */
    public int siteAt(Stage stage, float v, float h) {
        if (stage == Stage.MAST || stage == Stage.RIGGING) {
            int best = 0;
            for (int i = 1; i < masts.size(); i++) if (Math.abs(masts.get(i) - v) < Math.abs(masts.get(best) - v)) best = i;
            return best;
        }
        int section = Mth.clamp((int) ((v - stern) / (bow - stern) * sections), 0, sections - 1);
        return stage == Stage.PLANKING ? section * 2 + (h > 0 ? 1 : 0) : section;
    }

    /** 자리 안에서 앞뒤로 얼마나 갔는지 0..1 */
    public float along(float v) {
        float t = Mth.clamp((v - stern) / (bow - stern), 0, 0.9999F) * sections;
        return t - (int) t;
    }

    public Box box(Stage stage, int site) {
        float step = (bow - stern) / sections, up = lift();
        if (stage == Stage.MAST || stage == Stage.RIGGING) return new Box(masts.get(site), 0, deck + up, 1.6F, 4);
        int section = stage == Stage.PLANKING ? site / 2 : site;
        float v = stern + step * (section + 0.5F);
        return switch (stage) {
            case KEEL -> new Box(v, 0, keel + up - 0.2F, step, 0.9F);
            case FRAME -> new Box(v, 0, keel + up, step, Math.min(4, deck - keel));
            case PLANKING -> new Box(v, (site % 2 == 1 ? 1 : -1) * Math.max(half - step / 2, step / 2), keel + up, step, Math.min(4, deck - keel));
            default -> new Box(v, 0, deck + up - 0.6F, step, 0.8F);
        };
    }

    /** 자리 하나가 맡는 재료. 모두 더하면 단계의 재료와 정확히 같다. */
    public int share(Stage stage, int site, int total) {
        int n = count(stage);
        return (int) ((long) (site + 1) * total / n - (long) site * total / n);
    }
}
