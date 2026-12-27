package com.neighborsbear.shipwright.client;

import com.neighborsbear.shipwright.build.Need;
import com.talhanation.smallships.world.dockyard.DockyardRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** 고른 나무의 블록 무늬를 모델에서 가져온다. 다른 모드의 나무도 그대로 된다. */
final class Skins {
    static HullMesh.Skin of(Boat.Type wood, String sailColor) {
        Item planks = DockyardRecipe.plankItemOf(wood), log = Need.logOf(wood);
        TextureAtlasSprite plankSprite = side(planks, Blocks.OAK_PLANKS.defaultBlockState());
        TextureAtlasSprite logSprite = side(log, Blocks.OAK_LOG.defaultBlockState());
        ResourceLocation logId = BuiltInRegistries.ITEM.getKey(log);
        TextureAtlasSprite stripped = side(BuiltInRegistries.ITEM.get(logId.withPrefix("stripped_")), Blocks.STRIPPED_OAK_LOG.defaultBlockState());
        ResourceLocation wool = ResourceLocation.tryParse("minecraft:" + (sailColor == null || sailColor.isEmpty() ? "white" : sailColor) + "_wool");
        TextureAtlasSprite sail = side(wool == null ? Blocks.WHITE_WOOL.asItem() : BuiltInRegistries.ITEM.get(wool), Blocks.WHITE_WOOL.defaultBlockState());
        return new HullMesh.Skin(plankSprite, logSprite, stripped, side(Blocks.DARK_OAK_PLANKS.asItem(), Blocks.DARK_OAK_PLANKS.defaultBlockState()),
                side(Blocks.LIGHT_BLUE_STAINED_GLASS.asItem(), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState()),
                side(Blocks.BLACK_CONCRETE.asItem(), Blocks.BLACK_CONCRETE.defaultBlockState()), side(Blocks.STRIPPED_SPRUCE_LOG.asItem(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()), sail);
    }

    private static TextureAtlasSprite side(Item item, BlockState fallback) {
        BlockState state = item instanceof BlockItem block ? block.getBlock().defaultBlockState() : fallback;
        List<BakedQuad> quads = Minecraft.getInstance().getBlockRenderer().getBlockModel(state).getQuads(state, Direction.NORTH, RandomSource.create(0));
        return quads.isEmpty() ? Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state) : quads.get(0).getSprite();
    }

    static final ResourceLocation ATLAS = TextureAtlas.LOCATION_BLOCKS;

    private Skins() {
    }
}
