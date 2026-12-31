package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.SkyMob;
import com.veilrealms.registry.ModEntities;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** How the Sky Islands and their creatures look. */
final class SkyClient {
    private static final ModelLayerLocation ZEPHYR = new ModelLayerLocation(Veilrealms.id("zephyr"), "main"), HAWK = new ModelLayerLocation(Veilrealms.id("stormhawk"), "main");

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ZEPHYR, ZephyrModel::createLayer);
        event.registerLayerDefinition(HAWK, HawkModel::createLayer);
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ZEPHYR.get(), c -> new Flyer<>(c, new ZephyrModel(c.bakeLayer(ZEPHYR)), "zephyr", 1.15F));
        event.registerEntityRenderer(ModEntities.STORMHAWK.get(), c -> new Flyer<>(c, new HawkModel(c.bakeLayer(HAWK)), "stormhawk", 1.35F));
        event.registerEntityRenderer(ModEntities.TEMPLE_SENTINEL.get(), c -> new FrozenClient.Creature<>(c, "temple_sentinel", ClientSetup.KNIGHT, 1.38F, false));
    }

    /** An endless sunset, with the clouds far below the islands. */
    static class Effects extends DimensionSpecialEffects {
        private static final float CLOUDS = 24;

        Effects() {
            super(CLOUDS, true, SkyType.NORMAL, false, false);
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
            return color.scale(brightness * 0.8 + 0.2);
        }

        @Override
        public boolean isFoggyAt(int x, int y) {
            return false;
        }
    }

    private static class Flyer<T extends Mob> extends MobRenderer<T, HierarchicalModel<T>> {
        private final ResourceLocation texture;
        private final float scale;

        Flyer(EntityRendererProvider.Context context, HierarchicalModel<T> model, String name, float scale) {
            super(context, model, 0.5F);
            this.texture = Veilrealms.id("textures/entity/" + name + ".png");
            this.scale = scale;
            addLayer(new ClientSetup.GlowLayer<>(this, name + "_eyes"));
        }

        @Override
        protected void scale(T mob, PoseStack pose, float partialTick) {
            pose.scale(scale, scale, scale);
        }

        @Override
        public ResourceLocation getTextureLocation(T mob) {
            return texture;
        }
    }

    /** A heap of puffs with a scowl, and three wisps below. */
    private static class ZephyrModel extends HierarchicalModel<SkyMob.Zephyr> {
        private final ModelPart root, left, right, top;
        private final ModelPart[] wisps = new ModelPart[3];

        ZephyrModel(ModelPart root) {
            this.root = root;
            ModelPart body = root.getChild("body");
            left = body.getChild("left");
            right = body.getChild("right");
            top = body.getChild("top");
            for (int i = 0; i < 3; i++) wisps[i] = body.getChild("wisp" + i);
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-6, -5, -6, 12, 9, 12), PartPose.offset(0, 15, 0));
            body.addOrReplaceChild("left", CubeListBuilder.create().texOffs(0, 21).addBox(0, -3, -4, 6, 6, 8), PartPose.offset(4.5F, 1, 1));
            body.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 21).mirror().addBox(-6, -3, -4, 6, 6, 8), PartPose.offset(-4.5F, 1, 1));
            body.addOrReplaceChild("top", CubeListBuilder.create().texOffs(28, 21).addBox(-3.5F, -4, -3.5F, 7, 4, 7), PartPose.offset(1, -4, 1));
            for (int i = 0; i < 3; i++) body.addOrReplaceChild("wisp" + i, CubeListBuilder.create().texOffs(0, 35).addBox(-1.5F, 0, -1.5F, 3, 5, 3), PartPose.offset(i * 3.5F - 3.5F, 3.5F, i == 1 ? 3 : -1));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(SkyMob.Zephyr mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            left.y = 1 + Mth.sin(age * 0.11F) * 0.8F;
            right.y = 1 + Mth.cos(age * 0.13F) * 0.8F;
            top.x = 1 + Mth.sin(age * 0.07F) * 0.7F;
            for (int i = 0; i < 3; i++) {
                wisps[i].xRot = 0.35F + Mth.sin(age * 0.15F + i) * 0.25F;
                wisps[i].zRot = Mth.cos(age * 0.12F + i * 2) * 0.2F;
            }
        }
    }

    private static class HawkModel extends HierarchicalModel<SkyMob.Stormhawk> {
        private final ModelPart root, body, head, tail, left, right, leftTip, rightTip;

        HawkModel(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            head = body.getChild("head");
            tail = body.getChild("tail");
            left = body.getChild("left");
            right = body.getChild("right");
            leftTip = left.getChild("tip");
            rightTip = right.getChild("tip");
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -2.5F, -6, 6, 5, 12), PartPose.offset(0, 18, 0));
            PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(36, 0).addBox(-2.5F, -3, -4.5F, 5, 5, 5), PartPose.offset(0, -1, -6));
            head.addOrReplaceChild("beak", CubeListBuilder.create().texOffs(36, 10).addBox(-1, -0.5F, -3, 2, 2, 3), PartPose.offset(0, 0, -4.5F));
            body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 33).addBox(-3, 0, 0, 6, 1, 7), PartPose.offset(0, -1.5F, 5.5F));
            PartDefinition left = body.addOrReplaceChild("left", CubeListBuilder.create().texOffs(0, 17).addBox(0, 0, -4, 10, 1, 8), PartPose.offset(2.5F, -2, -1));
            left.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 26).addBox(0, 0, -3, 9, 1, 6), PartPose.offset(10, 0, 0));
            PartDefinition right = body.addOrReplaceChild("right", CubeListBuilder.create().texOffs(0, 17).mirror().addBox(-10, 0, -4, 10, 1, 8), PartPose.offset(-2.5F, -2, -1));
            right.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 26).mirror().addBox(-9, 0, -3, 9, 1, 6), PartPose.offset(-10, 0, 0));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(SkyMob.Stormhawk mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            Vec3 speed = mob.getDeltaMovement();
            float dive = Mth.clamp((float) -speed.y * 2.2F, -0.5F, 1.1F), beat = Mth.sin(age * 0.45F) * (0.55F - Math.max(0, dive) * 0.4F);
            body.xRot = dive;
            head.xRot = -dive * 0.6F;
            tail.xRot = Mth.sin(age * 0.2F) * 0.1F;
            left.zRot = -beat;
            right.zRot = beat;
            leftTip.zRot = -beat * 0.8F;
            rightTip.zRot = beat * 0.8F;
            left.yRot = -Math.max(0, dive) * 0.7F; // folded back in a dive
            right.yRot = Math.max(0, dive) * 0.7F;
        }
    }

    private SkyClient() {}
}