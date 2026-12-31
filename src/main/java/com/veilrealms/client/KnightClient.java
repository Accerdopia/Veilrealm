package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.entity.boss.FallenKnight;
import com.veilrealms.entity.boss.ForsakenKnight;
import com.veilrealms.registry.ModEntities;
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
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The Forsaken Knight, his great sword, and the signs that only he uses. */
final class KnightClient {
    private static final ModelLayerLocation KNIGHT = new ModelLayerLocation(Veilrealms.id("forsaken_knight"), "main");
    private static final ResourceLocation QI = texture("sword_qi"), SIGN = texture("sword_circle"), SWORD = texture("giant_sword"), CRACKS = texture("ground_cracks"), WALL = texture("shock_wall");

    private static ResourceLocation texture(String name) {
        return Veilrealms.id("textures/entity/" + name + ".png");
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(KNIGHT, KnightModel::createLayer);
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.FORSAKEN_KNIGHT.get(), KnightRenderer::new);
        event.registerEntityRenderer(ModEntities.FALLEN_KNIGHT.get(), c -> new FrozenClient.Creature<FallenKnight>(c, "fallen_knight", ClientSetup.KNIGHT, 1.05F, true));
    }

    // ---------------------------------------------------------------- the model
    static class KnightModel extends HumanoidModel<ForsakenKnight> {
        private final ModelPart cape, sword;

        KnightModel(ModelPart root) {
            super(root, RenderType::entityCutoutNoCull);
            cape = body.getChild("cape");
            sword = rightArm.getChild("sword");
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
            head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(64, 22).addBox(-4.5F, -9.5F, -4.5F, 9, 3, 9), PartPose.ZERO);
            for (int side : new int[] {-1, 1}) {
                PartDefinition horn = head.addOrReplaceChild(side < 0 ? "right_horn" : "left_horn", CubeListBuilder.create().texOffs(96, 0).addBox(-1, -6, -1, 2, 6, 2), PartPose.offsetAndRotation(side * 4, -6, 0, -0.35F, 0, side * 0.95F));
                horn.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(104, 0).addBox(-0.5F, -6, -0.5F, 1, 6, 1), PartPose.offsetAndRotation(0, -5.5F, 0, 0.5F, 0, side * -0.95F));
                PartDefinition arm = root.getChild(side < 0 ? "right_arm" : "left_arm");
                PartDefinition plate = arm.addOrReplaceChild("plate", CubeListBuilder.create().texOffs(64, 34).mirror(side > 0).addBox(side < 0 ? -4.5F : -1.5F, -4, -3, 6, 5, 6), PartPose.rotation(0, 0, side * -0.12F));
                plate.addOrReplaceChild("spike", CubeListBuilder.create().texOffs(112, 0).addBox(-1, -6, -1, 2, 6, 2), PartPose.offsetAndRotation(side * 3, -3, 0, 0, 0, side * 0.7F));
            }
            body.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(64, 0).addBox(-7, 0, 0, 14, 21, 1), PartPose.offset(0, 0, 2.2F));
            body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 34).addBox(-4.5F, 0, -2.5F, 9, 6, 5), PartPose.offset(0, 10.5F, 0));
            root.getChild("right_arm").addOrReplaceChild("sword", CubeListBuilder.create().texOffs(100, 14).addBox(-0.5F, -34, -2, 1, 30, 4).texOffs(112, 26).addBox(-0.5F, -37, -1.5F, 1, 3, 3).texOffs(120, 26).addBox(-0.5F, -40, -0.5F, 1, 3, 1).texOffs(0, 46).addBox(-1, -5, -5, 2, 2, 10)
                    .texOffs(112, 14).addBox(-0.5F, -4, -0.5F, 1, 9, 1).texOffs(116, 14).addBox(-1, 5, -1, 2, 2, 2), PartPose.offset(-1, 9, 0));
            return LayerDefinition.create(mesh, 128, 64);
        }

        /** 0 to 1, slow at both ends. */
        private static float smooth(float t) {
            t = Mth.clamp(t, 0, 1);
            return t * t * (3 - 2 * t);
        }

        /** Both hands above the head, then down. */
        private void overhead(float up, float down) {
            rightArm.xRot = Mth.lerp(down, -3.0F * up, -0.95F);
            leftArm.xRot = Mth.lerp(down, -2.9F * up, -1.05F);
            rightArm.yRot = -0.25F;
            leftArm.yRot = 0.45F;
            rightArm.zRot = leftArm.zRot = 0;
            sword.xRot = Mth.lerp(down, Mth.lerp(up, Mth.HALF_PI, Mth.PI), Mth.PI - 0.35F);
        }

        @Override
        public void setupAnim(ForsakenKnight knight, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(knight, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            float t = knight.moveTime(age - knight.tickCount);
            cape.xRot = 0.1F + limbSwingAmount * 0.55F + Mth.sin(age * 0.08F) * 0.04F;
            sword.xRot = Mth.HALF_PI + 0.25F; // the blade points forwards, a little to the ground
            if (attackTime <= 0) rightArm.xRot = rightArm.xRot * 0.35F - 0.45F;
            switch (knight.move()) {
                case SLASH -> {
                    float back = smooth(t / 8), cut = smooth((t - ForsakenKnight.SLASH_AT + 2) / 4);
                    rightArm.xRot = Mth.lerp(back, -0.45F, -1.4F);
                    rightArm.yRot = Mth.lerp(cut, 1.5F * back, -1.5F);
                    rightArm.zRot = 0;
                    leftArm.xRot = -0.7F * back;
                    sword.xRot = Mth.lerp(back, Mth.HALF_PI, Mth.PI - 0.1F);
                }
                case DASH, PURSUIT -> { // like a lance
                    float down = smooth(t / 5);
                    rightArm.xRot = -1.45F * down;
                    rightArm.yRot = -0.1F;
                    leftArm.xRot = 0.8F * down;
                    sword.xRot = Mth.lerp(down, Mth.HALF_PI, Mth.PI);
                    if (knight.getDeltaMovement().horizontalDistanceSqr() > 0.3) cape.xRot = 1.3F;
                }
                case QI -> { // stroke after stroke, from above
                    float stroke = t < ForsakenKnight.QI_AT ? 0 : (t - ForsakenKnight.QI_AT) % ForsakenKnight.QI_EVERY, cut = t < ForsakenKnight.QI_AT ? 0 : smooth(stroke / 3) - smooth((stroke - 4) / 5);
                    float up = smooth(t / 7);
                    rightArm.xRot = Mth.lerp(cut, -2.6F * up, -0.8F);
                    rightArm.yRot = Mth.lerp(cut, 0.5F, -0.6F);
                    sword.xRot = Mth.PI - 0.5F;
                }
                case SMASH -> overhead(smooth(t / 12), smooth((t - ForsakenKnight.SMASH_AT + 3) / 3));
                case KINGDOM -> overhead(smooth(t / 14), smooth((t - ForsakenKnight.KINGDOM_AT + 3) / 3));
                case FINAL -> overhead(smooth(t / 20), smooth((t - ForsakenKnight.FINAL_AT + 3) / 3));
                case LEGION -> {
                    float up = smooth(t / 10);
                    leftArm.xRot = -2.7F * up;
                    leftArm.zRot = -0.3F * up;
                    rightArm.xRot = -0.7F;
                    sword.xRot = Mth.PI + 0.5F; // planted in the ground
                }
                default -> {}
            }
            hat.visible = false;
        }
    }

    static class KnightRenderer extends MobRenderer<ForsakenKnight, KnightModel> {
        private static final ResourceLocation GOLDEN = texture("forsaken_knight"), RED = texture("forsaken_knight_fury");

        KnightRenderer(EntityRendererProvider.Context c) {
            super(c, new KnightModel(c.bakeLayer(KNIGHT)), 0.7F);
            addLayer(new Glow(this));
            addLayer(new Aura(this));
        }

        @Override
        protected void scale(ForsakenKnight knight, PoseStack pose, float partialTick) {
            pose.scale(1.5F, 1.5F, 1.5F);
        }

        @Override
        public ResourceLocation getTextureLocation(ForsakenKnight knight) {
            return knight.isFurious() ? RED : GOLDEN;
        }

        @Override
        public void render(ForsakenKnight knight, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(knight, yaw, partialTick, pose, buffer, light);
            if (!knight.isShielded() || knight.isInvisible() || EncyclopediaScreen.isPicture(knight)) return;
            float age = knight.tickCount + partialTick;
            SignRenderer.shield(pose, buffer, 1.7, 2.5F + 0.06F * Mth.sin(age * 0.15F), 0xFFC93A, 1);
        }
    }

    /** Eyes, runes and blade: golden first, red after the Final Stand. */
    private static class Glow extends RenderLayer<ForsakenKnight, KnightModel> {
        private static final RenderType GOLDEN = RenderType.eyes(texture("forsaken_knight_eyes")), RED = RenderType.eyes(texture("forsaken_knight_fury_eyes"));

        Glow(RenderLayerParent<ForsakenKnight, KnightModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, ForsakenKnight knight, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            getParentModel().renderToBuffer(pose, buffer.getBuffer(knight.isFurious() ? RED : GOLDEN), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }

    /** Gold that streams over his armour once he fights for his life. */
    private static class Aura extends RenderLayer<ForsakenKnight, KnightModel> {
        private static final ResourceLocation STREAM = texture("forsaken_aura");

        Aura(RenderLayerParent<ForsakenKnight, KnightModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, ForsakenKnight knight, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (!knight.isGolden() || knight.isInvisible()) return;
            for (int i = 0; i < 2; i++) {
                pose.pushPose();
                float size = 1.06F + i * 0.07F + 0.015F * Mth.sin(age * 0.2F + i);
                pose.translate(0, 0.75F * (1 - size), 0);
                pose.scale(size, size, size);
                getParentModel().renderToBuffer(pose, buffer.getBuffer(RenderType.energySwirl(STREAM, 0, (age * (0.012F + i * 0.008F)) % 1)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, i == 0 ? 0xFF80560E : 0xFF402A05);
                pose.popPose();
            }
        }
    }

    private KnightClient() {}
}