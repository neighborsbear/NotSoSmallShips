package com.neighborsbear.shipwright.client;

import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.build.Woods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/** 고른 나무의 블록 무늬를 모델에서 가져온다. 다른 모드의 나무도 그대로 된다. */
final class Skins {
    private static final ResourceLocation PAINTED = Shipwright.id("block/painted_planks");

    static HullMesh.Skin of(Item planks, String sailColor) {
        return of(planks, sailColor, null);
    }

    static HullMesh.Skin of(Item planks, String sailColor, @Nullable DyeColor paint) {
        TextureAtlasSprite plankSprite = sprite(planks);
        Item log = Woods.logOf(planks), bare = Woods.strippedOf(planks);
        // 원목을 찾지 못한 나무는 판자 무늬로 채운다
        TextureAtlasSprite logSprite = log == Items.AIR ? plankSprite : sprite(log);
        TextureAtlasSprite stripped = bare == Items.AIR ? plankSprite : sprite(bare);
        ResourceLocation wool = ResourceLocation.tryParse("minecraft:" + (sailColor == null || sailColor.isEmpty() ? "white" : sailColor) + "_wool");
        TextureAtlasSprite sail = side(wool == null ? Blocks.WHITE_WOOL.asItem() : BuiltInRegistries.ITEM.get(wool), Blocks.WHITE_WOOL.defaultBlockState());
        return new HullMesh.Skin(plankSprite, logSprite, stripped, side(Blocks.DARK_OAK_PLANKS.asItem(), Blocks.DARK_OAK_PLANKS.defaultBlockState()),
                side(Blocks.LIGHT_BLUE_STAINED_GLASS.asItem(), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState()),
                side(Blocks.BLACK_CONCRETE.asItem(), Blocks.BLACK_CONCRETE.defaultBlockState()), side(Blocks.STRIPPED_SPRUCE_LOG.asItem(), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()), sail,
                paint == null ? plankSprite : Minecraft.getInstance().getTextureAtlas(ATLAS).apply(PAINTED), paint == null ? -1 : paint.getTextureDiffuseColor(),
                side(Blocks.OCHRE_FROGLIGHT.asItem(), Blocks.OCHRE_FROGLIGHT.defaultBlockState()));
    }

    static TextureAtlasSprite sprite(Item item) {
        return side(item, Blocks.OAK_PLANKS.defaultBlockState());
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
