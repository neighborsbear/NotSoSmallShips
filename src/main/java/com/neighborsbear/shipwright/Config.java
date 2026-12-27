package com.neighborsbear.shipwright;

import com.talhanation.smallships.config.SmallShipsConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec;

/** 서버 설정. 접속한 클라이언트에는 NeoForge가 같은 값을 보내 준다. */
public final class Config {
    public static final ModConfigSpec SERVER;
    public static final ModConfigSpec.BooleanValue DISABLE_INSTANT_BUILD;
    public static final ModConfigSpec.DoubleValue WORK_MULTIPLIER;
    public static final ModConfigSpec.IntValue MALLET_COOLDOWN;
    public static final ModConfigSpec.BooleanValue DRAKKAR_RESPECTS_PROTECTION;

    /** 배 능력치는 Small Ships 방식으로 정의해야 서버 값이 클라이언트에 전달된다. */
    public static final ForgeConfigSpec SHIPS;
    public static final SmallShipsConfig.ShipAttributes LINE_ATTRIBUTES;
    public static final SmallShipsConfig.ShipAttributes TREASURE_ATTRIBUTES;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        DISABLE_INSTANT_BUILD = b.comment("Small Ships dockyards no longer build finished ships. Ships are built step by step at the shipwright's berth. Dockyards still repair and upgrade.")
                .define("disableInstantDockyardBuild", true);
        WORK_MULTIPLIER = b.comment("Multiplier for the number of mallet swings a ship takes.").defineInRange("workMultiplier", 1.0D, 0.05D, 20.0D);
        MALLET_COOLDOWN = b.comment("Ticks between two mallet swings of one player.").defineInRange("malletCooldown", 8, 0, 100);
        DRAKKAR_RESPECTS_PROTECTION = b.comment("Ships that break ice on their own (Drakkar) also stop at ice they may not break.").define("nativeIceBreakersRespectProtection", true);
        SERVER = b.build();

        ForgeConfigSpec.Builder s = new ForgeConfigSpec.Builder();
        s.push("Ships");
        LINE_ATTRIBUTES = SmallShipsConfig.defineAttributes(s, "shipwrightShipOfTheLine", 1400.0D, 28.0D, 0.1D, 3.0D, 0.008D, 0.40D);
        TREASURE_ATTRIBUTES = SmallShipsConfig.defineAttributes(s, "shipwrightTreasureShip", 2200.0D, 24.0D, 0.1D, 2.0D, 0.006D, 0.25D);
        s.pop();
        SHIPS = s.build();
    }

    private Config() {
    }
}
