package com.neighborsbear.shipwright.build;

import com.talhanation.smallships.world.dockyard.DockyardRecipe;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * 배를 짓는 나무. 판자 아이템 하나가 나무 하나를 뜻한다.
 *
 * 판자 태그에 있거나 이름이 판자처럼 생긴 블록이면 어느 모드의 것이든 쓸 수 있다.
 * Small Ships는 바닐라의 배 종류만 알기 때문에, 모드 나무는 배의 업그레이드 묶음에 판자 id로 따로 적는다.
 */
public final class Woods {
    /** Ship.UPGRADES 안의 이름. 배와 함께 저장되고 동기화된다. */
    public static final String TAG = "ShipwrightWood";

    public static boolean isPlanks(Item item) {
        if (!(item instanceof BlockItem)) return false;
        if (item.builtInRegistryHolder().is(ItemTags.PLANKS)) return true;
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        return path.endsWith("_planks") || path.startsWith("planks_");
    }

    /** 바닐라 나무가 먼저, 그다음 모드 나무가 등록된 순서대로 */
    public static List<Item> all() {
        List<Item> out = new ArrayList<>();
        for (Boat.Type type : Boat.Type.values()) {
            Item planks = DockyardRecipe.plankItemOf(type);
            if (isVanilla(planks) && !out.contains(planks)) out.add(planks);
        }
        for (Item item : BuiltInRegistries.ITEM) if (isPlanks(item) && !out.contains(item)) out.add(item);
        return out;
    }

    private static boolean isVanilla(Item planks) {
        return BuiltInRegistries.ITEM.getKey(planks).getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE);
    }

    /** 오버월드의 바닐라 나무는 언제나, 네더 나무와 모드 나무는 그 판자를 가지고 있을 때 고를 수 있다. */
    public static boolean isSelectable(Item planks, Player player) {
        if (!isPlanks(planks)) return false;
        if (player.hasInfiniteMaterials()) return true;
        Boat.Type vanilla = vanillaType(planks);
        if (vanilla != null) return DockyardRecipe.isWoodSelectable(vanilla, player);
        for (ItemStack stack : player.getInventory().items) if (stack.is(planks)) return true;
        return false;
    }

    /** 이 판자로 된 바닐라 배 종류. 모드 나무면 null. */
    public static Boat.Type vanillaType(Item planks) {
        if (!isVanilla(planks)) return null;
        for (Boat.Type type : Boat.Type.values()) if (DockyardRecipe.plankItemOf(type) == planks) return type;
        return null;
    }

    public static ResourceLocation id(Item planks) {
        return BuiltInRegistries.ITEM.getKey(planks);
    }

    /** 저장된 id를 읽는다. 그 모드가 빠졌으면 참나무로 돌아간다. */
    public static Item byId(String id) {
        ResourceLocation key = ResourceLocation.tryParse(id);
        Item item = key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
        return isPlanks(item) ? item : Items.OAK_PLANKS;
    }

    /* ---------- 배에 적고 읽기 ---------- */

    public static void apply(Ship ship, Item planks) {
        Boat.Type vanilla = vanillaType(planks);
        ship.setVariant(vanilla == null ? Boat.Type.OAK : vanilla);
        CompoundTag tag = ship.getData(Ship.UPGRADES).copy();
        if (vanilla == null) tag.putString(TAG, id(planks).toString());
        else tag.remove(TAG);
        ship.setData(Ship.UPGRADES, tag);
    }

    /** 모드 나무로 지은 배면 그 판자, 아니면 null */
    public static Item customOf(Ship ship) {
        String id = ship.getData(Ship.UPGRADES).getString(TAG);
        if (id.isEmpty()) return null;
        Item planks = byId(id);
        return vanillaType(planks) == null ? planks : null;
    }

    public static Item of(Ship ship) {
        Item custom = customOf(ship);
        return custom != null ? custom : DockyardRecipe.plankItemOf(ship.getVariant());
    }

    /* ---------- 같은 나무의 원목 ---------- */

    /** 판자 이름에서 같은 나무의 원목을 찾는다. 없으면 AIR. */
    public static Item logOf(Item planks) {
        return find(planks, "", "_log", "_stem", "_block", "_wood", "_hyphae");
    }

    /** 껍질 벗긴 원목. 없으면 AIR. */
    public static Item strippedOf(Item planks) {
        return find(planks, "stripped_", "_log", "_stem", "_block", "_wood", "_hyphae");
    }

    private static Item find(Item planks, String prefix, String... suffixes) {
        ResourceLocation id = id(planks);
        String base = id.getPath().replaceFirst("_planks$", "").replaceFirst("^planks_", "");
        for (String suffix : suffixes) {
            String word = suffix.substring(1);
            for (String path : new String[]{prefix + base + suffix, word + "_" + prefix + base, base + "_" + prefix + word}) {
                Item item = BuiltInRegistries.ITEM.get(id.withPath(path));
                if (item != Items.AIR && item != planks) return item;
            }
        }
        return Items.AIR;
    }

    private Woods() {
    }
}
