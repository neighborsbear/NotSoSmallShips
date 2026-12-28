package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.deck.DeckRide;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Shadow;

/** 바닐라 서버의 이동 검사가 갑판에 선 사람을 내쫓거나 되돌리지 않게 한다. 블록에 부딪히는 검사는 그대로 둔다. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
    @Shadow
    public ServerPlayer player;

    /** 높은 갑판에 서 있어도 하늘을 나는 것으로 세지 않는다 */
    @Inject(method = "noBlocksAround", at = @At("HEAD"), cancellable = true)
    private void shipwright$deckIsGround(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof ServerPlayer on && DeckRide.under(on) != null) cir.setReturnValue(false);
    }

    /** 서버의 배는 그 사람이 보는 배보다 앞서 있어서, 배에 부딪힌 것으로 잘못 보고 되돌릴 수 있다 */
    @Redirect(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void shipwright$moveOnDeck(ServerPlayer mover, MoverType type, Vec3 way) {
        if (DeckRide.isCarried(mover) && mover.level().noBlockCollision(mover, mover.getBoundingBox().move(way).deflate(1.0E-4))) mover.setPos(mover.position().add(way));
        else mover.move(type, way);
    }

    @Inject(method = "isPlayerCollidingWithAnythingNew", at = @At("HEAD"), cancellable = true)
    private void shipwright$onlyBlocksStop(LevelReader level, AABB before, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (!DeckRide.isCarried(player)) return;
        AABB after = player.getBoundingBox().move(x - player.getX(), y - player.getY(), z - player.getZ()).deflate(1.0E-4);
        if (level.noBlockCollision(player, after)) cir.setReturnValue(false);
    }
}
