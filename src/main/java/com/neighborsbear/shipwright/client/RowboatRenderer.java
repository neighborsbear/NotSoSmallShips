package com.neighborsbear.shipwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.neighborsbear.shipwright.build.SiteLayout;
import com.neighborsbear.shipwright.build.Stage;
import com.neighborsbear.shipwright.build.Woods;
import com.neighborsbear.shipwright.deck.Paint;
import com.neighborsbear.shipwright.ship.Rowboat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;

import java.util.ArrayList;
import java.util.List;

/** 노 젓는 배. 조각마다 붙는 단계가 있어 건조 중인 모습도 같은 조각으로 그린다. */
public class RowboatRenderer extends OwnHullRenderer<Rowboat> {
    private enum Tex { PLANKS, LOG, STRIPPED, HULL }

    private record Piece(Stage stage, Tex tex, float x0, float y0, float z0, float x1, float y1, float z1) {}

    /** 앞 끝과 뒤 끝의 단면이 서로 달라 옆 판과 빈틈없이 이어지는 판. 단면은 {아래 y, 아래 z, 위 y, 위 z}의 바깥선이고 두께만큼 안쪽에 면이 하나 더 있다. */
    private record Plank(Stage stage, Tex tex, float x0, float x1, float[] a, float[] b, float thick) {}

    private static final List<Plank> PLANKS = new ArrayList<>();
    private static final List<Piece> PIECES = new ArrayList<>();
    private static final float STEP = 0.2F, RIM = 0.95F;

    static {
        float stern = -Rowboat.LENGTH / 2, bow = Rowboat.LENGTH / 2, keel = -Rowboat.DRAFT;
        int steps = Math.round(Rowboat.LENGTH / STEP);
        // 옆판 세 줄의 아래위 선. 줄끼리 같은 선을 나눠 가져서 틈이 없다.
        float[] flare = {0.72F, 0.86F, 0.95F, 1.0F};
        for (int i = 0; i < steps; i++) {
            float v = stern + STEP * i, end = v + STEP, from = Rowboat.halfWidth(v), to = Math.max(0, Rowboat.halfWidth(Math.min(end, bow)));
            float rise = sheer(v), riseEnd = sheer(end);
            add(Stage.KEEL, Tex.LOG, v, keel - 0.1F, -0.1F, end, keel + 0.06F, 0.1F);
            for (int side = -1; side <= 1; side += 2) {
                PLANKS.add(new Plank(Stage.PLANKING, Tex.HULL, v, end, new float[]{keel, 0, keel, side * from * flare[0]}, new float[]{keel, 0, keel, side * to * flare[0]}, 0.1F));
                for (int row = 0; row < 3; row++) {
                    float low = keel + RIM * row / 3, high = keel + RIM * (row + 1) / 3;
                    PLANKS.add(new Plank(Stage.PLANKING, Tex.HULL, v, end, new float[]{low + rise * row / 3, side * from * flare[row], high + rise * (row + 1) / 3, side * from * flare[row + 1]},
                            new float[]{low + riseEnd * row / 3, side * to * flare[row], high + riseEnd * (row + 1) / 3, side * to * flare[row + 1]}, 0.08F));
                }
                // 뱃전 위의 난간
                float rim = keel + RIM;
                PLANKS.add(new Plank(Stage.DECK, Tex.STRIPPED, v, end, new float[]{rim + rise, side * (from + 0.04F), rim + rise + 0.08F, side * (from + 0.04F)},
                        new float[]{rim + riseEnd, side * (to + 0.04F), rim + riseEnd + 0.08F, side * (to + 0.04F)}, 0.16F));
            }
            float floor = Math.min(from, to) * 0.7F;
            if (floor > 0.1F) add(Stage.DECK, Tex.PLANKS, v, keel + 0.1F, -floor, end, keel + 0.15F, floor);
        }
        float back = Rowboat.halfWidth(stern + 0.1F);
        add(Stage.PLANKING, Tex.HULL, stern - 0.06F, keel, -back, stern + 0.04F, keel + RIM + 0.3F, back);
        add(Stage.KEEL, Tex.LOG, bow - 0.08F, keel - 0.1F, -0.09F, bow + 0.12F, keel + RIM + 0.5F, 0.09F);
        for (float v = stern + 0.5F; v < bow - 0.5F; v += 0.7F) {
            float half = Rowboat.halfWidth(v) * 0.9F;
            add(Stage.FRAME, Tex.STRIPPED, v, keel + 0.1F, -half * 0.75F, v + 0.1F, keel + 0.18F, half * 0.75F);
            for (int side = -1; side <= 1; side += 2) {
                float h = side * half * 0.86F;
                add(Stage.FRAME, Tex.STRIPPED, v, keel + 0.1F, h - 0.05F, v + 0.1F, keel + RIM - 0.05F, h + 0.05F);
            }
        }
        for (float v : new float[]{-1.6F, -0.3F, 1.0F}) {
            float half = Rowboat.halfWidth(v + 0.2F) - 0.06F;
            add(Stage.DECK, Tex.PLANKS, v, keel + 0.52F, -half, v + 0.4F, keel + 0.6F, half);
        }
    }

