package com.neighborsbear.shipwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.neighborsbear.shipwright.build.Woods;
import com.neighborsbear.shipwright.ship.Helm;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.seat.ShipSeat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.WeakHashMap;

/** 타륜을 그린다. 배가 도는 만큼 돌아가서, 모는 사람의 손도 따라 움직인다. */
public final class WheelRenderer {
    private static final class Turn {
        float yaw = Float.NaN, now, before;
    }

    private static final Map<Ship, Turn> TURNS = new WeakHashMap<>();

    /** 매 틱: 배가 돈 만큼 타륜이 기울고, 곧게 가면 되돌아온다 */
    static void tick(Ship ship) {
        Turn turn = TURNS.computeIfAbsent(ship, s -> new Turn());
        float moved = Float.isNaN(turn.yaw) ? 0 : Mth.wrapDegrees(ship.getYRot() - turn.yaw);
        turn.yaw = ship.getYRot();
        turn.before = turn.now;
        turn.now += (Mth.clamp(moved * 110, -270, 270) - turn.now) * 0.12F;
    }

    /** 타륜이 돌아간 각도 */
    public static float angle(Ship ship, float partial) {
        Turn turn = TURNS.get(ship);
        return turn == null ? 0 : Mth.lerp(partial, turn.before, turn.now);
    }

    /** 배 좌표(x = 앞, y, z = 옆)로 맞춘 자세에서 부른다 */
    public static void render(Ship ship, PoseStack pose, MultiBufferSource buffers, int light, float partial) {
        ShipSeat seat = Helm.seat(ship);
        if (seat == null) return;
        HullMesh.Skin skin = Skins.of(Woods.of(ship), "white");
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(Skins.ATLAS));
        Vec3 foot = Helm.foot(ship, seat);
        pose.pushPose();
        pose.translate(foot.x, foot.y, foot.z);
        // 받침: 바닥판, 두 기둥, 축을 받치는 통
        PoseStack.Pose at = pose.last();
        BerthRenderer.box(at, out, skin.dark(), light, 0.05F, 0, -0.3F, 0.45F, 0.08F, 0.3F);
        BerthRenderer.box(at, out, skin.log(), light, 0.15F, 0.08F, -0.14F, 0.38F, Helm.HUB + 0.12F, 0.14F);
        BerthRenderer.box(at, out, skin.dark(), light, 0.12F, Helm.HUB + 0.12F, -0.17F, 0.41F, Helm.HUB + 0.18F, 0.17F);
        BerthRenderer.box(at, out, skin.dark(), light, -0.1F, Helm.HUB - 0.09F, -0.09F, 0.16F, Helm.HUB + 0.09F, 0.09F);
        pose.translate(0, Helm.HUB, 0);
        pose.mulPose(Axis.XP.rotationDegrees(angle(ship, partial)));
        for (int i = 0; i < 8; i++) {
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(45 * i));
            BerthRenderer.box(pose.last(), out, skin.stripped(), light, -0.03F, 0.05F, -0.03F, 0.03F, Helm.RADIUS, 0.03F);
            pose.mulPose(Axis.XP.rotationDegrees(22.5F));
            BerthRenderer.box(pose.last(), out, skin.dark(), light, -0.05F, 0.42F, -0.215F, 0.05F, 0.51F, 0.215F);
            pose.popPose();
        }
        pose.popPose();
    }

    private WheelRenderer() {
    }
}
