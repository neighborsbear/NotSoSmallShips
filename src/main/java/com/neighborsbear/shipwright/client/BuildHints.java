package com.neighborsbear.shipwright.client;

import com.neighborsbear.shipwright.Shipwright;
import com.neighborsbear.shipwright.build.BerthBlockEntity;
import com.neighborsbear.shipwright.build.BuildSite;
import com.neighborsbear.shipwright.build.Need;
import com.neighborsbear.shipwright.build.Stage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.List;

/** 짓는 자리를 바라보면 조준점 아래에 그 자리에 필요한 재료를 보여 준다. */
@EventBusSubscriber(modid = Shipwright.ID, value = Dist.CLIENT)
public final class BuildHints {
    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null) return;
        if (!(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof BuildSite site)) return;
        BerthBlockEntity berth = site.berth();
        if (berth == null || !site.isOpen()) return;
        GuiGraphics g = event.getGuiGraphics();
        Stage stage = Stage.byIndex(berth.stageIndex());
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2 + 12;
        Component title = stage.title();
        g.drawCenteredString(mc.font, title, x, y, 0xFFE8C98A);
        List<Need> needs = berth.plan().get(stage).needs();
        int width = 0;
        for (int i = 0; i < needs.size(); i++) if (berth.siteNeed(site.index(), i) > 0) width += 26 + mc.font.width(text(berth, site, i));
        int slot = x - width / 2;
        for (int i = 0; i < needs.size(); i++) {
            if (berth.siteNeed(site.index(), i) <= 0) continue;
            String text = text(berth, site, i);
            g.renderItem(new ItemStack(needs.get(i).icon(berth.wood())), slot, y + 10);
            boolean full = berth.siteFilled(site.index(), i) >= berth.siteNeed(site.index(), i);
            g.drawString(mc.font, text, slot + 18, y + 15, full ? 0xFF7FBF6A : 0xFFFFFFFF);
            slot += 26 + mc.font.width(text);
        }
    }

    private static String text(BerthBlockEntity berth, BuildSite site, int need) {
        return berth.siteFilled(site.index(), need) + "/" + berth.siteNeed(site.index(), need);
    }

    private BuildHints() {
    }
}