    /** 뱃머리와 고물로 갈수록 뱃전이 솟는 높이 */
    private static float sheer(float v) {
        float t = Math.abs(v) / (Rowboat.LENGTH / 2);
        return t * t * t * 0.35F;
    }

    private static void add(Stage stage, Tex tex, float x0, float y0, float z0, float x1, float y1, float z1) {
        PIECES.add(new Piece(stage, tex, x0, y0, z0, x1, y1, z1));
    }

    public RowboatRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(Rowboat boat, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.pushPose();
        pose.mulPose(Axis.ZN.rotationDegrees(boat.getWaveAngle(partial)));
        pose.mulPose(Axis.YP.rotationDegrees(90));
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(Skins.ATLAS));
        HullMesh.Skin skin = Skins.of(Woods.of(boat), "white", Paint.of(boat));
        draw(pose.last(), out, skin, light, Stage.values().length, null, null);
        HullShape.get(boat, (stack, hull) -> draw(stack.last(), hull, skin, light, Stage.values().length, null, null)).renderBow(boat, pose.last(), buffers, light);
        out = buffers.getBuffer(RenderType.entityCutoutNoCull(Skins.ATLAS));
        for (int side = 0; side < 2; side++) oar(pose, out, skin, light, side, boat.getRowingTime(side, partial));
        // 배 안에는 물이 보이지 않게 가린다
        VertexConsumer mask = buffers.getBuffer(RenderType.waterMask());
        for (float v = -Rowboat.LENGTH / 2; v < Rowboat.LENGTH / 2 - 0.3F; v += STEP) {
            float half = Rowboat.halfWidth(v + STEP / 2) * 0.9F, y = 0.35F;
            mask.addVertex(pose.last(), v, y, -half);
            mask.addVertex(pose.last(), v, y, half);
            mask.addVertex(pose.last(), v + STEP, y, half);
            mask.addVertex(pose.last(), v + STEP, y, -half);
        }
        pose.popPose();
        super.render(boat, yaw, partial, pose, buffers, light);
    }

    static void draw(PoseStack.Pose pose, VertexConsumer out, HullMesh.Skin skin, int light, int stage, float[] sites, SiteLayout layout) {
        for (Piece p : PIECES) {
            if (!built(p.stage, (p.x0 + p.x1) / 2, p.y0, (p.z0 + p.z1) / 2, stage, sites, layout)) continue;
            BerthRenderer.box(pose, out, sprite(skin, p.tex), light, p.tex == Tex.HULL ? skin.paint() : -1, p.x0, p.y0, p.z0, p.x1, p.y1, p.z1);
        }
        for (Plank p : PLANKS) {
            if (built(p.stage, (p.x0 + p.x1) / 2, p.a[0], p.a[1] + p.a[3], stage, sites, layout)) plank(pose, out, sprite(skin, p.tex), light, p.tex == Tex.HULL ? skin.paint() : -1, p);
        }
    }

    private static boolean built(Stage piece, float v, float y, float h, int stage, float[] sites, SiteLayout layout) {
        if (piece.ordinal() != stage) return piece.ordinal() < stage;
        float when = piece == Stage.PLANKING ? Mth.clamp((y + Rowboat.DRAFT) / RIM, 0, 0.99F) : layout.along(v);
        return when < sites[layout.siteAt(piece, v, h)];
    }

    private static TextureAtlasSprite sprite(HullMesh.Skin skin, Tex tex) {
        return switch (tex) {
            case PLANKS -> skin.planks();
            case LOG -> skin.log();
            case STRIPPED -> skin.stripped();
            case HULL -> skin.hull();
        };
    }

    private static void plank(PoseStack.Pose pose, VertexConsumer out, TextureAtlasSprite sprite, int light, int color, Plank p) {
        boolean flat = p.a[0] == p.a[2] && p.a[1] == 0;
        float side = Math.signum(p.a[1] + p.a[3] + p.b[1] + p.b[3]);
        float dy = flat ? p.thick : 0, dz = flat ? 0 : -side * p.thick;
        // 바깥면, 안쪽 면, 윗면과 아랫면. 앞뒤 끝은 옆 판과 맞닿아 보이지 않는다.
        float along = Mth.positiveModulo(p.x0, 1);
        quad(pose, out, sprite, light, color, p, along, 0, 0, flat ? -1 : 0, flat ? 0 : side);
        quad(pose, out, sprite, light, color, p, along, dy, dz, flat ? 1 : 0, flat ? 0 : -side);
        if (flat) return;
        for (int edge = 0; edge < 4; edge += 2) {
            float ny = edge == 0 ? -1 : 1;
            vertex(pose, out, sprite, light, color, p.x0, p.a[edge], p.a[edge + 1], along, 0, 0, ny, 0);
            vertex(pose, out, sprite, light, color, p.x1, p.b[edge], p.b[edge + 1], along + STEP, 0, 0, ny, 0);
            vertex(pose, out, sprite, light, color, p.x1, p.b[edge], p.b[edge + 1] + dz, along + STEP, p.thick, 0, ny, 0);
            vertex(pose, out, sprite, light, color, p.x0, p.a[edge], p.a[edge + 1] + dz, along, p.thick, 0, ny, 0);
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer out, TextureAtlasSprite sprite, int light, int color, Plank p, float along, float dy, float dz, float ny, float nz) {
        float high = Math.max(0.0625F, Math.max(Math.abs(p.a[2] - p.a[0]), Math.abs(p.a[3] - p.a[1])));
        // 옆판이 앞으로 갈수록 오므라드는 만큼 법선도 앞을 향한다
        float nx = nz == 0 ? 0 : (p.a[3] - p.b[3]) / (p.x1 - p.x0) * Math.signum(p.a[3]) * (dz == 0 ? 1 : -1);
        float size = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        vertex(pose, out, sprite, light, color, p.x0, p.a[0] + dy, p.a[1] + dz, along, high, nx / size, ny / size, nz / size);
        vertex(pose, out, sprite, light, color, p.x1, p.b[0] + dy, p.b[1] + dz, along + STEP, high, nx / size, ny / size, nz / size);
        vertex(pose, out, sprite, light, color, p.x1, p.b[2] + dy, p.b[3] + dz, along + STEP, 0, nx / size, ny / size, nz / size);
        vertex(pose, out, sprite, light, color, p.x0, p.a[2] + dy, p.a[3] + dz, along, 0, nx / size, ny / size, nz / size);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, TextureAtlasSprite sprite, int light, int color, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(sprite.getU(Mth.clamp(u, 0, 1)), sprite.getV(Mth.clamp(v, 0, 1))).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    private static void oar(PoseStack pose, VertexConsumer out, HullMesh.Skin skin, int light, int side, float time) {
        float sign = side == 0 ? -1 : 1;
        pose.pushPose();
        pose.translate(0.35, -Rowboat.DRAFT + RIM + 0.12, sign * Rowboat.halfWidth(0.35F));
        // 앞뒤로 젓고, 앞으로 되돌릴 때는 물 밖으로 든다
        pose.mulPose(Axis.YP.rotationDegrees(sign * Mth.sin(time) * 32));
        pose.mulPose(Axis.XP.rotationDegrees(sign * (22 + Mth.cos(time) * 14)));
        float in = -0.75F, tip = 1.9F;
        float a = sign > 0 ? in : -tip, b = sign > 0 ? tip : -in;
        BerthRenderer.box(pose.last(), out, skin.stripped(), light, -1, -0.04F, -0.04F, a, 0.04F, 0.04F, b);
        float c = sign > 0 ? tip - 0.65F : -tip, d = sign > 0 ? tip : -tip + 0.65F;
        BerthRenderer.box(pose.last(), out, skin.planks(), light, -1, -0.14F, -0.03F, c, 0.14F, 0.03F, d);
        pose.popPose();
    }
}
