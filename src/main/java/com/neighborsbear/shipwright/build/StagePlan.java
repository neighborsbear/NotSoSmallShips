package com.neighborsbear.shipwright.build;

import com.talhanation.smallships.api.ShipType;
import com.talhanation.smallships.world.dockyard.DockyardRecipe;
import com.talhanation.smallships.world.dockyard.DockyardRecipeManager;
import com.neighborsbear.shipwright.Config;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 배 하나를 짓는 전체 계획: 단계마다 재료와 망치질 횟수.
 *
 * Small Ships의 조선소 재료표(데이터팩)를 단계별로 나눈 것이라, 배를 추가하는 다른 애드온이나
 * 재료를 바꾼 데이터팩도 따로 손대지 않고 그대로 쓸 수 있다.
 */
public record StagePlan(List<StageWork> stages) {

    public record StageWork(List<Need> needs, int swings) {
        public static final StreamCodec<ByteBuf, StageWork> CODEC = StreamCodec.composite(
                Need.CODEC.apply(ByteBufCodecs.list()), StageWork::needs, ByteBufCodecs.VAR_INT, StageWork::swings, StageWork::new);
    }

    public static final StreamCodec<ByteBuf, StagePlan> CODEC =
            StageWork.CODEC.apply(ByteBufCodecs.list()).map(StagePlan::new, StagePlan::stages);

    private static final Map<Stage, Float> WOOD = Map.of(Stage.KEEL, 0.15F, Stage.FRAME, 0.20F, Stage.PLANKING, 0.35F, Stage.DECK, 0.20F, Stage.MAST, 0.10F);
    private static final Map<Stage, Float> METAL = Map.of(Stage.FRAME, 0.40F, Stage.PLANKING, 0.40F, Stage.DECK, 0.20F);
    private static final Map<Stage, Float> ROPE = Map.of(Stage.MAST, 0.40F, Stage.RIGGING, 0.60F);
    private static final Map<Stage, Float> CLOTH = Map.of(Stage.RIGGING, 1.0F);
    private static final Map<Stage, Float> OTHER = Map.of(Stage.DECK, 1.0F);

    public StageWork get(Stage stage) {
        return stages.get(stage.ordinal());
    }

    public static StagePlan of(ShipType type) {
        DockyardRecipe recipe = DockyardRecipeManager.get(type);
        Map<Stage, List<Need>> needs = new EnumMap<>(Stage.class);
        for (Stage stage : Stage.values()) needs.put(stage, new ArrayList<>());

        for (DockyardRecipe.Ingredient in : recipe.ingredients()) {
            boolean planks = in.tag() != null && in.tag().equals(ItemTags.PLANKS);
            String key = planks ? Need.PLANKS : in.tag() != null ? "#" + in.tag().location() : BuiltInRegistries.ITEM.getKey(in.item()).toString();
            split(key, in.amount(), planks, sharesOf(in, planks), needs);
        }

        // 건조 시간이 긴 배일수록 망치질도 많다. 코그(3분)가 약 90번이다.
        double swings = Math.max(12, recipe.buildTime() / 40.0D * Config.WORK_MULTIPLIER.get());
        List<StageWork> stages = new ArrayList<>();
        for (Stage stage : Stage.values()) {
            stages.add(new StageWork(List.copyOf(needs.get(stage)), Math.max(1, (int) Math.round(swings * stage.workShare))));
        }
        return new StagePlan(List.copyOf(stages));
    }

    private static Map<Stage, Float> sharesOf(DockyardRecipe.Ingredient in, boolean planks) {
        if (planks) return WOOD;
        if (in.tag() != null) {
            if (in.tag().equals(ItemTags.WOOL)) return CLOTH;
            if (in.tag().equals(ItemTags.LOGS)) return WOOD;
            return OTHER;
        }
        if (in.item() == Items.STRING || in.item() == Items.LEAD) return ROPE;
        if (in.item() == Items.IRON_INGOT || in.item() == Items.IRON_NUGGET || in.item() == Items.COPPER_INGOT) return METAL;
        if (in.item().getDefaultInstance().is(ItemTags.WOOL)) return CLOTH;
        return OTHER;
    }

    /** 몫대로 나누되 합계는 재료표와 정확히 같게 한다. 용골과 돛대의 판자는 통나무(1개 = 판자 4개)로 받는다. */
    private static void split(String key, int total, boolean planks, Map<Stage, Float> shares, Map<Stage, List<Need>> out) {
        int left = total;
        Stage biggest = null;
        Map<Stage, Integer> amounts = new EnumMap<>(Stage.class);
        for (Stage stage : Stage.values()) {
            Float share = shares.get(stage);
            if (share == null) continue;
            int amount = (int) Math.floor(total * share);
            if (planks && (stage == Stage.KEEL || stage == Stage.MAST)) amount -= amount % 4;
            amounts.put(stage, amount);
            left -= amount;
            if (biggest == null || share > shares.get(biggest)) biggest = stage;
        }
        amounts.merge(biggest, left, Integer::sum);
        amounts.forEach((stage, amount) -> {
            if (amount <= 0) return;
            boolean asLog = planks && (stage == Stage.KEEL || stage == Stage.MAST);
            out.get(stage).add(asLog ? new Need(Need.LOGS, amount / 4) : new Need(key, amount));
        });
    }
}
