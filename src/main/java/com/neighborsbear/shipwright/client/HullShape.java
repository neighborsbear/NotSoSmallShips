package com.neighborsbear.shipwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.build.SiteLayout;
import com.neighborsbear.shipwright.deck.Deck;
import com.neighborsbear.shipwright.ice.IceBreaking;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * 화면에 그려지는 선체의 실제 모양. 배를 한 번 그려 보며 면을 모아 두었다가
 * 뱃머리에 꼭 맞는 쇄빙 철판을 만들고, 닻줄이 넘어갈 뱃전을 찾는다. 그래서 어느 애드온의 배에도 맞는다.
 *
 * 좌표는 배 좌표다: x = 앞(v), y = 높이, z = 옆(h).
 */
public final class HullShape {
    /** @param side 뱃전 바깥까지의 거리, @param top 뱃전 꼭대기의 높이 */
    public record Rail(float side, float top) {}

    private record Face(float[] xyz, float nx, float ny, float nz) {}

    private record Plate(float[] xyz, float nx, float ny, float nz) {}

    private static final Map<EntityType<?>, HullShape> CACHE = new HashMap<>();
    private static final ResourceLocation[] SPRITES = {Shipwright.id("block/icebreaker_plate"), Shipwright.id("block/reinforced_icebreaker_plate")};
    private static final float SLICE = 0.25F, GAP = 0.03F;

    private final List<Face> faces;
    private final List<Plate> plates = new ArrayList<>();
    /** 뱃머리 날. {높이, 앞 끝} */
    private final List<float[]> blade = new ArrayList<>();
    private final Map<Integer, Rail> rails = new HashMap<>();
    private final float deck, scale;

    private HullShape(Ship ship, List<Face> faces) {
        this.faces = faces;
        SiteLayout layout = SiteLayout.of(ship.getParts());
        // 용머리처럼 솟은 상자가 아니라 배 가운데의 갑판을 기준으로 삼는다
        float middle = Deck.deckAt(ship, 0, 0);
        deck = Float.isNaN(middle) ? layout.deck() : middle;
        scale = Mth.clamp(layout.bow() / 6, 0.6F, 2.5F);
        plate(layout);
    }

    /** @param draw 배 좌표에 놓인 PoseStack과 받을 곳을 주면 선체를 한 번 그린다 */
    public static HullShape get(Ship ship, BiConsumer<PoseStack, VertexConsumer> draw) {
        return CACHE.computeIfAbsent(ship.getType(), type -> {
            Capture capture = new Capture();
            draw.accept(new PoseStack(), capture);
            return new HullShape(ship, capture.faces);
        });
    }

    @Nullable
    static HullShape known(Ship ship) {
        return CACHE.get(ship.getType());
    }

    public static void clear() {
        CACHE.clear();
    }

    /** 갑판 높이에서 그 자리의 뱃전. 화면에 보이는 선체를 못 찾으면 null. */
    @Nullable
    Rail rail(float v) {
        return rails.computeIfAbsent(Math.round(v * 2), key -> {
            float side = 0, top = deck;
            List<float[]> near = new ArrayList<>();
            for (Face face : faces) {
                float[] cut = clip(clip(clip(clip(face.xyz, 0, 1, v - 0.15F), 0, -1, v + 0.15F), 1, 1, deck - 0.8F), 1, -1, deck + 1.1F);
                if (cut.length >= 9) near.add(cut);
            }
            for (float[] cut : near) for (int i = 0; i < cut.length; i += 3) if (cut[i + 1] < deck + 0.4F) side = Math.max(side, Math.abs(cut[i + 2]));
            for (float[] cut : near) for (int i = 0; i < cut.length; i += 3) if (Math.abs(cut[i + 2]) > side - 0.4F) top = Math.max(top, cut[i + 1]);
            return side == 0 ? null : new Rail(side, top);
        });
    }

    /* ---------- 쇄빙 선수 ---------- */

