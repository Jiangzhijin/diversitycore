package net.aquiferic.diversitycore.client.screen;

import net.aquiferic.diversitycore.content.menu.MachineMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int ENERGY_X = 10;
    private static final int ENERGY_Y = 18;
    private static final int ENERGY_WIDTH = GuiSprites.EMPTY_BAR_VERTICAL.region().width();
    private static final int ENERGY_HEIGHT = 54;
    private static final int ENERGY_BORDER = 1;
    private static final int BURN_X = 81;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        GuiDrawing.drawNineSlice(graphics, GuiSprites.PANEL, x, y, imageWidth, imageHeight);
        for (int i = 0; i < menu.machineSlots(); i++) {
            var slot = menu.getSlot(i);
            GuiDrawing.drawRegion(graphics, GuiSprites.SLOT, x + slot.x - 1, y + slot.y - 1);
        }
        var firstInventorySlot = menu.getSlot(menu.machineSlots());
        GuiDrawing.drawRegion(graphics, GuiSprites.PLAYER_INVENTORY,
            x + firstInventorySlot.x - 1, y + firstInventorySlot.y - 1);

        if (showsEnergy()) drawEnergyBar(graphics, x + ENERGY_X, y - 1 + ENERGY_Y);
        drawGauge(graphics, GuiSprites.BURN_EMPTY, GuiSprites.BURN_FILLED, x + BURN_X, y + burnY(), menu.progress() / 1000.0);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);
        if (showsEnergy() && isHovering(ENERGY_X, ENERGY_Y, ENERGY_WIDTH, ENERGY_HEIGHT, mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(font, Component.translatable("jade.diversitycore.energy",
                menu.storedEnergy(), menu.energyCapacity()), mouseX, mouseY);
        }
        int burnTicks = menu.remainingBurnTicks();
        var flame = GuiSprites.BURN_EMPTY;
        if (burnTicks >= 0 && isHovering(BURN_X, burnY(), flame.width(), flame.height(), mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(font, Component.translatable("gui.diversitycore.remaining_burn_time",
                burnTicks), mouseX, mouseY);
        }
    }

    private int burnY() { return menu.machineSlots() == 2 ? 34 : 64; }

    private boolean showsEnergy() {
        return menu.energyEnabled() || menu.energyCapacity() > 0;
    }

    private void drawEnergyBar(GuiGraphicsExtractor graphics, int x, int y) {
        GuiDrawing.drawVerticalBar(graphics, GuiSprites.EMPTY_BAR_VERTICAL, x, y, ENERGY_HEIGHT);
        long capacity = menu.energyCapacity();
        double fraction = capacity == 0 ? 0 : Math.clamp((double) menu.storedEnergy() / capacity, 0, 1);
        int filled = (int) Math.ceil(fraction * (ENERGY_HEIGHT - 2 * ENERGY_BORDER));
        if (filled > 0) {
            int interiorBottom = y + ENERGY_HEIGHT - ENERGY_BORDER;
            graphics.enableScissor(x, interiorBottom - filled, x + ENERGY_WIDTH, interiorBottom);
            GuiDrawing.drawVerticalBar(graphics, GuiSprites.ENERGY_BAR_VERTICAL, x, y, ENERGY_HEIGHT);
            graphics.disableScissor();
        }
    }

    private static void drawGauge(GuiGraphicsExtractor graphics, GuiSprites.Region empty, GuiSprites.Region fill,
            int x, int y, double fraction) {
        GuiDrawing.drawRegion(graphics, empty, x, y);
        int height = (int) Math.ceil(Math.clamp(fraction, 0, 1) * fill.height());
        if (height > 0) {
            int top = fill.height() - height;
            GuiDrawing.drawRegion(graphics, new GuiSprites.Region(fill.x(), fill.y() + top, fill.width(), height), x, y + top);
        }
    }
}
