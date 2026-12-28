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
import org.joml.Quaternionf;
import org.joml.Vector3f;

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
        if (state.is(Content.WINDLASS)) anchor(ship, local, pose, buffers, light);
        pose.translate(local.x, local.y, local.z);
        // 상자류는 아이템 모델이 남쪽을, 나머지는 북쪽을 본다. 배 좌표의 앞은 +x다.
        boolean special = state.getRenderShape() == RenderShape.ENTITYBLOCK_ANIMATED;
        pose.mulPose(Axis.YP.rotationDegrees(90 - block.turn() + (special ? 180 : 0)));
        pose.translate(-0.5, 0, -0.5);
        blocks.renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        pose.popPose();
    }

    /** 감개에서 뱃전을 넘어 내려가는 닻줄과 그 끝의 닻. 올렸을 때는 뱃전 바로 아래에 걸려 있다. */
    private void anchor(Ship ship, Vec3 local, PoseStack pose, MultiBufferSource buffers, int light) {
        HullShape shape = HullShape.known(ship);
        HullShape.Rail rail = shape == null ? null : shape.rail((float) local.x);
        if (rail == null) rail = new HullShape.Rail(Anchor.rail(ship, local.x), (float) local.y);
        int side = Anchor.side(local.z);
        float v = (float) local.x, h = side * (rail.side() + 0.14F), over = Math.max(rail.top(), (float) local.y) + 0.06F;
        float size = ship instanceof GiantShip ? 1.6F : 0.9F;
        float bottom = Anchor.isDown(ship) ? -Anchor.depth(ship) : over - 0.35F - size;
        link(pose, buffers, light, v, (float) local.y + 0.6F, (float) local.z + side * 0.2F, v, over, h);
        link(pose, buffers, light, v, over, h, v, bottom + size * 0.95F, h);
        pose.pushPose();
        pose.translate(v, bottom + size / 2, h);
        pose.scale(size, size, size);
        items.renderStatic(Content.ANCHOR.toStack(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, ship.level(), 0);
        pose.popPose();
    }

    /** 두 점 사이를 사슬 블록으로 잇는다. 마지막 마디는 남은 길이만큼 줄인다. */
    private void link(PoseStack pose, MultiBufferSource buffers, int light, float x0, float y0, float z0, float x1, float y1, float z1) {
        Vector3f way = new Vector3f(x1 - x0, y1 - y0, z1 - z0);
        float length = way.length();
        if (length < 0.01F) return;
        pose.pushPose();
        pose.translate(x0, y0, z0);
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), way.normalize()));
        for (float done = 0; done < length; done++) {
            pose.pushPose();
            pose.translate(-0.5, done, -0.5);
            pose.scale(1, Math.min(1, length - done), 1);
            blocks.renderSingleBlock(Blocks.CHAIN.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(DeckBlock block) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
