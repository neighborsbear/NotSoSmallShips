package com.neighborsbear.shipwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.neighborsbear.shipwright.build.BerthBlockEntity;
import com.neighborsbear.shipwright.build.SiteLayout;
import com.neighborsbear.shipwright.build.Stage;
import com.neighborsbear.shipwright.build.Woods;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.neighborsbear.shipwright.ship.Rowboat;
import com.talhanation.smallships.api.ShipType;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import com.talhanation.smallships.world.entity.ship.sail.SailDamage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import java.util.WeakHashMap;

/** 물 위 받침대에서 자라나는 배를 그린다. */
public class BerthRenderer implements BlockEntityRenderer<BerthBlockEntity> {
    private record Shown(String key, Ship ship) {}

    private final WeakHashMap<BerthBlockEntity, Shown> dummies = new WeakHashMap<>();

    public BerthRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(BerthBlockEntity berth, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockPos spot = berth.spot();
        ShipType type = berth.shipType();
        if (!berth.isBuilding() || type == null || spot == null || berth.getLevel() == null) return;
        Ship ship = dummy(berth, type);
        if (ship == null) return;

        SiteLayout layout = berth.layout();
        if (layout == null) return;
        float keel = layout.keel(), bow = layout.bow(), stern = layout.stern(), half = layout.half(), deck = layout.deck();
        // 받침대 위에서는 용골이 물 위에 나와 있고, 진수하면 물로 내려간다
        float launch = berth.launchProgress(partial);
        float lift = layout.lift() * (1 - launch * launch * (3 - 2 * launch));
        BlockPos at = berth.getBlockPos();
        int worldLight = LevelRenderer.getLightColor(berth.getLevel(), spot.above(2));

        pose.pushPose();
        pose.translate(spot.getX() + 0.5 - at.getX(), spot.getY() + 1.0 - at.getY(), spot.getZ() + 0.5 - at.getZ());
        int stage = berth.stageIndex();
        float progress = berth.stageProgress();
        float[] sites = new float[berth.isFinished() ? 0 : layout.count(Stage.byIndex(stage))];
        for (int i = 0; i < sites.length; i++) sites[i] = berth.siteProgress(i);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-berth.yaw() - 90));
        VertexConsumer blocks = buffers.getBuffer(RenderType.entityCutoutNoCull(Skins.ATLAS));
        HullMesh.Skin skin = Skins.of(berth.wood(), "white");
        if (!berth.isLaunching()) cradle(pose.last(), blocks, skin, worldLight, stern, bow, half, keel + lift, deck + lift, stage);
        pose.translate(0, lift, 0);
        if (ship instanceof GiantShip giant) {
            Meshes.get(giant.design()).renderBuilding(pose.last(), blocks, skin, worldLight, stage, sites, layout);
            pose.popPose();
        } else if (ship instanceof Rowboat) {
            RowboatRenderer.draw(pose.last(), blocks, skin, worldLight, stage, sites, layout);
            pose.popPose();
        } else {
            if (stage <= Stage.PLANKING.ordinal()) skeleton(pose.last(), blocks, skin, worldLight, ship, layout, stage, sites);
            pose.popPose();
            if (stage >= Stage.PLANKING.ordinal()) {
                float bottom = keel - 1, top = ship.getRenderPoseHeight() + mastTop(ship) + 4;
                float limit = switch (Stage.byIndex(Math.min(stage, Stage.values().length - 1))) {
                    case PLANKING -> Mth.lerp(progress, bottom, deck);
                    case DECK -> Mth.lerp(progress, deck, deck + 2.2F);
                    case MAST -> Mth.lerp(progress, deck + 2.2F, top);
                    default -> top;
                };
                boolean sails = stage > Stage.RIGGING.ordinal() || stage == Stage.RIGGING.ordinal() && progress > 0.5F;
                SailDamage.setHealth(ship, sails ? SailDamage.getMaxHealth(ship) : 0);
                pose.pushPose();
                pose.translate(0, lift, 0);
                float origin = pose.last().pose().m31();
                Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(ship)
                        .render(ship, berth.yaw(), 0, pose, new ClipBuffers(buffers, origin + limit), worldLight);
                pose.popPose();
            }
        }
        pose.popPose();
        marks(berth, layout, pose, buffers);
    }

    /** 손에 든 재료를 받을 수 있는 자리를 테두리로 보여 준다 */
    private static void marks(BerthBlockEntity berth, SiteLayout layout, PoseStack pose, MultiBufferSource buffers) {
        var player = Minecraft.getInstance().player;
        if (player == null || berth.isFinished() || Minecraft.getInstance().options.hideGui || !berth.accepts(player.getMainHandItem())) return;
        BlockPos spot = berth.spot(), at = berth.getBlockPos();
        double angle = Math.toRadians(-berth.yaw() - 90), cos = Math.cos(angle), sin = Math.sin(angle);
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (int i = 0; i < layout.count(Stage.byIndex(berth.stageIndex())); i++) {
            if (!berth.accepts(i, player.getMainHandItem())) continue;
            SiteLayout.Box box = layout.box(Stage.byIndex(berth.stageIndex()), i);
            double x = spot.getX() + 0.5 + box.v() * cos + box.h() * sin - at.getX(), y = spot.getY() + 1 + box.y() - at.getY(), z = spot.getZ() + 0.5 + box.h() * cos - box.v() * sin - at.getZ();
            double r = box.width() / 2 - 0.06;
            LevelRenderer.renderLineBox(pose, lines, x - r, y, z - r, x + r, y + box.height(), z + r, 0.95F, 0.8F, 0.45F, 0.8F);
        }
    }

    private static float mastTop(Ship ship) {
        float top = 4;
        for (ShipPartEntity.Definition part : ship.getParts()) top = Math.max(top, part.y() + part.height());
        return top;
    }

    private Ship dummy(BerthBlockEntity berth, ShipType type) {
        String key = type.getId() + "/" + berth.wood();
        Shown shown = dummies.get(berth);
        if (shown == null || !shown.key.equals(key)) {
            Ship ship = type.summon(berth.getLevel(), 0, -100, 0);
            if (ship == null) return null;
            Woods.apply(ship, berth.wood());
            ship.setCustomName(null);
            shown = new Shown(key, ship);
            dummies.put(berth, shown);
        }
        return shown.ship;
    }

    /** 받침 기둥과 비계. 돛대를 세우기 시작하면 비계는 치운다. */
    private static void cradle(PoseStack.Pose pose, VertexConsumer out, HullMesh.Skin skin, int light, float stern, float bow, float half, float keel, float deck, int stage) {
        TextureAtlasSprite log = skin.stripped(), planks = skin.planks();
        float step = 3;
        for (float v = stern + 1; v < bow - 0.5F; v += step) {
            box(pose, out, log, light, v - 0.2F, -4, -0.6F, v + 0.2F, keel - 0.05F, -0.2F);
            box(pose, out, log, light, v - 0.2F, -4, 0.2F, v + 0.2F, keel - 0.05F, 0.6F);
            box(pose, out, log, light, v - 0.2F, keel - 0.3F, -half - 0.8F, v + 0.2F, keel - 0.05F, half + 0.8F);
        }
        if (stage < Stage.FRAME.ordinal() || stage > Stage.DECK.ordinal()) return;
        for (int side = -1; side <= 1; side += 2) {
            float h = side * (half + 0.7F);
            for (float v = stern + 1; v < bow - 0.5F; v += step) box(pose, out, log, light, v - 0.12F, -4, h - 0.12F, v + 0.12F, deck + 0.8F, h + 0.12F);
            for (float y = keel + 1.6F; y < deck; y += 2.2F) box(pose, out, planks, light, stern + 0.6F, y - 0.08F, Math.min(h, h + side * 0.9F), bow - 0.6F, y + 0.08F, Math.max(h, h + side * 0.9F));
        }
    }

    /** Small Ships의 배는 뼈대가 따로 없어서 충돌 상자의 크기에 맞춰 용골과 늑골을 그린다. */
    private static void skeleton(PoseStack.Pose pose, VertexConsumer out, HullMesh.Skin skin, int light, Ship ship, SiteLayout layout, int stage, float[] sites) {
        float stern = layout.stern(), bow = layout.bow(), keel = layout.keel(), deck = layout.deck(), step = (bow - stern) / layout.sections();
        for (int i = 0; i < layout.sections(); i++) {
            float grown = stage == 0 ? sites[i] : 1;
            box(pose, out, skin.log(), light, stern + step * i, keel, -0.2F, stern + step * (i + grown), keel + 0.4F, 0.2F);
        }
        if (stage < 1) return;
        for (float v = stern + 0.6F; v < bow - 0.3F; v += 1.1F) {
            if (stage == 1 && layout.along(v) >= sites[layout.siteAt(Stage.FRAME, v, 0)]) continue;
            float half = 0;
            for (ShipPartEntity.Definition part : ship.getParts()) {
                if (!part.mast() && Math.abs(part.v() - v) <= part.width() / 2 + 0.01F) half = Math.max(half, Math.abs(part.h()) + part.width() / 2);
            }
            half = Math.max(0.35F, half * 0.72F);
            float mid = Mth.lerp(0.35F, keel, deck - 0.6F), top = Math.max(mid + 0.4F, deck - 0.6F);
            for (int side = -1; side <= 1; side += 2) {
                float inner = side * half * 0.6F, outer = side * half;
                box(pose, out, skin.stripped(), light, v - 0.12F, keel + 0.3F, Math.min(0, inner), v + 0.12F, keel + 0.55F, Math.max(0, inner));
                box(pose, out, skin.stripped(), light, v - 0.12F, keel + 0.3F, inner - 0.12F, v + 0.12F, mid, inner + 0.12F);
                box(pose, out, skin.stripped(), light, v - 0.12F, mid - 0.24F, Math.min(inner, outer), v + 0.12F, mid, Math.max(inner, outer));
                box(pose, out, skin.stripped(), light, v - 0.12F, mid - 0.24F, outer - 0.12F, v + 0.12F, top, outer + 0.12F);
            }
        }
    }

    static void box(PoseStack.Pose pose, VertexConsumer out, TextureAtlasSprite sprite, int light, float x0, float y0, float z0, float x1, float y1, float z1) {
        box(pose, out, sprite, light, -1, x0, y0, z0, x1, y1, z1);
    }

    static void box(PoseStack.Pose pose, VertexConsumer out, TextureAtlasSprite sprite, int light, int color, float x0, float y0, float z0, float x1, float y1, float z1) {
        // 가장 긴 축을 한 블록씩 끊어 무늬가 늘어나지 않게 한다
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        if (dx <= 0 || dy <= 0 || dz <= 0) return;
        if (dx >= dy && dx >= dz) for (float a = x0; a < x1 - 1.0E-3F; a++) piece(pose, out, sprite, light, color, a, y0, z0, Math.min(a + 1, x1), y1, z1);
        else if (dy >= dz) for (float a = y0; a < y1 - 1.0E-3F; a++) piece(pose, out, sprite, light, color, x0, a, z0, x1, Math.min(a + 1, y1), z1);
        else for (float a = z0; a < z1 - 1.0E-3F; a++) piece(pose, out, sprite, light, color, x0, y0, a, x1, y1, Math.min(a + 1, z1));
    }

    private static void piece(PoseStack.Pose p, VertexConsumer o, TextureAtlasSprite s, int l, int color, float x0, float y0, float z0, float x1, float y1, float z1) {
        float dx = Math.min(1, x1 - x0), dy = Math.min(1, y1 - y0), dz = Math.min(1, z1 - z0);
        face(p, o, s, l, color, dx, dy, 0, 0, -1, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        face(p, o, s, l, color, dx, dy, 0, 0, 1, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(p, o, s, l, color, dz, dy, -1, 0, 0, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(p, o, s, l, color, dz, dy, 1, 0, 0, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
        face(p, o, s, l, color, dx, dz, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        face(p, o, s, l, color, dx, dz, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
    }

    private static void face(PoseStack.Pose p, VertexConsumer o, TextureAtlasSprite s, int l, int color, float w, float h, float nx, float ny, float nz, float... c) {
        for (int i = 0; i < 4; i++) {
            o.addVertex(p, c[i * 3], c[i * 3 + 1], c[i * 3 + 2]).setColor(color).setUv(s.getU(i == 0 || i == 3 ? 0 : w), s.getV(i < 2 ? 1 : 1 - h))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(p, nx, ny, nz);
        }
    }

    @Override
    public boolean shouldRenderOffScreen(BerthBlockEntity berth) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 160;
    }

    @Override
    public AABB getRenderBoundingBox(BerthBlockEntity berth) {
        return berth.spot() == null ? new AABB(berth.getBlockPos()) : new AABB(berth.spot()).inflate(40, 48, 40).minmax(new AABB(berth.getBlockPos()));
    }
}
