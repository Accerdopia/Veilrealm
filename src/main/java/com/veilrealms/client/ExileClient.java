package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.entity.boss.ExileChain;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The chains between Jenivia and the players, and what the one who holds a chain sees. */
final class ExileClient {
    static class ChainRenderer extends EntityRenderer<ExileChain> {
        private final BlockRenderDispatcher blocks;

        ChainRenderer(EntityRendererProvider.Context c) {
            super(c);
            this.blocks = c.getBlockRenderDispatcher();
            this.shadowRadius = 0.8F;
        }

        /** It reaches far beyond its own box. */
        @Override
        public boolean shouldRender(ExileChain chain, Frustum frustum, double x, double y, double z) {
            return true;
        }

        @Override
        public void render(ExileChain chain, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float age = chain.tickCount + partialTick;
            Block core = chain.isLocked() ? Blocks.GOLD_BLOCK : switch (chain.signal()) {
                case NONE -> Blocks.ORANGE_CONCRETE;
                case PULL -> Blocks.LIME_CONCRETE;
                case BRACE -> Blocks.RED_CONCRETE;
            };
            SkyBossClient.DeviceRenderer.block(blocks, pose, buffer, Blocks.GILDED_BLACKSTONE, 0, 1.5F, 0.35F, 45, light, OverlayTexture.NO_OVERLAY);
            SkyBossClient.DeviceRenderer.block(blocks, pose, buffer, Blocks.POLISHED_BLACKSTONE, 0.35F, 0.9F, 0.4F, 0, light, OverlayTexture.NO_OVERLAY);
            SkyBossClient.DeviceRenderer.block(blocks, pose, buffer, core, 0.75F, 0.45F, 0.3F, age * 4, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);

            Vec3 origin = chain.getPosition(partialTick), hook = new Vec3(0, 1, 0), end = hook;
            Entity holder = chain.holder(), dragon = chain.dragon();
            if (holder != null) {
                end = holder.getPosition(partialTick).add(0, holder.getBbHeight() * 0.6, 0).subtract(origin);
                line(pose, buffer, hook, end, 0.5, core, 0);
            }
            if (dragon != null) {
                Vec3 neck = dragon.getPosition(partialTick).add(0, dragon.getBbHeight() * 0.55, 0).subtract(origin);
                boolean tight = chain.isLocked() || holder != null;
                float tremble = holder != null && chain.signal() == ExileChain.Signal.BRACE ? 0.12F * Mth.sin(age * 2.6F) : 0;
                line(pose, buffer, end, neck, tight ? 0.3 : 2.6 + 0.4 * Mth.sin(age * 0.1F), core, tremble);
            }
            super.render(chain, yaw, partialTick, pose, buffer, light);
        }

        /** Links along a curve that hangs through by this much, with something glowing inside. */
        private void line(PoseStack pose, MultiBufferSource buffer, Vec3 from, Vec3 to, double sag, Block core, float tremble) {
            int links = Math.max(1, (int) Math.ceil(from.distanceTo(to) / 1.6));
            Vec3 a = from;
            for (int i = 1; i <= links; i++) {
                double t = i / (double) links;
                Vec3 b = from.lerp(to, t).add(0, -sag * Math.sin(t * Math.PI) + (i % 2 == 0 ? tremble : -tremble), 0), d = b.subtract(a);
                float length = (float) d.length();
                if (length > 0.01) {
                    pose.pushPose();
                    pose.translate(a.x, a.y, a.z);
                    pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) d.x, (float) d.y, (float) d.z));
                    piece(pose, buffer, Blocks.CHAIN, 2.4F, length);
                    piece(pose, buffer, core, 0.13F, length);
                    pose.popPose();
                }
                a = b;
            }
        }

        private void piece(PoseStack pose, MultiBufferSource buffer, Block block, float wide, float length) {
            pose.pushPose();
            pose.scale(wide, length, wide);
            pose.translate(-0.5, 0, -0.5);
            blocks.renderSingleBlock(block.defaultBlockState(), pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(ExileChain chain) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    /** Green edges: pull. Red edges: brace. And how much of the chain is wound in. */
    static void overlay(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator() || !mc.player.isAlive()) return;
        ExileChain mine = null, free = null;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof ExileChain chain) || chain.isLocked() || chain.distanceTo(mc.player) > 48) continue;
            if (chain.holder() == mc.player) mine = chain;
            else if (chain.holder() == null) free = chain;
        }
        int w = gui.guiWidth(), h = gui.guiHeight();
        if (mine == null) {
            if (free != null) big(gui, mc, Component.translatable("message.veilrealms.exile.grab"), w, 1.5F, 0xFFFFC030);
            return;
        }
        boolean brace = mine.signal() == ExileChain.Signal.BRACE, pull = mine.signal() == ExileChain.Signal.PULL;
        int color = brace ? 0xFF2A1E : pull ? 0x4CFF6A : 0xFFC030, wide = w / 7;
        float beat = 0.5F + 0.5F * Mth.sin((mc.level.getGameTime() % 1000 + delta.getGameTimeDeltaPartialTick(false)) * (brace ? 0.9F : 0.3F));
        int strong = (int) ((brace ? 110 : 50) + 60 * beat) << 24 | color;
        gui.fillGradient(0, 0, w, h / 6, strong, color);
        gui.fillGradient(0, h - h / 6, w, h, color, strong);
        if (brace || pull) {
            big(gui, mc, Component.translatable("message.veilrealms.exile." + (brace ? "brace" : "pull")), w, brace ? 3 + 0.3F * beat : 2.5F, 0xFF000000 | color);
            gui.drawCenteredString(mc.font, Component.translatable("message.veilrealms.exile." + (brace ? "brace_how" : "pull_how")), w / 2, 92, 0xFFFFFFFF);
        }
        int left = w / 2 - wide / 2 * 2, right = w / 2 + wide / 2 * 2, y = 106;
        gui.fill(left - 1, y - 1, right + 1, y + 7, 0xC0000000);
        gui.fill(left, y, left + Math.round((right - left) * mine.wound()), y + 6, 0xFF000000 | color);
    }

    static void big(GuiGraphics gui, Minecraft mc, Component text, int w, float size, int color) {
        gui.pose().pushPose();
        gui.pose().translate(w / 2F, 64, 0);
        gui.pose().scale(size, size, 1);
        gui.drawCenteredString(mc.font, text, 0, 0, color);
        gui.pose().popPose();
    }

    private ExileClient() {}
}