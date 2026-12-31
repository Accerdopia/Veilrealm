package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.LostStar;
import com.veilrealms.entity.boss.ShadowMask;
import com.veilrealms.entity.boss.StarfallTrial;
import com.veilrealms.registry.ModBlocks;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** What belongs to the games of Pandea and Void: her doubles, the stars, and the words on the screen. */
final class TrialClient {
    /** Exactly like Pandea herself, or it would be no game. */
    static class MaskRenderer extends MobRenderer<ShadowMask, LordRenderers.LordModel<ShadowMask>> {
        private static final ResourceLocation TEXTURE = Veilrealms.id("textures/entity/pandea.png");
        private final BlockRenderDispatcher blocks;

        MaskRenderer(EntityRendererProvider.Context c) {
            super(c, new LordRenderers.LordModel<>(c.bakeLayer(LordRenderers.PANDEA), RenderType::entityCutoutNoCull), 0.5F);
            blocks = c.getBlockRenderDispatcher();
            addLayer(new ClientSetup.GlowLayer<>(this, "pandea_eyes"));
        }

        @Override
        public void render(ShadowMask mask, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(mask, yaw, partialTick, pose, buffer, light);
            if (!mask.isLit()) return;
            float age = mask.tickCount + partialTick;
            SkyBossClient.DeviceRenderer.block(blocks, pose, buffer, ModBlocks.SPORE_LAMP.get(), 2.9F + 0.15F * Mth.sin(age * 0.2F), 0.55F, 0.55F, age * 8, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }

        @Override
        protected void scale(ShadowMask mask, PoseStack pose, float partialTick) {
            pose.scale(1.1F, 1.1F, 1.1F);
        }

        @Override
        protected boolean shouldShowName(ShadowMask mask) {
            return false;
        }

        @Override
        public ResourceLocation getTextureLocation(ShadowMask mask) {
            return TEXTURE;
        }
    }

    /** A star, and for whoever stands in front of it the line it will take. Where the black hole will be by then is up to them. */
    static class StarRenderer extends EntityRenderer<LostStar> {
        private static final ResourceLocation GLOW = Veilrealms.id("textures/entity/black_hole.png");
        private static final double REACH = 4.6;
        private final BlockRenderDispatcher blocks;

        StarRenderer(EntityRendererProvider.Context c) {
            super(c);
            blocks = c.getBlockRenderDispatcher();
            shadowRadius = 0.6F;
        }

        @Override
        public void render(LostStar star, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float age = star.tickCount + partialTick, size = 0.46F + 0.03F * Mth.sin(age * 0.3F);
            int color = star.isHot() ? 0xFFFF3A2A : 0xFFFFF2B8;
            Vec3 middle = star.getPosition(partialTick).add(0, 0.6, 0);
            Arcane a = new Arcane(pose, buffer, star.getPosition(partialTick));
            a.board(Arcane.RAYS, 0, star.getId() & 127, middle, 2.2F, 0, star.isHot() ? 0xFF5A3A : 0xFFE070, 0.9F);
            a.board(Arcane.ORB, Arcane.SUN, star.getId() & 127, middle, size * 2.2F, 0, color & 0xFFFFFF, 1);
            a.spark(middle, 1.5F, star.getId(), 0xFFFFFF, 0.9F);
            aim(star, partialTick, pose, buffer);
            super.render(star, yaw, partialTick, pose, buffer, light);
        }

        private void aim(LostStar star, float partialTick, PoseStack pose, MultiBufferSource buffer) {
            var player = Minecraft.getInstance().player;
            if (player == null || player.isSpectator()) return;
            Vec3 at = star.getPosition(partialTick), to = at.add(0, 0.6, 0).subtract(player.getEyePosition(partialTick)), look = player.getViewVector(partialTick);
            if (to.length() > REACH || to.normalize().dot(look) < 0.86) return;
            Vec3 way = look.multiply(1, 0, 1).normalize();
            for (int i = 1; i <= 16; i++) {
                pose.pushPose();
                pose.translate(way.x * i, 0.5, way.z * i);
                SkyBossClient.DeviceRenderer.block(blocks, pose, buffer, Blocks.WHITE_CONCRETE, 0, 0.2F, 0.2F, star.tickCount * 5, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }

        @Override
        public ResourceLocation getTextureLocation(LostStar star) {
            return GLOW;
        }
    }

    static void overlay(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator() || !mc.player.isAlive()) return;
        ShadowMask mask = null;
        int oldest = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.distanceTo(mc.player) > 48) continue;
            if (e instanceof ShadowMask m) mask = m;
            if (e instanceof LostStar star) oldest = Math.max(oldest, star.tickCount);
        }
        int w = gui.guiWidth();
        float beat = 0.15F * Mth.sin((mc.level.getGameTime() % 1000 + delta.getGameTimeDeltaPartialTick(false)) * 0.5F);
        if (mask != null) switch (mask.mood()) {
            case SHOW -> ExileClient.big(gui, mc, Component.translatable("message.veilrealms.masquerade.big_show"), w, 2, 0xFFFFD040);
            case DANCE -> ExileClient.big(gui, mc, Component.translatable("message.veilrealms.masquerade.big_dance"), w, 2, 0xFFC080FF);
            case GUESS -> ExileClient.big(gui, mc, Component.translatable("message.veilrealms.masquerade.big_guess"), w, 2.6F + beat, 0xFF7CFF5A);
            case FOUND -> {}
        }
        else if (oldest > 0 && oldest < 100) ExileClient.big(gui, mc, Component.translatable("message.veilrealms.starfall.big"), w, 1.7F, 0xFFFFE070);
    }

    private TrialClient() {}
}