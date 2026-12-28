package com.neighborsbear.shipwright.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.neighborsbear.shipwright.build.Woods;
import com.neighborsbear.shipwright.client.HullShape;
import com.neighborsbear.shipwright.client.ShipTextures;
import com.neighborsbear.shipwright.client.WheelRenderer;
import com.neighborsbear.shipwright.deck.Paint;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.neighborsbear.shipwright.ship.Rowboat;
import com.talhanation.smallships.client.model.ShipModel;
import com.talhanation.smallships.client.renderer.entity.ShipRenderer;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ShipRenderer.class, remap = false)
public abstract class ShipRendererMixin {
    /** 모드 나무로 지었거나 칠한 배는 그 색으로 만든 텍스처를 쓴다 */
    @Redirect(method = "render(Lcom/talhanation/smallships/world/entity/ship/Ship;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/talhanation/smallships/client/model/ShipModel;renderType(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"))
    private RenderType shipwright$wood(ShipModel<?> model, ResourceLocation original, Ship ship, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        shipwright$bow(model, ship, pose, buffers, light, partial);
        Item planks = Woods.customOf(ship);
        DyeColor paint = Paint.of(ship);
        return model.renderType(paint != null ? ShipTextures.painted(paint, original) : planks == null ? original : ShipTextures.get(planks, original));
    }

    /** 모델의 좌표계는 배 좌표를 돌리고 1.3배로 뒤집은 것이다. 모양을 잴 때는 그대로, 그릴 때는 거꾸로 따라간다. */
    @Unique
    private static void shipwright$bow(ShipModel<?> model, Ship ship, PoseStack pose, MultiBufferSource buffers, int light, float partial) {
        if (ship instanceof GiantShip || ship instanceof Rowboat) return;
        float height = ship.getRenderPoseHeight();
        HullShape shape = HullShape.get(ship, (stack, out) -> {
            stack.mulPose(Axis.YP.rotationDegrees(-90));
            stack.translate(0, height, 0);
            stack.scale(-1.3F, -1.3F, 1.3F);
            stack.mulPose(Axis.YP.rotationDegrees(270));
            model.renderToBuffer(stack, out, light, OverlayTexture.NO_OVERLAY, -1);
        });
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-270));
        pose.scale(-1 / 1.3F, -1 / 1.3F, 1 / 1.3F);
        pose.translate(0, -height, 0);
        pose.mulPose(Axis.YP.rotationDegrees(90));
        shape.renderBow(ship, pose.last(), buffers, light);
        WheelRenderer.render(ship, pose, buffers, light, partial);
        pose.popPose();
    }
}
