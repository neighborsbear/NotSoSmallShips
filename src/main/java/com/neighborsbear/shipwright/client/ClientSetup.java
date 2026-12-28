package com.neighborsbear.shipwright.client;

import com.neighborsbear.shipwright.Content;
import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.net.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid = Shipwright.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        Payloads.receiveSpots = DeckRiders::receive;
        Payloads.placeRiders = DeckRiders::place;
        Payloads.openScreen = payload -> Minecraft.getInstance().setScreen(new BerthScreen(payload));
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Content.SHIP_OF_THE_LINE.get(), GiantShipRenderer::new);
        event.registerEntityRenderer(Content.TREASURE_SHIP.get(), GiantShipRenderer::new);
        event.registerEntityRenderer(Content.ROWBOAT.get(), RowboatRenderer::new);
        event.registerEntityRenderer(Content.DECK_BLOCK.get(), DeckBlockRenderer::new);
        event.registerEntityRenderer(Content.BUILD_SITE.get(), NoopRenderer::new);
        event.registerBlockEntityRenderer(Content.BERTH_ENTITY.get(), BerthRenderer::new);
    }

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            ShipTextures.clear();
            HullShape.clear();
        });
    }

    private ClientSetup() {
    }
}
