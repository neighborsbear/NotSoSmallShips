package com.neighborsbear.shipwright;

import com.neighborsbear.shipwright.net.Payloads;
import com.neighborsbear.shipwright.ship.GiantShip;
import com.neighborsbear.shipwright.ship.Rowboat;
import com.talhanation.smallships.api.ShipItems;
import com.talhanation.smallships.api.ShipRegistry;
import com.talhanation.smallships.api.ShipType;
import fuzs.forgeconfigapiport.neoforge.api.forge.v4.ForgeConfigRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(Shipwright.ID)
public class Shipwright {
    public static final String ID = "shipwright";
    public static final Logger LOGGER = LoggerFactory.getLogger(ID);

    public Shipwright(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, Config.SERVER);
        ForgeConfigRegistry.INSTANCE.register(ID, ModConfig.Type.COMMON, Config.SHIPS, "shipwright-ships.toml");
        Content.register(bus);
        ShipItems.register(ID, GiantShip.ShipOfTheLine.ID, GiantShip.ShipOfTheLine::summon);
        ShipItems.register(ID, GiantShip.TreasureShip.ID, GiantShip.TreasureShip::summon);
        ShipItems.register(ID, Rowboat.ID, Rowboat::summon);
        bus.addListener(Payloads::register);
        bus.addListener(this::setup);
    }

    private void setup(FMLCommonSetupEvent event) {
        ShipRegistry.register(ShipType.builder(id(Rowboat.ID), Rowboat::summon)
                .buildTime(60 * 20).ingredient(ItemTags.PLANKS, 32).ingredient(Items.STICK, 4).build());
        ShipRegistry.register(ShipType.builder(id(GiantShip.ShipOfTheLine.ID), GiantShip.ShipOfTheLine::summon)
                .buildTime(10 * 60 * 20).ingredient(ItemTags.PLANKS, 640).ingredient(Items.WHITE_WOOL, 160)
                .ingredient(Items.STRING, 96).ingredient(Items.IRON_INGOT, 48).build());
        ShipRegistry.register(ShipType.builder(id(GiantShip.TreasureShip.ID), GiantShip.TreasureShip::summon)
                .buildTime(20 * 60 * 20).ingredient(ItemTags.PLANKS, 1536).ingredient(Items.WHITE_WOOL, 384)
                .ingredient(Items.STRING, 192).ingredient(Items.IRON_INGOT, 128).build());
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
