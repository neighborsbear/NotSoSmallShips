package com.neighborsbear.shipwright.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.build.Woods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 모드 나무로 지은 Small Ships 배의 텍스처. 설치된 Small Ships의 참나무 그림을 틀로 삼고,
 * 나무로 칠해진 칸만 그 모드의 판자 텍스처에서 가져온 색으로 바꾼다. 픽셀 하나하나를 바꾸므로 흐려지지 않는다.
 */
public final class ShipTextures {
    private static final Map<Item, ResourceLocation> CACHE = new HashMap<>();

    public static ResourceLocation get(Item planks, ResourceLocation original) {
        return CACHE.computeIfAbsent(planks, p -> {
            try {
                return make(p);
            } catch (IOException | RuntimeException e) {
                Shipwright.LOGGER.warn("Could not make a ship texture for {}", Woods.id(p), e);
                return original;
            }
        });
    }

    /** 리소스팩이 바뀌면 판자 그림도 바뀌었을 수 있다 */
    public static void clear() {
        for (ResourceLocation id : CACHE.values()) if (id.getNamespace().equals(Shipwright.ID)) Minecraft.getInstance().getTextureManager().release(id);
        CACHE.clear();
    }

    private static NativeImage read(String wood) throws IOException {
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        try (InputStream in = resources.open(ResourceLocation.fromNamespaceAndPath("smallships", "textures/entity/ship/" + wood + ".png"))) {
            return NativeImage.read(in);
        }
    }

    private static ResourceLocation make(Item planks) throws IOException {
        NativeImage sheet = read("oak");
        try (NativeImage other = read("cherry")) {
            // 나무마다 달라지는 칸이 곧 나무로 된 칸이다. 상자나 돛은 어느 나무든 같다.
            boolean comparable = other.getWidth() == sheet.getWidth() && other.getHeight() == sheet.getHeight();
            TreeMap<Long, Integer> shades = new TreeMap<>();
            int total = 0;
            for (int y = 0; y < sheet.getHeight(); y++) {
                for (int x = 0; x < sheet.getWidth(); x++) {
                    int color = sheet.getPixelRGBA(x, y);
                    if (color >>> 24 == 0 || !comparable || color == other.getPixelRGBA(x, y)) continue;
                    shades.merge(order(color), 1, Integer::sum);
                    total++;
                }
            }
            List<Integer> palette = pixels(Skins.sprite(planks));
            palette.sort((a, b) -> Long.compare(order(a), order(b)));
            // 어두운 순서로 같은 자리에 있는 색끼리 잇는다
            Map<Integer, Integer> swap = new HashMap<>();
            int before = 0;
            for (Map.Entry<Long, Integer> shade : shades.entrySet()) {
                float middle = (before + shade.getValue() / 2F) / total;
                swap.put((int) (long) shade.getKey(), palette.get(Math.min(palette.size() - 1, (int) (middle * palette.size()))));
                before += shade.getValue();
            }
            for (int y = 0; y < sheet.getHeight(); y++) {
                for (int x = 0; x < sheet.getWidth(); x++) {
                    int color = sheet.getPixelRGBA(x, y);
                    if (color >>> 24 == 0 || !comparable || color == other.getPixelRGBA(x, y)) continue;
                    sheet.setPixelRGBA(x, y, color & 0xFF000000 | swap.get(color) & 0xFFFFFF);
                }
            }
        }
        ResourceLocation id = Woods.id(planks);
        ResourceLocation name = Shipwright.id("ship/" + id.getNamespace() + "/" + id.getPath());
        Minecraft.getInstance().getTextureManager().register(name, new DynamicTexture(sheet));
        return name;
    }

    private static List<Integer> pixels(TextureAtlasSprite sprite) {
        List<Integer> out = new ArrayList<>();
        for (int y = 0; y < sprite.contents().height(); y++) {
            for (int x = 0; x < sprite.contents().width(); x++) {
                int color = sprite.getPixelRGBA(0, x, y);
                if (color >>> 24 != 0) out.add(color);
            }
        }
        if (out.isEmpty()) throw new IllegalStateException("empty sprite");
        return out;
    }

    /** 밝기를 앞에, 색을 뒤에 둔 정렬 열쇠. 색은 NativeImage의 ABGR 순서다. */
    private static long order(int abgr) {
        int r = abgr & 255, g = abgr >> 8 & 255, b = abgr >> 16 & 255;
        return (long) (r * 299 + g * 587 + b * 114) << 32 | abgr & 0xFFFFFFFFL;
    }

    private ShipTextures() {
    }
}
