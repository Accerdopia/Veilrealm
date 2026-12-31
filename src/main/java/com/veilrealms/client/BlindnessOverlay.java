package com.veilrealms.client;

import com.veilrealms.registry.ModEffects;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBakery;

/** Fire over the eyes while Endless Blindness lasts. Sits below the hotbar and hearts, so those stay readable. */
final class BlindnessOverlay {
    private static final int COLUMNS = 5;

    static void render(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.hasEffect(ModEffects.ENDLESS_BLINDNESS)) return;
        int w = gui.guiWidth(), h = gui.guiHeight();
        gui.fillGradient(0, 0, w, h, 0x90200402, 0xC0601004);
        TextureAtlasSprite fire = ModelBakery.FIRE_1.sprite();
        int size = w / COLUMNS + 1, top = h - h * 3 / 4;
        for (int i = 0; i < COLUMNS; i++) gui.blit(i * size, top + (i % 2) * h / 12, 0, size, h - top, fire);
    }

    private BlindnessOverlay() {}
}