package com.veilrealms.client;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.TheVoid;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** The warning sign while a hit of Void kills: red edges, the sign, and the seconds left. */
final class ForceWarning {
    static final ResourceLocation SIGN = Veilrealms.id("textures/entity/void_warning.png");
    private static final double RANGE = 48;

    static void render(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator() || !mc.player.isAlive()) return;
        int sign = 0;
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof TheVoid lord && lord.isAlive() && lord.forceSign() != 0 && lord.distanceTo(mc.player) < RANGE) sign = lord.forceSign();
        if (sign == 0) return;

        int w = gui.guiWidth(), h = gui.guiHeight(), edge = h / 5;
        float beat = 0.5F + 0.5F * Mth.sin((mc.level.getGameTime() % 1000 + delta.getGameTimeDeltaPartialTick(false)) * (sign < 0 ? 0.8F : 0.4F));
        int red = (int) (70 + 90 * beat) << 24 | 0xD00018, clear = 0x00D00018;
        gui.fillGradient(0, 0, w, edge, red, clear);
        gui.fillGradient(0, h - edge, w, h, clear, red);

        float size = 1 + 0.12F * beat;
        gui.pose().pushPose();
        gui.pose().translate(w / 2F, 48, 0);
        gui.pose().scale(size, size, 1);
        gui.blit(SIGN, -16, -16, 0, 0, 32, 32, 32, 32);
        gui.pose().popPose();
        gui.pose().pushPose();
        gui.pose().translate(w / 2F, 68, 0);
        gui.pose().scale(2, 2, 1);
        gui.drawCenteredString(mc.font, Component.translatable("message.veilrealms." + (sign < 0 ? "force_coming" : "force_active")), 0, 0, sign < 0 ? 0xFFFFD42A : 0xFFFF4040);
        gui.pose().popPose();
        if (sign > 0) gui.drawCenteredString(mc.font, Component.translatable("message.veilrealms.force_run", sign), w / 2, 88, 0xFFFFFFFF);
    }

    private ForceWarning() {}
}