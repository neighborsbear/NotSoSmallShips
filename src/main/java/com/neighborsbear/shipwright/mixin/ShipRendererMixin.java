package com.neighborsbear.shipwright.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.neighborsbear.shipwright.build.Woods;
import com.neighborsbear.shipwright.client.ShipTextures;
import com.neighborsbear.shipwright.deck.Paint;
import com.talhanation.smallships.client.model.ShipModel;
import com.talhanation.smallships.client.renderer.entity.ShipRenderer;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ShipRenderer.class, remap = false)
public abstract class ShipRendererMixin {
    /** 모드 나무로 지었거나 칠한 배는 그 색으로 만든 텍스처를 쓴다 */
    @Redirect(method = "render(Lcom/talhanation/smallships/world/entity/ship/Ship;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lcom/talhanation/smallships/client/model/ShipModel;renderType(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"))
    private RenderType shipwright$wood(ShipModel<?> model, ResourceLocation original, Ship ship, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Item planks = Woods.customOf(ship);
        DyeColor paint = Paint.of(ship);
        return model.renderType(paint != null ? ShipTextures.painted(paint, original) : planks == null ? original : ShipTextures.get(planks, original));
    }
}
