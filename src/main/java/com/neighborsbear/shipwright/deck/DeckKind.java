package com.neighborsbear.shipwright.deck;

import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.Shipwright;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

/** 갑판에 놓은 블록이 배 위에서 하는 일 */
public enum DeckKind {
    STORAGE(27), FURNACE(3), BREWING(5), WORKSTATION(0), ENDER_CHEST(0), JUKEBOX(1), NOTE_BLOCK(0), WINDLASS(0), DECORATION(0);

    /** 그 밖에 갑판에 장식으로 놓을 수 있는 블록 */
    public static final TagKey<Block> DECORATIONS = TagKey.create(Registries.BLOCK, Shipwright.id("deck_decorations"));

    public final int slots;

    DeckKind(int slots) {
        this.slots = slots;
    }

    /** 이 아이템을 갑판에 놓으면 되는 블록. 놓을 수 없으면 null. */
    @Nullable
    public static BlockState stateOf(ItemStack stack) {
        if (stack.is(Content.ANCHOR)) return Content.WINDLASS.get().defaultBlockState();
        if (!(stack.getItem() instanceof BlockItem item)) return null;
        BlockState state = item.getBlock().defaultBlockState();
        return of(state) == null ? null : state;
    }

    @Nullable
    public static DeckKind of(BlockState state) {
        if (state.is(Content.WINDLASS)) return WINDLASS;
        if (state.is(Tags.Blocks.CHESTS_ENDER)) return ENDER_CHEST;
        if (state.is(Tags.Blocks.CHESTS) || state.is(Tags.Blocks.BARRELS) || state.getBlock() instanceof ShulkerBoxBlock) return STORAGE;
        if (state.is(Blocks.FURNACE) || state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.SMOKER)) return FURNACE;
        if (state.is(Blocks.BREWING_STAND)) return BREWING;
        if (state.is(Blocks.CRAFTING_TABLE) || state.is(Blocks.STONECUTTER) || state.is(Blocks.CARTOGRAPHY_TABLE) || state.is(Blocks.SMITHING_TABLE)
                || state.is(Blocks.GRINDSTONE) || state.is(Blocks.LOOM) || state.getBlock() instanceof AnvilBlock) return WORKSTATION;
        if (state.is(Blocks.JUKEBOX)) return JUKEBOX;
        if (state.is(Blocks.NOTE_BLOCK)) return NOTE_BLOCK;
        return state.is(DECORATIONS) || state.is(BlockTags.CANDLES) ? DECORATION : null;
    }
}
