package com.neighborsbear.shipwright.client;

import com.neighborsbear.shipwright.build.BerthBlockEntity;
import com.neighborsbear.shipwright.build.Need;
import com.neighborsbear.shipwright.build.Stage;
import com.neighborsbear.shipwright.build.StagePlan;
import com.neighborsbear.shipwright.net.Payloads;
import com.talhanation.smallships.api.ShipRegistry;
import com.talhanation.smallships.api.ShipType;
import com.talhanation.smallships.world.dockyard.DockyardRecipe;
import com.talhanation.smallships.world.entity.ship.ContainerShip;
import com.talhanation.smallships.world.entity.ship.Ship;
import com.talhanation.smallships.world.entity.ship.abilities.Cannonable;
import com.talhanation.smallships.world.entity.ship.abilities.Seatable;
import com.talhanation.smallships.world.entity.ship.hitbox.ShipPartEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** 건조대 화면. 비어 있으면 배를 고르고, 짓는 중이면 단계와 남은 재료를 보여 준다. */
public class BerthScreen extends Screen {
    private static final int W = 256, H = 206, ROW = 20;

    private final Payloads.OpenBerth data;
    private int ship;
    private Boat.Type wood = Boat.Type.OAK;
    private boolean wasBuilding;
    private boolean confirmCancel;
    private Component stats = Component.empty();

    public BerthScreen(Payloads.OpenBerth data) {
        super(Component.translatable("block.shipwright.berth"));
        this.data = data;
    }

    private BerthBlockEntity berth() {
        return minecraft != null && minecraft.level != null && minecraft.level.getBlockEntity(data.pos()) instanceof BerthBlockEntity b ? b : null;
    }

    @Override
    protected void init() {
        BerthBlockEntity berth = berth();
        wasBuilding = berth != null && berth.isBuilding();
        int x = (width - W) / 2, y = (height - H) / 2;
        if (wasBuilding) {
            addRenderableWidget(Button.builder(Component.translatable(confirmCancel ? "gui.shipwright.cancel_confirm" : "gui.shipwright.cancel"), button -> {
                if (!confirmCancel) {
                    confirmCancel = true;
                    rebuildWidgets();
                    return;
                }
                PacketDistributor.sendToServer(new Payloads.BerthAction(data.pos(), "", 0));
                onClose();
            }).bounds(x + 58, y + H - 26, 140, 20).build());
            return;
        }
        addRenderableWidget(Button.builder(Component.literal("<"), b -> cycleShip(-1)).bounds(x + 8, y + 20, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal(">"), b -> cycleShip(1)).bounds(x + W - 28, y + 20, 20, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.shipwright.wood", new ItemStack(DockyardRecipe.plankItemOf(wood)).getHoverName()), b -> {
            wood = nextWood();
            rebuildWidgets();
        }).bounds(x + 8, y + H - 26, 118, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.shipwright.start"), b -> {
            PacketDistributor.sendToServer(new Payloads.BerthAction(data.pos(), data.ships().get(ship).ship().toString(), wood.ordinal()));
            onClose();
        }).bounds(x + 130, y + H - 26, 118, 20).build());
        updateStats();
    }

    private void cycleShip(int by) {
        ship = Math.floorMod(ship + by, data.ships().size());
        updateStats();
    }

    private Boat.Type nextWood() {
        Boat.Type[] all = Boat.Type.values();
        for (int i = 1; i <= all.length; i++) {
            Boat.Type next = all[(wood.ordinal() + i) % all.length];
            if (DockyardRecipe.isWoodSelectable(next, minecraft.player)) return next;
        }
        return wood;
    }

    private void updateStats() {
        ShipType type = ShipRegistry.get(data.ships().get(ship).ship());
        Ship dummy = type == null ? null : type.summon(minecraft.level, 0, -100, 0);
        if (dummy == null) return;
        float from = 0, to = 0;
        for (ShipPartEntity.Definition part : dummy.getParts()) {
            if (part.mast()) continue;
            from = Math.min(from, part.v() - part.width() / 2);
            to = Math.max(to, part.v() + part.width() / 2);
        }
        stats = Component.translatable("gui.shipwright.stats", Math.round(to - from), dummy instanceof Seatable s ? s.getSeats().size() : 0,
                dummy instanceof ContainerShip c ? c.getContainerSize() : 0, dummy instanceof Cannonable c ? c.getTotalCannonSlots() : 0);
    }

    @Override
    public void tick() {
        BerthBlockEntity berth = berth();
        if (berth == null) onClose();
        else if (berth.isBuilding() != wasBuilding) rebuildWidgets();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderTransparentBackground(g);
        int x = (width - W) / 2, y = (height - H) / 2;
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF5A3D22);
        g.fill(x, y, x + W, y + H, 0xF0241A12);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        int x = (width - W) / 2, y = (height - H) / 2;
        g.drawCenteredString(font, title, width / 2, y + 7, 0xFFE8C98A);
        BerthBlockEntity berth = berth();
        if (berth == null) return;
        boolean building = berth.isBuilding();
        StagePlan plan = building ? berth.plan() : data.ships().get(ship).plan();
        var id = building ? berth.shipId() : data.ships().get(ship).ship();
        Boat.Type kind = building ? berth.wood() : wood;
        g.drawCenteredString(font, Component.translatable("entity." + id.getNamespace() + "." + id.getPath()), width / 2, y + 23, 0xFFFFFFFF);
        g.drawCenteredString(font, building ? status(berth) : stats, width / 2, y + 35, 0xFFB8A58A);

        List<Component> tooltip = null;
        int top = y + 50;
        for (Stage stage : Stage.values()) {
            int s = stage.ordinal(), rowY = top + s * ROW;
            boolean done = building && berth.stageIndex() > s, current = building && berth.stageIndex() == s;
            if (current) g.fill(x + 4, rowY - 1, x + W - 4, rowY + ROW - 2, 0x40E8C98A);
            int color = done ? 0xFF7FBF6A : current || !building ? 0xFFFFFFFF : 0xFF8A7B66;
            g.drawString(font, Component.literal((s + 1) + ". ").append(stage.title()), x + 10, rowY + 5, color);
            if (done) {
                g.drawString(font, Component.translatable("gui.shipwright.done"), x + 96, rowY + 5, color);
                continue;
            }
            int slot = x + 92;
            List<Need> needs = plan.get(stage).needs();
            for (int n = 0; n < needs.size(); n++) {
                ItemStack icon = new ItemStack(needs.get(n).icon(kind));
                g.renderItem(icon, slot, rowY);
                String count = current ? berth.delivered(n) + "/" + needs.get(n).count() : "" + needs.get(n).count();
                g.drawString(font, count, slot + 18, rowY + 5, current && berth.delivered(n) >= needs.get(n).count() ? 0xFF7FBF6A : color);
                if (mouseX >= slot && mouseX < slot + 16 && mouseY >= rowY && mouseY < rowY + 16) tooltip = new ArrayList<>(List.of(icon.getHoverName()));
                slot += 26 + font.width(count);
            }
        }
        if (tooltip != null) g.renderComponentTooltip(font, tooltip, mouseX, mouseY);
    }

    private Component status(BerthBlockEntity berth) {
        if (berth.isLaunching()) return Component.translatable("gui.shipwright.launching");
        if (berth.isFinished()) return Component.translatable("gui.shipwright.ready");
        return Component.translatable("gui.shipwright.working", Stage.byIndex(berth.stageIndex()).title(), (int) (berth.stageProgress() * 100));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
