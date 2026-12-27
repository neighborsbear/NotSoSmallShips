package com.neighborsbear.shipwright.mixin;

import com.neighborsbear.shipwright.build.Woods;
import com.neighborsbear.shipwright.ice.IceBreaking;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.item.ShipItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = Ship.class, remap = false)
public abstract class ShipMixin extends Boat {
    private ShipMixin(EntityType<? extends Boat> type, Level level) {
        super(type, level);
    }

    @Inject(method = "canBreakThrough", at = @At("HEAD"), cancellable = true)
    private void shipwright$ice(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        Boolean pass = IceBreaking.canPass((Ship) (Object) this, state);
        if (pass != null) cir.setReturnValue(pass);
    }

    /** Small Ships가 얼음을 물로 바꾸기 전에 먼저 처리한다. 남는 것은 연잎뿐이다. */
    @Inject(method = "tickBreakThrough", at = @At("HEAD"))
    private void shipwright$breakIce(CallbackInfo ci) {
        IceBreaking.tick((Ship) (Object) this);
    }

    /** 배가 아이템으로 떨어질 때 모드 나무를 함께 적는다. 다시 놓으면 같은 나무의 배가 된다. */
    @Override
    public ItemEntity spawnAtLocation(ItemStack stack, float offset) {
        Item planks = stack.getItem() instanceof ShipItem ? Woods.customOf((Ship) (Object) this) : null;
        if (planks != null) {
            CompoundTag upgrades = new CompoundTag();
            upgrades.putString(Woods.TAG, Woods.id(planks).toString());
            CompoundTag tag = new CompoundTag();
            tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(getType()).toString());
            tag.put("Upgrades", upgrades);
            stack.set(DataComponents.ENTITY_DATA, CustomData.of(tag));
            stack.set(DataComponents.ITEM_NAME, getType().getDescription());
            stack.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.shipwright.made_of", planks.getDescription()))));
        }
        return super.spawnAtLocation(stack, offset);
    }
}
