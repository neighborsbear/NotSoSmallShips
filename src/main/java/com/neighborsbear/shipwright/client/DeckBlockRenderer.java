package com.neighborsbear.shipwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.deck.Anchor;
import com.neighborsbear.shipwright.deck.DeckBlock;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

/** 갑판에 놓인 것을 배의 움직임과 기울기에 맞춰 그린다. */
public class DeckBlockRenderer extends EntityRenderer<DeckBlock> {
    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    public DeckBlockRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        items = context.getItemRenderer();
    }

    @Override
    public void render(DeckBlock block, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        Ship ship = block.ship();
        if (ship == null) return;
        BlockState state = block.state();
        Vec3 local = block.local(), base = ship.getPosition(partial).subtract(block.getPosition(partial));
        pose.pushPose();
        // 배의 자리로 가서 배와 똑같이 돌린 다음 갑판 위의 자리로 간다
        pose.translate(base.x, base.y, base.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(partial, ship.yRotO, ship.getYRot())));
        if (ship.isSinking() || ship.isSunken()) {
            float progress = ship.getSinkingProgress(partial);
            var animation = ship.getSinkingAnimation();
            pose.mulPose(Axis.YP.rotationDegrees(animation.getYaw(progress)));
            pose.mulPose(Axis.XP.rotationDegrees(animation.getPitch(progress)));
            pose.mulPose(Axis.ZN.rotationDegrees(animation.getRoll(progress)));
        } else pose.mulPose(Axis.ZN.rotationDegrees(ship.getWaveAngle(partial) * (ship instanceof GiantShip ? 0.3F : 1)));
        pose.mulPose(Axis.YP.rotationDegrees(90));
        if (state.is(Content.WINDLASS) && Anchor.isDown(ship)) chain(ship, (float) local.y, pose, buffers, light);
        pose.translate(local.x, local.y, local.z);
        // 상자류는 아이템 모델이 남쪽을, 나머지는 북쪽을 본다. 배 좌표의 앞은 +x다.
        boolean special = state.getRenderShape() == RenderShape.ENTITYBLOCK_ANIMATED;
        pose.mulPose(Axis.YP.rotationDegrees(90 - block.turn() + (special ? 180 : 0)));
        pose.translate(-0.5, 0, -0.5);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        pose.popPose();
    }

    private void chain(Ship ship, float deck, PoseStack pose, MultiBufferSource buffers, int light) {
        float depth = Anchor.depth(ship);
        BlockState link = Blocks.CHAIN.defaultBlockState();
        pose.pushPose();
        pose.translate(Anchor.bow(ship) + 0.3, 0, 0);
        for (float y = deck - 0.5F; y > -depth; y--) {
            float size = Math.min(1, y + depth);
            pose.pushPose();
            pose.translate(-0.5, y - size, -0.5);
            pose.scale(1, size, 1);
            blocks.renderSingleBlock(link, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
        pose.translate(0, -depth + 0.7, 0);
        pose.scale(1.6F, 1.6F, 1.6F);
        items.renderStatic(Content.ANCHOR.toStack(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, ship.level(), 0);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(DeckBlock block) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
