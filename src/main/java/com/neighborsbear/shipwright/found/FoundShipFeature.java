package com.neighborsbear.shipwright.found;

import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.build.BerthBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/** 누군가 짓다 만 배. 물가에 건조대와 자재를 놓고, 배는 가까이 가면 건조대가 스스로 자리를 찾아 되살린다. */
public class FoundShipFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<LootTable> SUPPLIES = ResourceKey.create(Registries.LOOT_TABLE, Shipwright.id("chests/found_ship"));

    public FoundShipFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos at = context.origin();
        if (!isShore(level, at) || Math.abs(at.getY() - level.getSeaLevel()) > 3) return false;
        Direction water = null;
        for (Direction way : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
            for (int far = 2; far <= 7 && water == null; far++) {
                if (level.getFluidState(new BlockPos(at.getX(), level.getSeaLevel() - 1, at.getZ()).relative(way, far)).is(FluidTags.WATER)) water = way;
            }
        }
        if (water == null) return false;
        level.setBlock(at, Content.BERTH.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, water.getOpposite()), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(at) instanceof BerthBlockEntity berth) berth.markFound();
        Shipwright.LOGGER.debug("Left an unfinished ship at {}", at);
        BlockPos barrel = at.relative(water.getClockWise(), 2);
        if (isShore(level, barrel)) {
            level.setBlock(barrel, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP), Block.UPDATE_CLIENTS);
            RandomizableContainer.setBlockEntityLootTable(level, random, barrel, SUPPLIES);
        }
        BlockPos table = at.relative(water.getCounterClockWise(), 2);
        if (isShore(level, table)) level.setBlock(table, Blocks.CRAFTING_TABLE.defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    private static boolean isShore(WorldGenLevel level, BlockPos at) {
        return level.getBlockState(at).canBeReplaced() && level.getFluidState(at).isEmpty() && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP);
    }
}