    private void plate(SiteLayout layout) {
        float bottom = Float.MAX_VALUE;
        for (Face face : faces) for (int i = 1; i < face.xyz.length; i += 3) bottom = Math.min(bottom, face.xyz[i]);
        float top = Math.max(0.4F, deck * 0.8F), reach = Mth.clamp(layout.bow() * 0.28F, 0.7F, 6);
        for (float y = bottom; y < top - 0.01F; y += SLICE) {
            float end = Math.min(y + SLICE, top), front = Float.NEGATIVE_INFINITY;
            List<Face> slice = new ArrayList<>();
            for (Face face : faces) {
                float[] cut = clip(clip(face.xyz, 1, 1, y), 1, -1, end);
                if (cut.length < 9) continue;
                slice.add(new Face(cut, face.nx, face.ny, face.nz));
                for (int i = 0; i < cut.length; i += 3) if (Math.abs(cut[i + 2]) < 0.45F) front = Math.max(front, cut[i]);
            }
            if (front < 0) continue;
            blade.add(new float[]{y, end, front});
            for (Face face : slice) {
                float[] cut = clip(face.xyz, 0, 1, front - reach);
                if (cut.length < 9) continue;
                float h = 0;
                for (int i = 2; i < cut.length; i += 3) h += cut[i];
                // 배 안쪽을 보는 면과 바닥, 갑판에는 붙이지 않는다
                if (face.nx < -0.5F || Math.abs(face.ny) > 0.8F || Math.abs(face.nz) > 0.5F && face.nz * h < 0) continue;
                for (int i = 0; i < cut.length; i += 3) {
                    cut[i] += face.nx * GAP;
                    cut[i + 1] += face.ny * GAP;
                    cut[i + 2] += face.nz * GAP;
                }
                plates.add(new Plate(cut, face.nx, face.ny, face.nz));
            }
        }
    }

    /** 배 좌표에 놓인 pose에 쇄빙 선수를 그린다 */
    public void renderBow(Ship ship, PoseStack.Pose pose, MultiBufferSource buffers, int light) {
        int tier = IceBreaking.tierOf(ship);
        if (tier <= 0) return;
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(Skins.ATLAS).apply(SPRITES[Math.min(tier, 2) - 1]);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(Skins.ATLAS));
        for (Plate plate : plates) {
            float[] p = plate.xyz;
            int n = p.length / 3;
            for (int i = 1; i + 1 < n; i += 2) {
                int[] corners = {0, i, i + 1, Math.min(i + 2, n - 1)};
                // 한 블록이 넘는 면에서는 무늬가 이어지게 가장 작은 칸을 기준으로 삼는다
                float baseU = Float.MAX_VALUE, baseV = Float.MAX_VALUE;
                for (int c : corners) {
                    baseU = Math.min(baseU, along(plate, c));
                    baseV = Math.min(baseV, p[c * 3 + 1]);
                }
                baseU = Mth.floor(baseU);
                baseV = Mth.floor(baseV + 0.001F);
                for (int c : corners) {
                    out.addVertex(pose, p[c * 3], p[c * 3 + 1], p[c * 3 + 2]).setColor(-1)
                            .setUv(sprite.getU(Mth.clamp(along(plate, c) - baseU, 0, 1)), sprite.getV(Mth.clamp(1 - (p[c * 3 + 1] - baseV), 0, 1)))
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, plate.nx, plate.ny, plate.nz);
                }
            }
        }
        float thick = 0.13F * scale, out1 = 0.22F * scale;
        for (float[] b : blade) BerthRenderer.box(pose, out, sprite, light, b[2] - 0.3F, b[0], -thick, b[2] + out1, b[1], thick);
    }

    private static float along(Plate plate, int corner) {
        return Math.abs(plate.nz) > 0.5F ? plate.xyz[corner * 3] : plate.xyz[corner * 3 + 2];
    }

    /** 볼록한 다각형에서 sign * (값 - limit) >= 0 인 쪽만 남긴다 */
    private static float[] clip(float[] p, int axis, int sign, float limit) {
        int n = p.length / 3, m = 0;
        float[] out = new float[(n + 2) * 3];
        for (int i = 0; i < n; i++) {
            int a = i * 3, b = (i + 1) % n * 3;
            float da = sign * (p[a + axis] - limit), db = sign * (p[b + axis] - limit);
            if (da >= 0) {
                System.arraycopy(p, a, out, m, 3);
                m += 3;
            }
            if (da >= 0 != db >= 0) {
                float t = da / (da - db);
                for (int k = 0; k < 3; k++) out[m++] = p[a + k] + (p[b + k] - p[a + k]) * t;
            }
        }
        return java.util.Arrays.copyOf(out, m);
    }

    /** 그려지는 사각형을 그대로 모은다 */
    private static final class Capture implements VertexConsumer {
        final List<Face> faces = new ArrayList<>();
        private float[] xyz = new float[12];
        private int count;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            xyz[count * 3] = x;
            xyz[count * 3 + 1] = y;
            xyz[count * 3 + 2] = z;
            count++;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if (count == 4) {
                faces.add(new Face(xyz, x, y, z));
                xyz = new float[12];
                count = 0;
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }
    }
}
