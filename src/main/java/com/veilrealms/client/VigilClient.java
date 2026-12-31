package com.veilrealms.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.NightStalker;
import com.veilrealms.entity.boss.VigilLight;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** The Last Light: the dark, the candles, the flame in the hand, and the shadows. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class VigilClient {
    /** From 0, an ordinary day, to 1. The second one is for the moment when the lights flicker. */
    private static float gloom, gloomBefore, blink, blinkBefore;
    private static int lit;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        gloomBefore = gloom;
        blinkBefore = blink;
        VigilLight hearth = null;
        int burning = 0;
        if (mc.level != null && mc.player != null) for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof VigilLight light) || light.distanceTo(mc.player) > 48) continue;
            if (light.kind() == VigilLight.Kind.HEARTH) hearth = light;
            else if (light.kind() == VigilLight.Kind.CANDLE && light.isLit()) burning++;
        }
        if (hearth != null) lit = burning;
        gloom = Mth.clamp(gloom + (hearth != null ? 0.05F : -0.08F), 0, 1);
        blink = Mth.clamp(blink + (hearth != null && hearth.isDark() ? 0.4F : -0.2F), 0, 1);
    }

    /** Every candle pushes the dark back a little. */
    @SubscribeEvent
    static void fog(ViewportEvent.RenderFog event) {
        float t = (float) event.getPartialTick(), now = Mth.lerp(t, gloomBefore, gloom);
        if (now <= 0) return;
        float far = Mth.lerp(Mth.lerp(t, blinkBefore, blink), 27 + lit * 2.5F, 5);
        event.setNearPlaneDistance(Mth.lerp(now, event.getNearPlaneDistance(), far * 0.15F));
        event.setFarPlaneDistance(Mth.lerp(now, Math.min(event.getFarPlaneDistance(), 160), far));
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true); // or it would not be used
    }

    @SubscribeEvent
    static void color(ViewportEvent.ComputeFogColor event) {
        float now = Mth.lerp((float) event.getPartialTick(), gloomBefore, gloom);
        if (now <= 0) return;
        event.setRed(Mth.lerp(now, event.getRed(), 0.012F));
        event.setGreen(Mth.lerp(now, event.getGreen(), 0.02F));
        event.setBlue(Mth.lerp(now, event.getBlue(), 0.03F));
    }

    static class LightRenderer extends EntityRenderer<VigilLight> {
        private static final ResourceLocation GLOW = Veilrealms.id("textures/entity/black_hole.png");
        private static final BlockState CANDLES = Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4);
        private final BlockRenderDispatcher blocks;

        LightRenderer(EntityRendererProvider.Context c) {
            super(c);
            blocks = c.getBlockRenderDispatcher();
        }

        /** The flame in the hand is not where its entity is, and the light above a candle reaches the sky. */
        @Override
        public boolean shouldRender(VigilLight light, Frustum frustum, double x, double y, double z) {
            return true;
        }

        @Override
        public void render(VigilLight light, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int packed) {
            float age = light.tickCount + partialTick;
            switch (light.kind()) {
                case HEARTH -> {
                    block(pose, buffer, Blocks.POLISHED_BLACKSTONE.defaultBlockState(), 0, 1.5F, 0.3F, 45, packed);
                    block(pose, buffer, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(), 0.3F, 0.9F, 0.6F, 0, packed);
                    block(pose, buffer, Blocks.GILDED_BLACKSTONE.defaultBlockState(), 0.9F, 1.3F, 0.25F, 0, packed);
                    fire(pose, buffer, 1.15F, 1.25F, age);
                    SignRenderer.beam(pose, buffer, 0xFFFFB040, 0.34F);
                }
                case CANDLE -> {
                    block(pose, buffer, Blocks.POLISHED_BLACKSTONE.defaultBlockState(), 0, 0.9F, 0.25F, 0, packed);
                    block(pose, buffer, Blocks.CHISELED_DEEPSLATE.defaultBlockState(), 0.25F, 0.45F, 0.85F, 0, packed);
                    block(pose, buffer, Blocks.POLISHED_BLACKSTONE.defaultBlockState(), 1.1F, 0.95F, 0.14F, 0, packed);
                    block(pose, buffer, CANDLES.setValue(CandleBlock.LIT, light.isLit()), 1.24F, 1.7F, 1.7F, 0, light.isLit() ? LightTexture.FULL_BRIGHT : packed);
                    if (light.isLit()) {
                        fire(pose, buffer, 1.95F, 0.75F, age);
                        SignRenderer.beam(pose, buffer, 0xFFFFD070, 0.22F);
                    } else {
                        SignRenderer.beam(pose, buffer, 0xFF8A5CFF, 0.14F); // here is one to light
                    }
                }
                case FLAME -> flame(light, partialTick, pose, buffer, age);
            }
            super.render(light, yaw, partialTick, pose, buffer, packed);
        }

        /** In front of the right shoulder, so that the one who carries it sees it as well. It shrinks as it burns down. */
        private void flame(VigilLight light, float partialTick, PoseStack pose, MultiBufferSource buffer, float age) {
            Entity carrier = light.carrier();
            if (carrier == null) return;
            Vec3 look = Vec3.directionFromRotation(0, carrier.getViewYRot(partialTick)), side = new Vec3(-look.z, 0, look.x);
            Vec3 at = carrier.getPosition(partialTick).add(look.scale(0.75)).add(side.scale(0.5)).subtract(light.getPosition(partialTick));
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            fire(pose, buffer, 1.05F, 0.2F + 0.35F * light.life(), age);
            pose.popPose();
        }

        private void fire(PoseStack pose, MultiBufferSource buffer, float y, float size, float age) {
            block(pose, buffer, Blocks.FIRE.defaultBlockState(), y, size * (1 + 0.08F * Mth.sin(age * 0.7F)), size * (1.1F + 0.1F * Mth.sin(age * 0.45F)), 0, LightTexture.FULL_BRIGHT);
            pose.pushPose();
            pose.translate(0, y + size * 0.5, 0);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            pose.mulPose(Axis.ZP.rotationDegrees(age * 3));
            pose.scale(size * 3, size * 3, 1);
            LordRenderers.flat(pose, buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW)), 0xFFFFB040);
            pose.popPose();
        }

        private void block(PoseStack pose, MultiBufferSource buffer, BlockState state, float y, float wide, float high, float turn, int light) {
            pose.pushPose();
            pose.translate(0, y, 0);
            pose.mulPose(Axis.YP.rotationDegrees(turn));
            pose.scale(wide, high, wide);
            pose.translate(-0.5, 0, -0.5);
            blocks.renderSingleBlock(state, pose, buffer, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(VigilLight light) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    /** Reaches for whoever it hunts, and stands like a statue while it is seen. */
    static class StalkerModel extends LordRenderers.LordModel<NightStalker> {
        StalkerModel(ModelPart root) {
            super(root, RenderType::entityCutoutNoCull);
        }

        @Override
        public void setupAnim(NightStalker stalker, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(stalker, limbSwing, stalker.isFrozen() ? 0 : limbSwingAmount, stalker.isFrozen() ? 0 : age, 0, 0);
            float reach = -1.35F + 0.25F * Mth.sin(stalker.getId() * 1.7F);
            rightArm.xRot = reach;
            leftArm.xRot = reach - 0.25F;
            rightArm.zRot = 0.12F;
            leftArm.zRot = -0.12F;
            head.zRot = 0.35F * Mth.sin(stalker.getId() * 2.3F);
            hat.copyFrom(head);
        }
    }

    static class StalkerRenderer extends MobRenderer<NightStalker, StalkerModel> {
        private static final ResourceLocation TEXTURE = Veilrealms.id("textures/entity/shadow_clone.png");

        StalkerRenderer(EntityRendererProvider.Context c) {
            super(c, new StalkerModel(c.bakeLayer(LordRenderers.PANDEA)), 0.4F);
            addLayer(new ClientSetup.GlowLayer<>(this, "pandea_eyes"));
        }

        @Override
        protected void scale(NightStalker stalker, PoseStack pose, float partialTick) {
            pose.scale(1.15F, 1.2F, 1.15F);
        }

        @Override
        protected boolean shouldShowName(NightStalker stalker) {
            return false;
        }

        @Override
        public ResourceLocation getTextureLocation(NightStalker stalker) {
            return TEXTURE;
        }
    }

    static void overlay(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (gloom <= 0 || mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator() || !mc.player.isAlive()) return;
        VigilLight hearth = null;
        boolean carrying = false, behind = false;
        Vec3 look = mc.player.getLookAngle();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e.distanceTo(mc.player) > 48) continue;
            if (e instanceof VigilLight light) {
                if (light.kind() == VigilLight.Kind.HEARTH) hearth = light;
                if (light.kind() == VigilLight.Kind.FLAME && light.carrier() == mc.player) carrying = true;
            }
            if (e instanceof NightStalker && e.distanceTo(mc.player) < 7 && e.position().subtract(mc.player.position()).normalize().dot(look) < 0.5) behind = true;
        }
        int w = gui.guiWidth(), h = gui.guiHeight(), night = (int) (gloom * 170) << 24;
        gui.fillGradient(0, 0, w, h / 4, night, 0);
        gui.fillGradient(0, h - h / 4, w, h, 0, night);
        if (blink > 0) gui.fill(0, 0, w, h, (int) (blink * 200) << 24);
        if (hearth == null) return;
        float beat = 0.2F * Mth.sin((mc.level.getGameTime() % 1000 + delta.getGameTimeDeltaPartialTick(false)) * 0.9F);
        if (behind) ExileClient.big(gui, mc, Component.translatable("message.veilrealms.vigil.big_behind"), w, 2.8F + beat, 0xFFFF3A2A);
        else if (!carrying) ExileClient.big(gui, mc, Component.translatable("message.veilrealms.vigil.big_take"), w, 1.8F, 0xFFFFB040);
        else if (mc.player.isSprinting()) ExileClient.big(gui, mc, Component.translatable("message.veilrealms.vigil.big_walk"), w, 2.4F + beat, 0xFFFF8A3A);
        else ExileClient.big(gui, mc, Component.translatable("message.veilrealms.vigil.big_light"), w, 1.8F, 0xFFFFE070);
    }

    private VigilClient() {}
}
