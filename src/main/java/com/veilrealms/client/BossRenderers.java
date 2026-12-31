package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.CragColossus;
import com.veilrealms.entity.boss.MoonfangAlpha;
import com.veilrealms.entity.boss.PaleSeer;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.entity.boss.SilkMatron;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Bodies of the lesser bosses: beast, spider, giant and robed caster. */
final class BossRenderers {
    private static final ModelLayerLocation BEAST = new ModelLayerLocation(Veilrealms.id("beast"), "main");
    private static final ModelLayerLocation COLOSSUS = new ModelLayerLocation(Veilrealms.id("colossus"), "main");
    private static final ModelLayerLocation SEER = new ModelLayerLocation(Veilrealms.id("seer"), "main");

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(BEAST, BeastModel::createLayer);
        event.registerLayerDefinition(COLOSSUS, ColossusModel::createLayer);
        event.registerLayerDefinition(SEER, SeerModel::createLayer);
    }

    /** One renderer for all of them; texture name and size are the only differences. */
    static class BossRenderer<T extends RealmBoss, M extends EntityModel<T>> extends MobRenderer<T, M> {
        private final ResourceLocation texture;
        private final float scale;

        BossRenderer(EntityRendererProvider.Context context, M model, String name, float scale, float shadow) {
            super(context, model, shadow);
            this.texture = Veilrealms.id("textures/entity/" + name + ".png");
            this.scale = scale;
            addLayer(new ClientSetup.GlowLayer<>(this, name + "_eyes"));
        }

        @Override
        protected void scale(T boss, PoseStack pose, float partialTick) {
            pose.scale(scale, scale, scale);
        }

        @Override
        public ResourceLocation getTextureLocation(T boss) {
            return texture;
        }
    }

    static BossRenderer<MoonfangAlpha, ?> moonfang(EntityRendererProvider.Context c) {
        return new BossRenderer<>(c, new BeastModel<>(c.bakeLayer(BEAST)), "moonfang_alpha", 1.55F, 1.1F);
    }

    static BossRenderer<SilkMatron, ?> matron(EntityRendererProvider.Context c) {
        return new BossRenderer<>(c, new SpiderModel<>(c.bakeLayer(ModelLayers.SPIDER)), "silk_matron", 1.9F, 1.4F);
    }

    static BossRenderer<CragColossus, ?> colossus(EntityRendererProvider.Context c) {
        return new BossRenderer<>(c, new ColossusModel<>(c.bakeLayer(COLOSSUS)), "crag_colossus", 1.3F, 1.2F);
    }

    static BossRenderer<PaleSeer, ?> seer(EntityRendererProvider.Context c) {
        return new BossRenderer<>(c, new SeerModel(c.bakeLayer(SEER)), "pale_seer", 1.25F, 0.5F);
    }

    // ---------------------------------------------------------------- beast
    static class BeastModel<T extends RealmBoss> extends HierarchicalModel<T> {
        private final ModelPart root, head, tail;
        private final ModelPart[] legs = new ModelPart[4];

        BeastModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.tail = root.getChild("tail");
            for (int i = 0; i < 4; i++) legs[i] = root.getChild("leg" + i);
        }

        static LayerDefinition createLayer() {
            return LayerDefinition.create(mesh(), 128, 64);
        }

        /** The bull of the Nether has the same body. */
        static MeshDefinition mesh() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -7, 8, 7, 8)
                    .texOffs(32, 0).addBox(-2, -0.5F, -12, 4, 3, 5)
                    .texOffs(50, 0).addBox(-4, -8, -2, 2, 4, 1).texOffs(50, 0).mirror().addBox(2, -8, -2, 2, 4, 1), PartPose.offset(0, 5, -9));
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-5, -5, -9, 10, 10, 18)
                    .texOffs(56, 16).addBox(-6, -6.5F, -10, 12, 12, 8), PartPose.offset(0, 8, 0));
            for (int i = 0; i < 4; i++) {
                root.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(96, 0).addBox(-1.5F, 0, -1.5F, 3, 12, 3), PartPose.offset(i % 2 == 0 ? -3.4F : 3.4F, 12, i < 2 ? -6 : 7));
            }
            root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(56, 38).addBox(-1.5F, -1.5F, 0, 3, 3, 12), PartPose.offset(0, 5, 8));
            return mesh;
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(T boss, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            boolean howling = boss.isCasting();
            head.yRot = howling ? 0 : headYaw * Mth.DEG_TO_RAD;
            head.xRot = howling ? -0.9F : headPitch * Mth.DEG_TO_RAD;
            for (int i = 0; i < 4; i++) legs[i].xRot = Mth.cos(limbSwing * 0.6F + (i == 0 || i == 3 ? 0 : Mth.PI)) * 1.1F * limbSwingAmount;
            tail.xRot = -0.5F + Mth.sin(age * 0.08F) * 0.08F;
            tail.yRot = Mth.sin(age * 0.1F) * 0.25F;
        }
    }

    // ---------------------------------------------------------------- giant
    static class ColossusModel<T extends RealmBoss> extends HierarchicalModel<T> {
        private final ModelPart root, head, rightArm, leftArm, rightLeg, leftLeg;

        ColossusModel(ModelPart root) {
            this.root = root;
            this.head = root.getChild("head");
            this.rightArm = root.getChild("right_arm");
            this.leftArm = root.getChild("left_arm");
            this.rightLeg = root.getChild("right_leg");
            this.leftLeg = root.getChild("left_leg");
        }

        static LayerDefinition createLayer() {
            return LayerDefinition.create(mesh(), 128, 128);
        }

        /** The Yeti has the same body. */
        static MeshDefinition mesh() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -6, 8, 9, 8), PartPose.offset(0, -10, -2));
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 20).addBox(-10, -10, -6, 20, 14, 12).texOffs(64, 0).addBox(-5, 4, -3.5F, 10, 6, 7), PartPose.ZERO);
            root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 50).addBox(-6, -3, -3.5F, 6, 28, 7), PartPose.offset(-10, -6, 0));
            root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0, 50).mirror().addBox(0, -3, -3.5F, 6, 28, 7), PartPose.offset(10, -6, 0));
            root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(60, 50).addBox(-3.5F, 0, -3.5F, 7, 14, 7), PartPose.offset(-4.5F, 10, 0));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(60, 50).mirror().addBox(-3.5F, 0, -3.5F, 7, 14, 7), PartPose.offset(4.5F, 10, 0));
            return mesh;
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(T boss, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            head.yRot = headYaw * Mth.DEG_TO_RAD;
            head.xRot = headPitch * Mth.DEG_TO_RAD;
            rightLeg.xRot = Mth.cos(limbSwing * 0.5F) * 0.9F * limbSwingAmount;
            leftLeg.xRot = -rightLeg.xRot;
            float punch = Mth.sin(attackTime * Mth.PI) * 1.8F;
            rightArm.xRot = boss.isCasting() ? -2.8F : leftLeg.xRot * 0.6F - punch;
            leftArm.xRot = boss.isCasting() ? -2.8F : rightLeg.xRot * 0.6F - punch;
            rightArm.zRot = 0.06F + Mth.sin(age * 0.05F) * 0.03F;
            leftArm.zRot = -rightArm.zRot;
        }
    }

    // ---------------------------------------------------------------- caster
    static class SeerModel extends HumanoidModel<PaleSeer> {
        private final ModelPart robe;

        SeerModel(ModelPart root) {
            super(root);
            this.robe = body.getChild("robe");
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = createMesh(CubeDeformation.NONE, 0);
            PartDefinition root = mesh.getRoot();
            // the robe hides where legs would be
            root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12, 0));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12, 0));
            root.getChild("body").addOrReplaceChild("robe", CubeListBuilder.create().texOffs(64, 0).addBox(-5, 0, -3, 10, 10, 6), PartPose.offset(0, 11, 0));
            return LayerDefinition.create(mesh, 128, 64);
        }

        @Override
        public void setupAnim(PaleSeer seer, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(seer, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            float bob = Mth.sin(age * 0.1F) * 0.05F;
            robe.xRot = 0.1F + limbSwingAmount * 0.5F + bob;
            float lift = seer.isCasting() ? -2.7F : -0.7F;
            rightArm.xRot = lift + bob;
            leftArm.xRot = lift - bob;
            rightArm.zRot = 0.25F;
            leftArm.zRot = -0.25F;
        }
    }

    private BossRenderers() {}
}