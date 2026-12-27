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
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;

import java.util.ArrayList;
import java.util.List;

/** 노 젓는 배. 조각마다 붙는 단계가 있어 건조 중인 모습도 같은 조각으로 그린다. */
public class RowboatRenderer extends OwnHullRenderer<Rowboat> {
    private enum Tex { PLANKS, LOG, STRIPPED, HULL }

    private record Piece(Stage stage, Tex tex, float x0, float y0, float z0, float x1, float y1, float z1) {}

    private static final List<Piece> PIECES = new ArrayList<>();
    private static final float STEP = 0.2F, RIM = 0.95F;

    static {
        float stern = -Rowboat.LENGTH / 2, bow = Rowboat.LENGTH / 2, keel = -Rowboat.DRAFT;
        for (float v = stern; v < bow - 0.01F; v += STEP) {
            float half = Rowboat.halfWidth(v + STEP / 2), end = v + STEP;
            // 뱃머리와 고물로 갈수록 전이 솟는다
            float t = Math.abs(v + STEP / 2) / bow, rise = Math.round(t * t * t * 0.35F * 16) / 16F;
            add(Stage.KEEL, Tex.LOG, v, keel - 0.1F, -0.1F, end, keel + 0.06F, 0.1F);
            add(Stage.PLANKING, Tex.HULL, v, keel, -half * 0.7F, end, keel + 0.1F, half * 0.7F);
            for (int side = -1; side <= 1; side += 2) {
                float[] out = {0.78F, 0.92F, 1.0F};
                for (int row = 0; row < 3; row++) {
                    float h = side * Math.max(0.06F, half * out[row]), y = keel + 0.05F + row * 0.3F;
                    add(Stage.PLANKING, Tex.HULL, v, y, h - 0.05F, end, y + 0.3F + (row == 2 ? rise : 0), h + 0.05F);
                }
                float h = side * Math.max(0.06F, half);
                add(Stage.DECK, Tex.STRIPPED, v, keel + RIM + rise, h - 0.08F, end, keel + RIM + 0.07F + rise, h + 0.08F);
            }
            if (Math.abs(v) < bow - 0.7F) add(Stage.DECK, Tex.PLANKS, v, keel + 0.1F, -half * 0.68F, end, keel + 0.15F, half * 0.68F);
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
            if (p.stage.ordinal() > stage) continue;
            if (p.stage.ordinal() == stage) {
                float v = (p.x0 + p.x1) / 2, h = (p.z0 + p.z1) / 2;
                float when = p.stage == Stage.PLANKING ? Mth.clamp((p.y0 + Rowboat.DRAFT) / RIM, 0, 0.99F) : layout.along(v);
                if (when >= sites[layout.siteAt(p.stage, v, h)]) continue;
            }
            TextureAtlasSprite sprite = switch (p.tex) {
                case PLANKS -> skin.planks();
                case LOG -> skin.log();
                case STRIPPED -> skin.stripped();
                case HULL -> skin.hull();
            };
            BerthRenderer.box(pose, out, sprite, light, p.tex == Tex.HULL ? skin.paint() : -1, p.x0, p.y0, p.z0, p.x1, p.y1, p.z1);
        }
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
