package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.FungalMob;
import com.veilrealms.registry.ModEntities;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/** How the Fungal Forest and its creatures look. */
final class FungalClient {
    private static final ModelLayerLocation SPORELING = layer("sporeling"), BEETLE = layer("dusk_beetle"), MYCONID = layer("myconid");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Veilrealms.id(name), "main");
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SPORELING, SporelingModel::createLayer);
        event.registerLayerDefinition(BEETLE, BeetleModel::createLayer);
        event.registerLayerDefinition(MYCONID, () -> {
            MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.2F), 0);
            mesh.getRoot().getChild("head").addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 32).addBox(-7, -11, -7, 14, 5, 14).texOffs(0, 52).addBox(-4, -14, -4, 8, 3, 8), PartPose.rotation(-0.06F, 0, 0.05F));
            return LayerDefinition.create(mesh, 64, 64);
        });
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SPORELING.get(), c -> new Walker<>(c, new SporelingModel(c.bakeLayer(SPORELING)), "sporeling", 1.0F));
        event.registerEntityRenderer(ModEntities.DUSK_BEETLE.get(), c -> new Walker<>(c, new BeetleModel(c.bakeLayer(BEETLE)), "dusk_beetle", 1.2F));
        event.registerEntityRenderer(ModEntities.MYCONID.get(), c -> new FrozenClient.Creature<>(c, "myconid", MYCONID, 1.45F, false));
    }

    /** No stars reach this place: only the haze between the mushrooms, and a dusk that never ends. */
    static class Effects extends DimensionSpecialEffects {
        Effects() {
            super(Float.NaN, true, SkyType.NONE, false, false);
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
            return color;
        }

        @Override
        public boolean isFoggyAt(int x, int y) {
            return false;
        }

        /** Dark enough for the caps to glow, but never black, and tinted like the haze. */
        @Override
        public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float flicker, float skyLight, int block, int sky, Vector3f colors) {
            float lamp = block / 15F, open = sky / 15F, bright = Math.max(0.24F + 0.2F * open, (colors.x + colors.y + colors.z) / 3);
            colors.lerp(new Vector3f(bright * 0.88F, bright * 1.05F, bright * 1.1F), 1 - lamp * 0.35F);
        }
    }

    private static class Walker<T extends Mob> extends MobRenderer<T, HierarchicalModel<T>> {
        private final ResourceLocation texture;
        private final float scale;

        Walker(EntityRendererProvider.Context context, HierarchicalModel<T> model, String name, float scale) {
            super(context, model, 0.45F * scale);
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

    /** A mushroom on two short legs. */
    private static class SporelingModel extends HierarchicalModel<FungalMob.Sporeling> {
        private final ModelPart root, body, cap, left, right;

        SporelingModel(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            cap = body.getChild("cap");
            left = root.getChild("left");
            right = root.getChild("right");
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -6, -3, 6, 6, 6), PartPose.offset(0, 21, 0));
            body.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 14).addBox(-6, -5, -6, 12, 5, 12).texOffs(0, 32).addBox(-4, -8, -4, 8, 3, 8), PartPose.offset(0, -5, 0));
            mesh.getRoot().addOrReplaceChild("left", CubeListBuilder.create().texOffs(36, 0).addBox(-1, 0, -1, 2, 3, 2), PartPose.offset(1.6F, 21, 0));
            mesh.getRoot().addOrReplaceChild("right", CubeListBuilder.create().texOffs(36, 0).addBox(-1, 0, -1, 2, 3, 2), PartPose.offset(-1.6F, 21, 0));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(FungalMob.Sporeling mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            left.xRot = Mth.cos(limbSwing * 1.4F) * 1.3F * limbSwingAmount;
            right.xRot = -left.xRot;
            body.zRot = Mth.cos(limbSwing * 1.4F) * 0.22F * limbSwingAmount;
            cap.xRot = headPitch * Mth.DEG_TO_RAD * 0.3F + Mth.sin(age * 0.12F) * 0.05F;
            cap.zRot = Mth.cos(age * 0.09F) * 0.06F;
            cap.y = -5 + Mth.abs(Mth.sin(limbSwing * 1.4F)) * limbSwingAmount;
        }
    }

    private static class BeetleModel extends HierarchicalModel<FungalMob.DuskBeetle> {
        private final ModelPart root, body, head;
        private final ModelPart[] legs = new ModelPart[6];

        BeetleModel(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            head = body.getChild("head");
            for (int i = 0; i < 6; i++) legs[i] = body.getChild("leg" + i);
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-6, -4, -8, 12, 7, 16), PartPose.offset(0, 17, 1));
            PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 24).addBox(-4, -2.5F, -5, 8, 5, 5), PartPose.offset(0, 0.5F, -8));
            head.addOrReplaceChild("horn", CubeListBuilder.create().texOffs(28, 24).addBox(-1, -1, -7, 2, 2, 7), PartPose.offsetAndRotation(0, -1.5F, -4, -0.55F, 0, 0));
            for (int i = 0; i < 6; i++) {
                float side = i % 2 == 0 ? 1 : -1;
                body.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(48, 24).addBox(-0.5F, 0, -0.5F, 1, 6, 1), PartPose.offsetAndRotation(side * 5.5F, 2, (i / 2 - 1) * 5, 0, 0, -side * 0.6F));
            }
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(FungalMob.DuskBeetle mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            var state = mob.state();
            boolean flipped = state == FungalMob.DuskBeetle.State.FLIPPED;
            float pace = flipped ? age * 0.9F : limbSwing * 1.8F, wide = flipped ? 0.6F : 0.8F * limbSwingAmount;
            body.zRot = flipped ? Mth.PI + Mth.sin(age * 0.6F) * 0.12F : 0;
            body.y = flipped ? 20 : 17;
            body.xRot = state == FungalMob.DuskBeetle.State.AIM ? 0.18F + Mth.sin(age * 2.2F) * 0.03F : 0;
            head.yRot = flipped ? 0 : headYaw * Mth.DEG_TO_RAD * 0.5F;
            head.xRot = state == FungalMob.DuskBeetle.State.CHARGE ? 0.35F : 0;
            for (int i = 0; i < 6; i++) legs[i].xRot = Mth.cos(pace + (i % 2 == i / 2 % 2 ? 0 : Mth.PI)) * wide;
        }
    }

    private FungalClient() {}
}