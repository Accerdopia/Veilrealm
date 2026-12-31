package com.veilrealms.client;

import com.veilrealms.accessory.AccessoryMenu;
import com.veilrealms.magic.Magic;
import com.veilrealms.registry.ModAttributes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Accessories, and the magic stats that all worn gear adds up to. */
class AccessoryScreen extends AbstractContainerScreen<AccessoryMenu> {
    AccessoryScreen(AccessoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        titleLabelX = 84;
        titleLabelY = 8;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Ui.button(Component.translatable("screen.veilrealms.spellbook"), b -> {
            onClose();
            minecraft.setScreen(new SpellbookScreen());
        }, leftPos + 84, topPos + 62, 84));
    }

    @Override
    protected void renderBg(GuiGraphics gui, float partialTick, int mouseX, int mouseY) {
        Ui.panel(gui, leftPos - 5, topPos - 5, imageWidth + 10, imageHeight + 10);
        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x, y = topPos + slot.y;
            if (slot.container instanceof Inventory) { // these lie edge to edge
                gui.fill(x - 1, y - 1, x + 17, y + 17, 0xFF4A3D78);
                gui.fill(x, y, x + 16, y + 16, 0xFF141033);
            } else Ui.slot(gui, x, y, false, false);
        }
        Ui.inset(gui, leftPos + 6, topPos + 6, 53, 74);
        InventoryScreen.renderEntityInInventoryFollowsMouse(gui, leftPos + 8, topPos + 8, leftPos + 57, topPos + 78, 30, 0.0625F, mouseX, mouseY, minecraft.player);
    }

    @Override
    protected void renderLabels(GuiGraphics gui, int mouseX, int mouseY) {
        gui.drawString(font, title, titleLabelX, titleLabelY, Ui.GOLD);
        var player = minecraft.player;
        stat(gui, 0, "mana", String.valueOf((int) Magic.maxMana(player)));
        stat(gui, 1, "regen", String.format("%.1f/s", player.getAttributeValue(ModAttributes.MANA_REGEN)));
        stat(gui, 2, "power", Math.round(player.getAttributeValue(ModAttributes.SPELL_POWER) * 100) + "%");
        stat(gui, 3, "protection", Math.round(player.getAttributeValue(ModAttributes.MAGIC_PROTECTION) * 100) + "%");
    }

    private void stat(GuiGraphics gui, int row, String name, String value) {
        int y = 20 + row * 10;
        gui.drawString(font, Component.translatable("screen.veilrealms.stat." + name), 84, y, 0x9A93BE);
        gui.drawString(font, value, 168 - font.width(value), y, 0xBFD0FF);
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        super.render(gui, mouseX, mouseY, partialTick);
        renderTooltip(gui, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (Keys.ACCESSORIES.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
}
