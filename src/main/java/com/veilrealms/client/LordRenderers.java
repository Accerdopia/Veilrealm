package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.BabyDragon;
import com.veilrealms.entity.boss.Jenivia;
import com.veilrealms.entity.boss.Pandea;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.entity.boss.RealmCrystal;
import com.veilrealms.entity.boss.ShadowClone;
import com.veilrealms.entity.boss.TheVoid;
import java.util.function.Function;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Pandea and Void share a humanoid model with different silhouettes; Jenivia is a dragon. */
final class LordRenderers {
    static final ModelLayerLocation PANDEA = new ModelLayerLocation(Veilrealms.id("pandea"), "main");
    private static final ModelLayerLocation JENIVIA = new ModelLayerLocation(Veilrealms.id("jenivia"), "main");
    private static final ModelLayerLocation VOID = new ModelLayerLocation(Veilrealms.id("void"), "main");

    static final ResourceLocation BLACK = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(PANDEA, () -> {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            mesh.getRoot().getChild("body").addOrReplaceChild("robe", CubeListBuilder.create().texOffs(64, 0).addBox(-6, 0, 0, 12, 22, 1), PartPose.offset(0, 0, 2.2F));
            return LayerDefinition.create(mesh, 128, 64);
        });
        event.registerLayerDefinition(JENIVIA, DragonModel::createLayer);
        event.registerLayerDefinition(VOID, () -> {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            mesh.getRoot().getChild("right_arm").addOrReplaceChild("pad", CubeListBuilder.create().texOffs(64, 0).addBox(-5, -4, -3.5F, 6, 5, 7), PartPose.ZERO);
            mesh.getRoot().getChild("left_arm").addOrReplaceChild("pad", CubeListBuilder.create().texOffs(64, 0).mirror().addBox(-1, -4, -3.5F, 6, 5, 7), PartPose.ZERO);
            return skirt(mesh);
        });
    }

    /** A long robe instead of legs. */
    private static LayerDefinition skirt(MeshDefinition mesh) {
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12, 0));
        root.getChild("body").addOrReplaceChild("robe", CubeListBuilder.create().texOffs(64, 16).addBox(-5, 0, -3, 10, 12, 6), PartPose.offset(0, 11, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    static class LordModel<T extends Mob> extends HumanoidModel<T> {
        private final ModelPart robe;

        LordModel(ModelPart root, Function<ResourceLocation, RenderType> type) {
            super(root, type);
            this.robe = body.getChild("robe");
        }

        @Override
        public void setupAnim(T mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(mob, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            float wave = Mth.sin(age * 0.1F) * 0.05F;
            robe.xRot = 0.08F + limbSwingAmount * 0.5F + wave;
            if (mob instanceof RealmBoss boss && boss.isCasting()) {
                rightArm.xRot = -2.5F + wave;
                leftArm.xRot = -2.5F - wave;
                rightArm.zRot = 0.3F;
                leftArm.zRot = -0.3F;
            }
        }
    }

    static BossRenderers.BossRenderer<Pandea, ?> pandea(EntityRendererProvider.Context c) {
        return new BossRenderers.BossRenderer<>(c, new LordModel<>(c.bakeLayer(PANDEA), RenderType::entityCutoutNoCull), "pandea", 1.1F, 0.5F);
    }

    static BossRenderers.BossRenderer<Jenivia, ?> jenivia(EntityRendererProvider.Context c) {
        return new BossRenderers.BossRenderer<>(c, new DragonModel<>(c.bakeLayer(JENIVIA)), "jenivia", 2.4F, 2.2F);
    }

    /** First an egg that trembles more and more, then a small Jenivia. */
    static class BabyRenderer extends MobRenderer<BabyDragon, DragonModel<BabyDragon>> {
        private static final ResourceLocation TEXTURE = Veilrealms.id("textures/entity/baby_dragon.png");
        /** The egg, from the bottom to the tip: height above the ground, width, thickness. */
        private static final float[][] SHELL = {{0, 0.5F, 0.12F}, {0.1F, 0.76F, 0.15F}, {0.23F, 0.92F, 0.42F}, {0.63F, 0.76F, 0.2F}, {0.81F, 0.56F, 0.15F}, {0.94F, 0.32F, 0.12F}};
        private final BlockRenderDispatcher blocks;

        BabyRenderer(EntityRendererProvider.Context c) {
            super(c, new DragonModel<>(c.bakeLayer(JENIVIA)), 0.6F);
            blocks = c.getBlockRenderDispatcher();
            addLayer(new ClientSetup.GlowLayer<>(this, "baby_dragon_eyes"));
        }

        @Override
        public void render(BabyDragon baby, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            if (!baby.isEgg()) {
                super.render(baby, yaw, partialTick, pose, buffer, light);
                return;
            }
            float age = baby.tickCount + partialTick, near = Math.min(1, age / BabyDragon.HATCH);
            int overlay = OverlayTexture.pack(OverlayTexture.u(0), baby.hurtTime > 0);
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * (0.4F + near)) * 14 * near));
            float grow = 1 + near * 0.15F;
            pose.scale(grow, grow, grow);
            for (float[] ring : SHELL) SkyBossClient.DeviceRenderer.block(blocks, pose, buffer, Blocks.MAGMA_BLOCK, ring[0], ring[1], ring[2], 0, LightTexture.FULL_BRIGHT, overlay);
            pose.popPose();
        }

        @Override
        protected void scale(BabyDragon baby, PoseStack pose, float partialTick) {
            pose.scale(0.7F, 0.7F, 0.7F);
        }

        @Override
        public ResourceLocation getTextureLocation(BabyDragon baby) {
            return TEXTURE;
        }
    }

    static class CloneRenderer extends MobRenderer<ShadowClone, LordModel<ShadowClone>> {
        private static final ResourceLocation TEXTURE = Veilrealms.id("textures/entity/shadow_clone.png");

        CloneRenderer(EntityRendererProvider.Context c) {
            super(c, new LordModel<>(c.bakeLayer(PANDEA), RenderType::entityTranslucent), 0.3F);
        }

        @Override
        public ResourceLocation getTextureLocation(ShadowClone clone) {
            return TEXTURE;
        }
    }

    /** Draws the orbiting shields. Their angle is the one TheVoid uses to decide which projectiles bounce off. */
    static class VoidRenderer extends BossRenderers.BossRenderer<TheVoid, LordModel<TheVoid>> {
        private static final double DISTANCE = 1.9;
        private static final ResourceLocation DISK = Veilrealms.id("textures/entity/black_hole.png");
        private final BlockRenderDispatcher blocks;

        VoidRenderer(EntityRendererProvider.Context c) {
            super(c, new LordModel<>(c.bakeLayer(VOID), RenderType::entityCutoutNoCull), "void", 1.4F, 0.7F);
            this.blocks = c.getBlockRenderDispatcher();
        }

        @Override
        public void render(TheVoid lord, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(lord, yaw, partialTick, pose, buffer, light);
            if (lord.forceSign() != 0) sign(lord, partialTick, pose, buffer);
            if (lord.holeSize(partialTick) > 0) blackHole(lord, partialTick, pose, buffer);
            int count = lord.shields();
            if (count == 0 || lord.isInvisible()) return;
            boolean unbreakable = lord.shieldsUnbreakable();
            BlockState state = (unbreakable ? Blocks.CRYING_OBSIDIAN : Blocks.PURPLE_STAINED_GLASS).defaultBlockState();
            float width = unbreakable ? 1.9F : 1.1F;
            for (int i = 0; i < count; i++) {
                float angle = lord.shieldAngle(partialTick) + i * Mth.TWO_PI / count;
                pose.pushPose();
                pose.translate(Mth.cos(angle) * DISTANCE, 0.4, Mth.sin(angle) * DISTANCE);
                pose.mulPose(Axis.YP.rotation(-angle));
                pose.scale(0.14F, 2.1F, width);
                pose.translate(-0.5, 0, -0.5);
                blocks.renderSingleBlock(state, pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }

        /** The black hole can be in view while he is not. */
        @Override
        public boolean shouldRender(TheVoid lord, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
            return lord.holeSize(1) > 0 || super.shouldRender(lord, frustum, x, y, z);
        }

        private void sign(TheVoid lord, float partialTick, PoseStack pose, MultiBufferSource buffer) {
            float size = 1.5F + 0.2F * Mth.sin((lord.tickCount + partialTick) * 0.5F);
            pose.pushPose();
            pose.translate(0, lord.getBbHeight() + 1.5, 0);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            pose.scale(size, size, size);
            flat(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(ForceWarning.SIGN)), -1);
            pose.popPose();
        }

        private void blackHole(TheVoid lord, float partialTick, PoseStack pose, MultiBufferSource buffer) {
            float age = lord.tickCount + partialTick, size = lord.holeSize(partialTick) * (lord.isHoleGreat() ? 1.8F : 1.25F) * (1 + 0.05F * Mth.sin(age * 0.5F));
            var at = lord.hole(partialTick);
            Arcane a = new Arcane(pose, buffer, lord.getPosition(partialTick));
            int color = lord.isHoleGreat() ? 0xFF7A3A : 0xB06BFF;
            a.glow(at, size * 6, color, 0.35F);
            for (int i = 0; i < 9; i++) { // light that falls into it
                var path = new net.minecraft.world.phys.Vec3[10];
                for (int k = 0; k < 10; k++) {
                    double p = k / 9.0, t = i * 0.698 + p * 2.6 - age * 0.12, r = size * (1.1 + p * 5), lean = Math.sin(i * 2.1) * 0.5;
                    path[k] = at.add(Math.cos(t) * r, Math.sin(t + i) * r * lean, Math.sin(t) * r);
                }
                a.path(Arcane.STREAM, i * 9, path, 0.1F * size, 0.34F * size, i % 3 == 0 ? 0xFFFFFF : color, 0.8F);
            }
            a.board(Arcane.HOLE, 0, 0, at, size / 0.27F, 0.24F, color, 1);
        }
    }

    /** The whole texture on a square of one block around the origin. */
    static void flat(PoseStack pose, VertexConsumer buffer, int color) {
        for (int i = 0; i < 4; i++) {
            float x = i == 1 || i == 2 ? 1 : 0, y = i > 1 ? 1 : 0;
            vertex(pose, buffer, x - 0.5F, y - 0.5F, 0, x, 1 - y, color);
        }
    }

    static void sphere(PoseStack pose, VertexConsumer buffer, float radius, int color) {
        int rows = 10, parts = 16;
        for (int row = 0; row < rows; row++) for (int part = 0; part < parts; part++) for (int i = 0; i < 4; i++) {
            float up = Mth.PI * (row + (i > 1 ? 1 : 0)) / rows, turn = Mth.TWO_PI * (part + (i == 1 || i == 2 ? 1 : 0)) / parts;
            vertex(pose, buffer, Mth.sin(up) * Mth.cos(turn) * radius, Mth.cos(up) * radius, Mth.sin(up) * Mth.sin(turn) * radius, 0.5F, 0.5F, color);
        }
    }

    private static void vertex(PoseStack pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color) {
        buffer.addVertex(pose.last(), x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
    }

    static class CrystalRenderer extends EntityRenderer<RealmCrystal> {
        private final BlockRenderDispatcher blocks;

        CrystalRenderer(EntityRendererProvider.Context c) {
            super(c);
            this.blocks = c.getBlockRenderDispatcher();
            this.shadowRadius = 0.5F;
        }

        @Override
        public void render(RealmCrystal crystal, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float age = crystal.tickCount + partialTick;
            pose.pushPose();
            pose.translate(0, 0.75 + Mth.sin(age * 0.08F) * 0.12, 0);
            pose.mulPose(Axis.YP.rotationDegrees(age * 3));
            pose.mulPose(Axis.ZP.rotationDegrees(45));
            pose.mulPose(Axis.XP.rotationDegrees(35.3F));
            pose.scale(0.75F, 0.75F, 0.75F);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(Blocks.AMETHYST_BLOCK.defaultBlockState(), pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.pack(0, crystal.hurtTime > 0));
            pose.popPose();
            super.render(crystal, yaw, partialTick, pose, buffer, light);
        }

        @Override
        public ResourceLocation getTextureLocation(RealmCrystal crystal) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    private LordRenderers() {}
}