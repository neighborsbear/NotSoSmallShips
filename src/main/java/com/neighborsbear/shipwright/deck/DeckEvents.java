package com.neighborsbear.shipwright.deck;

import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** 웅크리고 배에 우클릭: 블록이면 갑판에 놓고, 염료면 선체를 칠하고, 도끼면 칠을 벗긴다. */
@EventBusSubscriber(modid = Shipwright.ID)
public final class DeckEvents {
    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteractSpecific event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (ShipPartEntity.resolve(event.getTarget()) instanceof GiantShip giant) giant.touch(event.getTarget().position().add(event.getLocalPos()));
        if (!player.isSecondaryUseActive() || stack.isEmpty() || !(ShipPartEntity.resolve(event.getTarget()) instanceof Ship ship)) return;
        if (ship.isLocked() || ship.isSinking() || ship.isSunken() || ship.isInDockyardWork()) return;
        boolean done = stack.getItem() instanceof DyeItem || stack.getItem() instanceof AxeItem ? paint(player, ship, stack, event)
                : place(player, ship, stack, event.getTarget().position().add(event.getLocalPos()));
        if (!done) return;
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide()));
        event.setCanceled(true);
    }

    private static boolean paint(Player player, Ship ship, ItemStack stack, PlayerInteractEvent event) {
        var now = Paint.of(ship);
        if (stack.getItem() instanceof DyeItem dye) {
            // 이미 그 색이면 염료를 쓰지 않는다. 돛이 대신 물들지도 않게 여기서 끝낸다.
            if (player.level().isClientSide() || now == dye.getDyeColor()) return true;
            Paint.set(ship, dye.getDyeColor());
            stack.consume(1, player);
            player.level().playSound(null, ship, SoundEvents.DYE_USE, SoundSource.NEUTRAL, 2, 0.9F);
            return true;
        }
        if (now == null) return false;
        if (player.level().isClientSide()) return true;
        Paint.set(ship, null);
        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
        player.level().playSound(null, ship, SoundEvents.AXE_SCRAPE, SoundSource.NEUTRAL, 2, 1);
        return true;
    }

    /** @return 갑판에 놓을 수 있는 물건이면 true. 자리가 나빠도 배에 올라타지 않게 여기서 끝낸다. */
    public static boolean place(Player player, Ship ship, ItemStack stack, Vec3 at) {
        BlockState state = DeckKind.stateOf(stack);
        if (state == null) return false;
        if (player.level().isClientSide()) return true;
        Vec3 local = Deck.toLocal(ship, at);
        // 반 블록 칸에 맞춘다
        float v = Math.round(local.x * 2) / 2F, h = Math.round(local.z * 2) / 2F;
        float y = ship instanceof GiantShip giant ? giant.design().grid.floorBelow(v, local.y, h) : Deck.deckAt(ship, v, h);
        Deck deck = Deck.of(ship);
        String problem = deck.pieces.size() >= Deck.limit(ship) ? "deck_full"
                : Float.isNaN(y) || !deck.isFree(ship, v, y, h) ? "deck_blocked"
                : DeckKind.of(state) == DeckKind.WINDLASS && deck.windlass() != null ? "anchor_already" : null;
        if (problem != null) {
            player.displayClientMessage(Component.translatable("message.shipwright." + problem, Deck.limit(ship)), true);
            return true;
        }
        // 앞면이 놓는 사람을 보게, 배를 기준으로 90도 단위로 돌린다
        float turn = Math.round((player.getYRot() - ship.getYRot()) / 90) * 90;
        deck.pieces.add(DeckPiece.place(state, stack, v, y, h, turn));
        stack.consume(1, player);
        player.level().playSound(null, at.x, at.y, at.z, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, 0.9F);
        return true;
    }

    private DeckEvents() {
    }
}
