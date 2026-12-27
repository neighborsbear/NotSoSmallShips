package com.neighborsbear.shipwright.build;

import com.talhanation.smallships.world.dockyard.DockyardRecipe;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 한 단계에 들어가는 재료 하나.
 *
 * @param key "@planks", "@logs"는 고른 나무를 따르고, "#"으로 시작하면 태그, 나머지는 아이템 id다.
 */
public record Need(String key, int count) {
    public static final String PLANKS = "@planks";
    public static final String LOGS = "@logs";

    public static final StreamCodec<ByteBuf, Need> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Need::key, ByteBufCodecs.VAR_INT, Need::count, Need::new);

    public boolean matches(ItemStack stack, Boat.Type wood) {
        if (stack.isEmpty()) return false;
        if (key.equals(PLANKS)) return stack.is(DockyardRecipe.plankItemOf(wood));
        if (key.equals(LOGS)) {
            Item log = logOf(wood);
            return log == Items.AIR ? stack.is(ItemTags.LOGS) : stack.is(log);
        }
        if (key.startsWith("#")) return stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(key.substring(1))));
        return stack.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse(key)));
    }

    /** 화면과 환불에 쓰는 대표 아이템 */
    public Item icon(Boat.Type wood) {
        if (key.equals(PLANKS)) return DockyardRecipe.plankItemOf(wood);
        if (key.equals(LOGS)) {
            Item log = logOf(wood);
            return log == Items.AIR ? Items.OAK_LOG : log;
        }
        if (key.startsWith("#")) {
            return BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, ResourceLocation.parse(key.substring(1))))
                    .flatMap(set -> set.stream().findFirst()).map(h -> h.value()).orElse(Items.BARRIER);
        }
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(key));
    }

    /** 판자 이름에서 같은 나무의 원목을 찾는다. 없으면 AIR. */
    public static Item logOf(Boat.Type wood) {
        ResourceLocation planks = BuiltInRegistries.ITEM.getKey(DockyardRecipe.plankItemOf(wood));
        String base = planks.getPath().replace("_planks", "");
        for (String suffix : new String[]{"_log", "_stem", "_block"}) {
            Item item = BuiltInRegistries.ITEM.get(planks.withPath(base + suffix));
            if (item != Items.AIR) return item;
        }
        return Items.AIR;
    }
}
