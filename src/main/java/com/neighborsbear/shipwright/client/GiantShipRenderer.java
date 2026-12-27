package com.neighborsbear.shipwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.neighborsbear.shipwright.build.Woods;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.talhanation.smallships.client.model.ShipModel;
import com.talhanation.smallships.client.renderer.entity.ShipRenderer;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.sail.SailDamage;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;

import java.util.List;
import java.util.Map;

/** 선체는 직접 그리고, 포와 이름표처럼 Small Ships가 그리는 것은 빈 모델을 넘겨 그대로 맡긴다. */
public class GiantShipRenderer<T extends GiantShip> extends ShipRenderer<T> {
    public GiantShipRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0;
    }

    @Override
    protected ShipModel<T> createBoatModel(EntityRendererProvider.Context context, Boat.Type type) {
        return new EmptyModel<>();
    }

    @Override
    public void render(T ship, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        pose.pushPose();
        if (ship.isSinking() || ship.isSunken()) {
            float progress = ship.getSinkingProgress(partial);
            var animation = ship.getSinkingAnimation();
            pose.mulPose(Axis.YP.rotationDegrees(animation.getYaw(progress)));
            pose.mulPose(Axis.XP.rotationDegrees(animation.getPitch(progress)));
            pose.mulPose(Axis.ZN.rotationDegrees(animation.getRoll(progress)));
        } else {
            // 큰 배는 파도에 덜 흔들린다
            float wave = ship.getWaveAngle(partial) * 0.3F;
            if (!Mth.equal(wave, 0)) pose.mulPose(Axis.ZN.rotationDegrees(wave));
        }
        // 설계도 좌표(v = 앞, h = 옆)로 돌린다. 충돌 상자와 같은 각도다.
        pose.mulPose(Axis.YP.rotationDegrees(90));
        SailDamage.State sails = SailDamage.getState(ship);
        int state = sails == SailDamage.State.DESTROYED ? -1 : ship.getSailState();
        Meshes.get(ship.design()).renderFinished(pose.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(Skins.ATLAS)),
                Skins.of(Woods.of(ship), ship.getData(Ship.SAIL_COLOR)), light, state, sails == SailDamage.State.TORN);
        pose.popPose();

        pose.translate(0, ship.getRenderPoseHeight(), 0);
        // 여기서 pushPose 한 것은 ShipRenderer.render가 되돌린다
        super.render(ship, yaw, partial, pose, buffers, light);
    }

    private static final class EmptyModel<T extends Ship> extends ShipModel<T> {
        private final ModelPart root = new ModelPart(List.of(), Map.of());

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(T entity, float a, float b, float c, float d, float e) {
        }
    }
}
