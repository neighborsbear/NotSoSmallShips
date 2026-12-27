package com.neighborsbear.shipwright.deck;

import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

/** 선체에 칠한 색. 돛 색은 Small Ships가 따로 다룬다. */
public final class Paint {
    /** Ship.UPGRADES 안의 이름 */
    public static final String TAG = "ShipwrightPaint";

    @Nullable
    public static DyeColor of(Ship ship) {
        return DyeColor.byName(ship.getData(Ship.UPGRADES).getString(TAG), null);
    }

    public static void set(Ship ship, @Nullable DyeColor color) {
        CompoundTag tag = ship.getData(Ship.UPGRADES).copy();
        if (color == null) tag.remove(TAG);
        else tag.putString(TAG, color.getName());
        ship.setData(Ship.UPGRADES, tag);
    }

    private Paint() {
    }
}
