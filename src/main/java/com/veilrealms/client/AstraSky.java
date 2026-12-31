package com.veilrealms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.astra.Astra;
import com.veilrealms.entity.astra.Skill;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The space that Astra puts around the arena, the moment without colours, and what of her fight is on the screen. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class AstraSky {
    private static final ResourceLocation ZERO = Veilrealms.id("shaders/post/absolute_zero.json");
    /** The space is a little wider than the arena, and higher than wide. */
    private static final float WIDE = 28, HIGH = 40, MOST = 46;
    private static final int CHANGES = 24, STOPS = 20, ENDS = 150;

    private static Astra astra;
    private static Astra.Scene scene = Astra.Scene.NONE, before = Astra.Scene.NONE;
    private static int since;
    private static boolean colourless;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (astra != null && (astra.isRemoved() || astra.level() != mc.level)) astra = null;
        if (mc.level == null) {
            scene = before = Astra.Scene.NONE;
            return;
        }
        if (astra == null) for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Astra a) astra = a;
        Astra.Scene now = astra == null || astra.isDeadOrDying() ? Astra.Scene.NONE : astra.scene();
        since++;
        if (now != scene) {
            before = scene;
            scene = now;
            since = 0;
        }
        boolean stopped = astra != null && astra.greatSkill() == Skill.ABSOLUTE_ZERO && astra.sinceGreat(0) >= STOPS && astra.sinceGreat(0) < ENDS && isNear(mc);
        if (stopped && mc.gameRenderer.currentEffect() == null) {
            mc.gameRenderer.loadEffect(ZERO);
            colourless = true;
        } else if (!stopped && colourless) {
            colourless = false;
            var effect = mc.gameRenderer.currentEffect();
            if (effect != null && effect.getName().equals(ZERO.toString())) mc.gameRenderer.shutdownEffect();
        }
    }

    private static boolean isNear(Minecraft mc) {
        LocalPlayer player = mc.player;
        return player != null && astra != null && player.position().distanceTo(Vec3.atBottomCenterOf(astra.space())) < 70;
    }

    /** After the ground, before everything that lives: it hides the world outside. */
    @SubscribeEvent
    static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS || astra == null) return;
        float t = Mth.clamp((since + event.getPartialTick().getGameTimeDeltaPartialTick(false)) / CHANGES, 0, 1);
        if (scene == Astra.Scene.NONE && (before == Astra.Scene.NONE || t >= 1)) return;
        Vec3 middle = Vec3.atBottomCenterOf(astra.space()), eye = event.getCamera().getPosition();
        // big enough for every camera that looks over a shoulder at its edge
        double out = Math.hypot(eye.x - middle.x, eye.z - middle.z), high = (eye.y - middle.y) / HIGH;
        float wide = (float) Math.max(WIDE, (out + 1) / Math.sqrt(Math.max(0.05, 1 - high * high)));
        if (wide > MOST || Math.abs(high) > 0.97) return;
        var stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        MultiBufferSource.BufferSource buffer = Minecraft.getInstance().renderBuffers().bufferSource();
        if (before != Astra.Scene.NONE && t < 1) Arcane.sky(event.getPoseStack(), buffer, eye, middle, wide, HIGH, before.ordinal(), scene == Astra.Scene.NONE ? 1 - t : 1);
        if (scene != Astra.Scene.NONE) Arcane.sky(event.getPoseStack(), buffer, eye, middle, wide, HIGH, scene.ordinal(), t);
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    // ---------------------------------------------------------------- on the screen
    static void overlay(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (astra == null || mc.options.hideGui || !isNear(mc)) return;
        float partial = delta.getGameTimeDeltaPartialTick(false), flash = astra.sinceFlash(partial);
        int w = gui.guiWidth(), h = gui.guiHeight();
        Skill great = astra.greatSkill();
        float time = astra.sinceGreat(partial);
        boolean last = great == Skill.OMNIVERSAL_COLLAPSE || great == Skill.ABSOLUTE_ZERO;
        if (last) { // like a film
            int bar = Math.round(h * 0.09F * Arcane.ease(time / 20));
            gui.fill(0, 0, w, bar, 0xFF000000);
            gui.fill(0, h - bar, w, h, 0xFF000000);
        }
        if (!astra.isDeadOrDying()) gauge(gui, mc, w, h);
        if (great != null && time < 70) title(gui, mc, great, time, last, w);
        if (flash >= 0 && flash < 16) {
            float part = 1 - flash / 16;
            gui.fill(0, 0, w, h, (int) (235 * part * part) << 24 | 0xFFFFFF);
        }
    }

    private static void title(GuiGraphics gui, Minecraft mc, Skill great, float time, boolean last, int w) {
        float shown = Mth.clamp(Math.min(time / 8, (70 - time) / 14), 0, 1);
        int alpha = (int) (255 * shown);
        if (alpha < 8) return;
        float size = (last ? 2.6F : 1.9F) * (1.12F - 0.12F * Arcane.ease(time / 14));
        int color = great == Skill.ABSOLUTE_ZERO ? 0xFFE9B0 : last ? 0xE0B8FF : 0xF4ECFF;
        ExileClient.big(gui, mc, Component.translatable(great.key()), w, size, alpha << 24 | color);
        if (last) {
            gui.pose().pushPose();
            gui.pose().translate(w / 2F, 90, 0);
            gui.pose().scale(1.2F, 1.2F, 1);
            gui.drawCenteredString(mc.font, Component.translatable(great.key() + ".sub"), 0, 0, alpha << 24 | 0xCFC8E8);
            gui.pose().popPose();
        }
    }

    /** The Astral Gauge: a column of light at the right edge. */
    private static void gauge(GuiGraphics gui, Minecraft mc, int w, int h) {
        int x = w - 16, top = h / 2 - 48, high = 96;
        float full = astra.gauge(), beat = 0.5F + 0.5F * Mth.sin(astra.tickCount * 0.35F);
        gui.fill(x - 2, top - 2, x + 8, top + high + 2, 0xC0100B1E);
        gui.renderOutline(x - 2, top - 2, 10, high + 4, 0xFF8C7BD0);
        int filled = Math.round(high * full), low = full > 0.8F ? Ui.blend(0xFF6A8A, 0xFFFFFF, beat * 0.6F) : 0x5F7CFF, up = full > 0.8F ? 0xFFE08A : 0xD9B8FF;
        gui.fillGradient(x, top + high - filled, x + 6, top + high, 0xFF000000 | up, 0xFF000000 | low);
        for (int i = 1; i < 4; i++) gui.fill(x, top + high * i / 4, x + 6, top + high * i / 4 + 1, 0x80100B1E);
        Component name = Component.translatable("gui.veilrealms.astral_gauge");
        gui.pose().pushPose();
        gui.pose().translate(x + 9, top - 11, 0);
        gui.pose().scale(0.75F, 0.75F, 1);
        gui.drawString(mc.font, name, -mc.font.width(name), 0, 0xD9CCFF);
        gui.pose().popPose();
    }

    private AstraSky() {}
}