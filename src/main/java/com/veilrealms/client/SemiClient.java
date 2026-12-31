package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.semi.Cinderhorn;
import com.veilrealms.entity.semi.Elderthorn;
import com.veilrealms.entity.semi.LanternKeeper;
import com.veilrealms.entity.semi.Rimeclaw;
import com.veilrealms.entity.semi.SemiBoss;
import com.veilrealms.entity.semi.Skylash;
import com.veilrealms.entity.semi.Sporemother;
import com.veilrealms.entity.semi.Starless;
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
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The bodies of the seven semi-bosses. */
final class SemiClient {
    private static final ModelLayerLocation TREE = layer("elderthorn"), BULL = layer("cinderhorn"), STAR = layer("starless"), KEEPER = layer("lantern_keeper"), CRAB = layer("rimeclaw"), BIRD = layer("skylash"), MOTHER = layer("sporemother");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Veilrealms.id(name), "main");
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(TREE, () -> {
            MeshDefinition mesh = BossRenderers.ColossusModel.mesh();
            PartDefinition head = mesh.getRoot().getChild("head");
            head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(0, 90).addBox(-8, -17, -9, 16, 9, 16), PartPose.ZERO);
            head.addOrReplaceChild("branch0", CubeListBuilder.create().texOffs(66, 20).addBox(-1, -13, -1, 2, 13, 2), PartPose.offsetAndRotation(-7, -10, -1, 0, 0, -0.9F));
            head.addOrReplaceChild("branch1", CubeListBuilder.create().texOffs(66, 20).addBox(-1, -13, -1, 2, 13, 2), PartPose.offsetAndRotation(7, -10, -1, 0, 0, 0.75F));
            PartDefinition body = mesh.getRoot().getChild("body");
            body.addOrReplaceChild("bush0", CubeListBuilder.create().texOffs(76, 20).addBox(-4, -5, -4, 8, 6, 8), PartPose.offset(-9, -10, 1));
            body.addOrReplaceChild("bush1", CubeListBuilder.create().texOffs(76, 20).addBox(-4, -5, -4, 8, 6, 8), PartPose.offset(10, -9, 0));
            return LayerDefinition.create(mesh, 128, 128);
        });
        event.registerLayerDefinition(BULL, () -> {
            MeshDefinition mesh = BossRenderers.BeastModel.mesh();
            mesh.getRoot().getChild("head").addOrReplaceChild("horns", CubeListBuilder.create().texOffs(108, 0).addBox(-9, -4, -3, 5, 2, 2).texOffs(108, 6).addBox(-10, -9, -3, 2, 6, 2)
                    .texOffs(108, 0).mirror().addBox(4, -4, -3, 5, 2, 2).texOffs(108, 6).mirror().addBox(8, -9, -3, 2, 6, 2), PartPose.ZERO);
            return LayerDefinition.create(mesh, 128, 64);
        });
        event.registerLayerDefinition(STAR, () -> {
            MeshDefinition mesh = robed();
            // splinters of the star turn around its head
            CubeListBuilder splinters = CubeListBuilder.create();
            for (int i = 0; i < 6; i++) splinters.texOffs(64, 0).addBox(Mth.cos(i * Mth.PI / 3) * 9 - 1, -7 + i % 2 * 3, Mth.sin(i * Mth.PI / 3) * 9 - 1, 2, 4, 2);
            mesh.getRoot().getChild("head").addOrReplaceChild("splinters", splinters, PartPose.ZERO);
            mesh.getRoot().addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4).texOffs(80, 0).addBox(-2, 10, -1, 2, 8, 2), PartPose.offset(-5, 2, 0));
            mesh.getRoot().addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, 4, 12, 4).texOffs(80, 0).mirror().addBox(0, 10, -1, 2, 8, 2), PartPose.offset(5, 2, 0));
            return LayerDefinition.create(mesh, 128, 128);
        });
        event.registerLayerDefinition(KEEPER, () -> {
            MeshDefinition mesh = robed();
            mesh.getRoot().getChild("head").addOrReplaceChild("brim", CubeListBuilder.create().texOffs(0, 80).addBox(-7, -7.5F, -7, 14, 1, 14).texOffs(0, 64).addBox(-4, -12, -4, 8, 5, 8), PartPose.rotation(-0.08F, 0, 0.05F));
            return LayerDefinition.create(mesh, 128, 128);
        });
        event.registerLayerDefinition(CRAB, CrabModel::createLayer);
        event.registerLayerDefinition(BIRD, BirdModel::createLayer);
        event.registerLayerDefinition(MOTHER, MotherModel::createLayer);
    }

    /** A person in a robe that hides where legs would be. */
    private static MeshDefinition robed() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12, 0));
        root.getChild("body").addOrReplaceChild("robe", CubeListBuilder.create().texOffs(64, 16).addBox(-5, 0, -3, 10, 13, 6), PartPose.offset(0, 11, 0));
        return mesh;
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ELDERTHORN.get(), c -> new BossRenderers.BossRenderer<Elderthorn, BossRenderers.ColossusModel<Elderthorn>>(c, new BossRenderers.ColossusModel<>(c.bakeLayer(TREE)), "elderthorn", 1.44F, 1.38F));
        event.registerEntityRenderer(ModEntities.CINDERHORN.get(), c -> new BossRenderers.BossRenderer<Cinderhorn, BossRenderers.BeastModel<Cinderhorn>>(c, new BossRenderers.BeastModel<>(c.bakeLayer(BULL)), "cinderhorn", 2.45F, 1.68F));
        event.registerEntityRenderer(ModEntities.STARLESS.get(), StarRenderer::new);
        event.registerEntityRenderer(ModEntities.LANTERN_KEEPER.get(), KeeperRenderer::new);
        event.registerEntityRenderer(ModEntities.RIMECLAW.get(), c -> new BossRenderers.BossRenderer<Rimeclaw, CrabModel>(c, new CrabModel(c.bakeLayer(CRAB)), "rimeclaw", 2.28F, 2.08F));
        event.registerEntityRenderer(ModEntities.SKYLASH.get(), c -> new BossRenderers.BossRenderer<Skylash, BirdModel>(c, new BirdModel(c.bakeLayer(BIRD)), "skylash", 2.32F, 1.45F));
        event.registerEntityRenderer(ModEntities.SPOREMOTHER.get(), c -> new BossRenderers.BossRenderer<Sporemother, MotherModel>(c, new MotherModel(c.bakeLayer(MOTHER)), "sporemother", 1.86F, 1.8F));
    }

    static class StarRenderer extends BossRenderers.BossRenderer<Starless, LordRenderers.LordModel<Starless>> {
        StarRenderer(EntityRendererProvider.Context c) {
            super(c, new LordRenderers.LordModel<>(c.bakeLayer(STAR), RenderType::entityTranslucent) {
                @Override
                public void setupAnim(Starless mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
                    super.setupAnim(mob, limbSwing, limbSwingAmount, age, headYaw, headPitch);
                    ModelPart splinters = head.getChild("splinters");
                    splinters.yRot = age * (mob.isCasting() ? 0.4F : 0.07F);
                    splinters.y = Mth.sin(age * 0.08F) * 1.5F;
                    if (mob.isDazed()) head.xRot = 0.8F;
                }
            }, "starless", 2.13F, 0.63F);
        }
    }

    static class KeeperRenderer extends BossRenderers.BossRenderer<LanternKeeper, LordRenderers.LordModel<LanternKeeper>> {
        KeeperRenderer(EntityRendererProvider.Context c) {
            super(c, new LordRenderers.LordModel<>(c.bakeLayer(KEEPER), RenderType::entityCutoutNoCull), "lantern_keeper", 1.82F, 0.78F);
            addLayer(new ItemInHandLayer<>(this, c.getItemInHandRenderer()));
        }

        /** Its lantern is out as well then. */
        @Override
        public void render(LanternKeeper boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            if (!boss.isInvisible()) super.render(boss, yaw, partialTick, pose, buffer, light);
        }
    }

    /** What the three animals share. */
    private abstract static class Body<T extends SemiBoss> extends HierarchicalModel<T> {
        protected final ModelPart root;

        Body(ModelPart root) {
            this.root = root;
        }

        @Override
        public ModelPart root() {
            return root;
        }
    }

    // ---------------------------------------------------------------- the crab
    static class CrabModel extends Body<Rimeclaw> {
        private final ModelPart body, right, left;
        private final ModelPart[] legs = new ModelPart[6];

        CrabModel(ModelPart root) {
            super(root);
            body = root.getChild("body");
            right = root.getChild("right_claw");
            left = root.getChild("left_claw");
            for (int i = 0; i < 6; i++) legs[i] = root.getChild("leg" + i);
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-10, -5, -7, 20, 9, 15)
                    .texOffs(96, 0).addBox(-4.5F, -5, -9, 2, 4, 2).texOffs(96, 0).addBox(2.5F, -5, -9, 2, 4, 2), PartPose.offset(0, 14, 0));
            for (int i = 0; i < 5; i++) {
                body.addOrReplaceChild("spike" + i, CubeListBuilder.create().texOffs(80, 0).addBox(-1.5F, -8, -1.5F, 3, 9, 3), PartPose.offsetAndRotation(-7 + i * 3.5F, -4, i % 2 == 0 ? 3 : -1, -0.35F, 0, (i - 2) * 0.28F));
            }
            for (int s = -1; s <= 1; s += 2) {
                CubeListBuilder claw = CubeListBuilder.create().mirror(s > 0).texOffs(0, 30).addBox(-2, -2, -8, 4, 4, 9).texOffs(0, 48).addBox(-4, -4, -18, 8, 7, 11).texOffs(44, 48).addBox(s > 0 ? -7 : 4, -3, -19, 3, 5, 9);
                root.addOrReplaceChild(s < 0 ? "right_claw" : "left_claw", claw, PartPose.offsetAndRotation(s * 10, 14, -5, 0, s * -0.35F, 0));
            }
            for (int i = 0; i < 6; i++) {
                int s = i < 3 ? -1 : 1;
                root.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(80, 20).addBox(-1.5F, 0, -1.5F, 3, 13, 3), PartPose.offsetAndRotation(s * 9, 14, -3 + i % 3 * 5, 0, 0, s * -0.65F));
            }
            return LayerDefinition.create(mesh, 128, 128);
        }

        @Override
        public void setupAnim(Rimeclaw crab, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            boolean casting = crab.isCasting(), dazed = crab.isDazed();
            body.xRot = dazed ? 0.25F : 0;
            float lift = Mth.sin(attackTime * Mth.PI) * 1.2F;
            right.xRot = dazed ? 0.35F : casting ? -1.1F + Mth.sin(age * 0.6F) * 0.1F : -0.15F - lift + Mth.sin(age * 0.08F) * 0.08F;
            left.xRot = dazed ? 0.35F : casting ? -1.1F - Mth.sin(age * 0.6F) * 0.1F : -0.15F - lift - Mth.sin(age * 0.08F) * 0.08F;
            for (int i = 0; i < 6; i++) {
                float s = i < 3 ? 1 : -1;
                legs[i].zRot = s * (0.65F + Mth.sin(limbSwing * 0.9F + i * 2.1F) * 0.35F * limbSwingAmount);
                legs[i].xRot = Mth.cos(limbSwing * 0.9F + i * 2.1F) * 0.5F * limbSwingAmount;
            }
        }
    }

    // ---------------------------------------------------------------- the bird
    static class BirdModel extends Body<Skylash> {
        private final ModelPart head, tail;
        private final ModelPart[] wings = new ModelPart[2], tips = new ModelPart[2], legs = new ModelPart[2];

        BirdModel(ModelPart root) {
            super(root);
            head = root.getChild("head");
            tail = root.getChild("tail");
            for (int i = 0; i < 2; i++) {
                wings[i] = root.getChild("wing" + i);
                tips[i] = wings[i].getChild("tip");
                legs[i] = root.getChild("leg" + i);
            }
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -4, -8, 8, 8, 16), PartPose.offset(0, 16, 0));
            root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(50, 0).addBox(-3, -6, -5, 6, 6, 7).texOffs(80, 0).addBox(-1.5F, -3.5F, -10, 3, 3, 5)
                    .texOffs(100, 0).addBox(-0.5F, -10, -3, 1, 5, 7), PartPose.offset(0, 13, -8));
            root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(64, 30).addBox(-4, -0.5F, 0, 8, 1, 13), PartPose.offset(0, 14, 7));
            for (int i = 0; i < 2; i++) {
                int s = i == 0 ? -1 : 1;
                PartDefinition wing = root.addOrReplaceChild("wing" + i, CubeListBuilder.create().mirror(s > 0).texOffs(0, 30).addBox(s < 0 ? -18 : 0, -1, -5, 18, 2, 12), PartPose.offset(s * 4, 13, -1));
                wing.addOrReplaceChild("tip", CubeListBuilder.create().mirror(s > 0).texOffs(0, 50).addBox(s < 0 ? -18 : 0, -0.5F, -4, 18, 1, 10), PartPose.offset(s * 18, 0, 0));
                root.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(64, 50).addBox(-1, 0, -1, 2, 6, 2), PartPose.offset(s * 2, 19, 2));
            }
            return LayerDefinition.create(mesh, 128, 128);
        }

        @Override
        public void setupAnim(Skylash bird, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            boolean down = bird.isDazed(), diving = bird.isCasting() && !down;
            head.yRot = down ? 0 : headYaw * Mth.DEG_TO_RAD * 0.7F;
            head.xRot = down ? 0.9F : headPitch * Mth.DEG_TO_RAD;
            tail.xRot = down ? -0.2F : 0.1F + Mth.sin(age * 0.2F) * 0.08F;
            for (int i = 0; i < 2; i++) {
                float s = i == 0 ? 1 : -1, beat = Mth.sin(age * 0.32F);
                wings[i].zRot = s * (down ? -0.35F : diving ? 0.9F : beat * 0.55F);
                wings[i].yRot = s * (diving ? 0.7F : 0);
                tips[i].zRot = s * (down ? -0.15F : diving ? 0.2F : Mth.sin(age * 0.32F - 0.9F) * 0.5F);
                legs[i].xRot = down ? 0 : 1.1F;
            }
        }
    }

    // ---------------------------------------------------------------- the mother of the sporelings
    static class MotherModel extends Body<Sporemother> {
        private final ModelPart body, cap, rightArm, leftArm, rightLeg, leftLeg;

        MotherModel(ModelPart root) {
            super(root);
            body = root.getChild("body");
            cap = body.getChild("cap");
            rightArm = body.getChild("right_arm");
            leftArm = body.getChild("left_arm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-7, -14, -6, 14, 14, 12), PartPose.offset(0, 19, 0));
            PartDefinition cap = body.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 30).addBox(-14, -8, -14, 28, 8, 28).texOffs(0, 70).addBox(-9, -13, -9, 18, 5, 18), PartPose.offset(0, -13, 0));
            for (int i = 0; i < 3; i++) {
                cap.addOrReplaceChild("child" + i, CubeListBuilder.create().texOffs(100, 0).addBox(-1, -5, -1, 2, 5, 2).texOffs(76, 14).addBox(-3, -8, -3, 6, 3, 6), PartPose.offsetAndRotation(-9 + i * 9, i == 1 ? -12 : -7, i == 1 ? 3 : -9, -0.2F, 0, (i - 1) * 0.35F));
            }
            body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(56, 0).addBox(-4, -1, -2, 4, 13, 4), PartPose.offset(-7, -10, 0));
            body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(56, 0).mirror().addBox(0, -1, -2, 4, 13, 4), PartPose.offset(7, -10, 0));
            root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(76, 0).addBox(-2.5F, 0, -2.5F, 5, 6, 5), PartPose.offset(-3.6F, 18, 0));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(76, 0).mirror().addBox(-2.5F, 0, -2.5F, 5, 6, 5), PartPose.offset(3.6F, 18, 0));
            return LayerDefinition.create(mesh, 128, 128);
        }

        @Override
        public void setupAnim(Sporemother mother, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            boolean dazed = mother.isDazed();
            float step = Mth.cos(limbSwing * 0.6F) * 0.9F * limbSwingAmount, breath = Mth.sin(age * 0.09F);
            body.zRot = dazed ? 0.12F * Mth.sin(age * 0.2F) : step * 0.12F;
            cap.xRot = dazed ? 0.3F : headPitch * Mth.DEG_TO_RAD * 0.3F;
            cap.yScale = 1 + breath * 0.04F + (mother.isCasting() ? 0.12F : 0);
            cap.xScale = cap.zScale = 1 - breath * 0.02F;
            float blow = Mth.sin(attackTime * Mth.PI) * 1.8F;
            rightArm.xRot = mother.isCasting() ? -2.4F : -step - blow;
            leftArm.xRot = mother.isCasting() ? -2.4F : step - blow;
            rightArm.zRot = 0.2F + breath * 0.05F;
            leftArm.zRot = -rightArm.zRot;
            rightLeg.xRot = step;
            leftLeg.xRot = -step;
        }
    }

    private SemiClient() {}
}