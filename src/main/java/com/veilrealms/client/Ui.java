package com.veilrealms.client;

import com.veilrealms.Veilrealms;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The look all screens and bars of this mod share. The pictures come from tools/GenTextures.java. */
final class Ui {
    static final int GOLD = 0xFFF2D675, WHITE = 0xFFF4F8FF, GREY = 0xFFA9A2CC;
    private static final ResourceLocation PANEL = Veilrealms.id("panel"), INSET = Veilrealms.id("inset"), BAR = Veilrealms.id("bar");
    private static final ResourceLocation SLOT = Veilrealms.id("slot"), SLOT_ON = Veilrealms.id("slot_on"), SLOT_OVER = Veilrealms.id("slot_over");
    private static final ResourceLocation BUTTON = Veilrealms.id("button"), BUTTON_OVER = Veilrealms.id("button_over"), BUTTON_OFF = Veilrealms.id("button_off");
    static final ResourceLocation FILL = Veilrealms.id("textures/gui/bar_fill.png");

    static void panel(GuiGraphics gui, int x, int y, int w, int h) {
        gui.blitSprite(PANEL, x, y, w, h);
        gui.fillGradient(x + 5, y + 5, x + w - 5, y + h / 2, 0x305F4BB0, 0x00000000); // moonlight from above
    }

    static void inset(GuiGraphics gui, int x, int y, int w, int h) {
        gui.blitSprite(INSET, x, y, w, h);
    }

    /** Around 16 x 16 pixels at x, y. */
    static void slot(GuiGraphics gui, int x, int y, boolean on, boolean over) {
        gui.blitSprite(on ? SLOT_ON : over ? SLOT_OVER : SLOT, x - 2, y - 2, 20, 20);
    }

    /** One line of a list. The chosen one has a golden mark at its start. */
    static void row(GuiGraphics gui, int x, int y, int w, int h, boolean on, boolean over) {
        if (!on && !over) return;
        gui.fill(x, y, x + w, y + h, on ? 0xFF4A3C80 : 0xFF2E2656);
        gui.fillGradient(x, y, x + w, y + h / 2, on ? 0x50B9A4FF : 0x30B9A4FF, 0x00000000);
        if (on) gui.fill(x, y, x + 2, y + h, GOLD);
    }

    /** A headline with a fading line behind it. */
    static void title(GuiGraphics gui, Component text, int x, int y, int until) {
        Font font = Minecraft.getInstance().font;
        gui.drawString(font, text, x, y, GOLD);
        int from = x + font.width(text) + 6;
        if (until - from < 12) return;
        gui.fill(from, y + 3, from + 2, y + 5, GOLD);
        for (int i = from + 4; i < until; i += 2) gui.fill(i, y + 4, i + 2, y + 5, (int) (200 * (1 - (i - from) / (float) (until - from))) << 24 | 0xF2D675);
    }

    /** The frame of a slim bar, 9 high, and what is in it. */
    static void bar(GuiGraphics gui, int x, int y, int w, float part, int color) {
        gui.blitSprite(BAR, x, y, w, 9);
        fill(gui, x + 2, y + 2, Math.round((w - 4) * Mth.clamp(part, 0, 1)), 5, color);
    }

    /** Light that flows slowly to the right. */
    static void fill(GuiGraphics gui, int x, int y, int w, int h, int color) {
        if (w <= 0) return;
        gui.setColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1);
        gui.blit(FILL, x, y, w, h, 256 - Util.getMillis() / 40F % 256, 0, w, 6, 256, 6);
        gui.setColor(1, 1, 1, 1);
        gui.fill(x + w - 1, y, x + w, y + h, 0xB0FFFFFF); // its bright end
    }

    static int blend(int a, int b, float part) {
        int c = 0;
        for (int shift = 0; shift < 24; shift += 8) c |= Math.round(Mth.lerp(part, a >> shift & 255, b >> shift & 255)) << shift;
        return c;
    }

    static Button button(Component text, Button.OnPress press, int x, int y, int w) {
        return new Look(text, press, x, y, w);
    }

    /** All buttons are 16 high. */
    private static class Look extends Button {
        Look(Component text, OnPress press, int x, int y, int w) {
            super(x, y, w, 16, text, press, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
            gui.blitSprite(!active ? BUTTON_OFF : isHoveredOrFocused() ? BUTTON_OVER : BUTTON, getX(), getY(), getWidth(), getHeight());
            renderScrollingString(gui, Minecraft.getInstance().font, 6, !active ? 0xFF7C7698 : isHoveredOrFocused() ? 0xFFFFF3C4 : 0xFFF4F8FF);
        }
    }

    private Ui() {}
}