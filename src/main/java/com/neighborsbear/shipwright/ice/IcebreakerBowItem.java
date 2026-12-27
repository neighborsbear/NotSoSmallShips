package com.neighborsbear.shipwright.ice;

import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** 쇄빙 선수. 멈춰 있는 배에 우클릭하면 달린다. 이미 달린 것이 있으면 바꿔 끼우고 돌려준다. */
public class IcebreakerBowItem extends Item {
    private final int tier;

    public IcebreakerBowItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }

    /** @return 배에 쓴 것이면 결과, 아니면 null */
    public InteractionResult useOn(Entity target, Player player, ItemStack stack) {
        if (!(ShipPartEntity.resolve(target) instanceof Ship ship) || ship.isSinking() || ship.isSunken()) return null;
        if (player.level().isClientSide()) return InteractionResult.SUCCESS;
        int now = IceBreaking.tierOf(ship);
        if (now == tier) {
            player.displayClientMessage(Component.translatable("message.shipwright.bow_already"), true);
            return InteractionResult.CONSUME;
        }
        if (Math.abs(ship.getSpeed()) > 0.01F) {
            player.displayClientMessage(Component.translatable("message.shipwright.bow_moving"), true);
            return InteractionResult.CONSUME;
        }
        ItemStack old = IceBreaking.stackOf(now);
        IceBreaking.install(ship, tier);
        stack.consume(1, player);
        if (!old.isEmpty() && !player.hasInfiniteMaterials()) player.getInventory().placeItemBackInInventory(old);
        ship.playSound(SoundEvents.ANVIL_USE, 1, 0.8F);
        player.displayClientMessage(Component.translatable("message.shipwright.bow_installed", getDescription()), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }
}
