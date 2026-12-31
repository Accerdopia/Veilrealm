package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.IceMissile;
import com.veilrealms.entity.IceSpike;
import com.veilrealms.entity.boss.FrostGhost;
import com.veilrealms.entity.boss.FrozenSorcerer;
import com.veilrealms.entity.boss.IcyMonkey;
import com.veilrealms.entity.boss.Vech;
import com.veilrealms.entity.boss.Yeti;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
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
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/** The four lesser bosses of the Frozen Underworld, what they throw, and what their skills do to the player's controls. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class FrostBossClient {
    private static final ModelLayerLocation MONKEY = layer("icy_monkey"), SORCERER = layer("frozen_sorcerer"), YETI = layer("yeti"), VECH = layer("vech");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Veilrealms.id(name), "main");
    }

    /** Dizzy: every step goes the other way. */
    @SubscribeEvent
    static void dizzy(MovementInputUpdateEvent event) {
        if (!event.getEntity().hasEffect(ModEffects.DIZZY)) return;
        event.getInput().forwardImpulse *= -1;
        event.getInput().leftImpulse *= -1;
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(MONKEY, MonkeyModel::createLayer);
        event.registerLayerDefinition(SORCERER, () -> {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12, 0));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12, 0));
            root.getChild("body").addOrReplaceChild("robe", CubeListBuilder.create().texOffs(64, 16).addBox(-5, 0, -3, 10, 12, 6), PartPose.offset(0, 11, 0));
            // a crown of icicles
            CubeListBuilder crown = CubeListBuilder.create();
            for (int i = 0; i < 4; i++) crown.texOffs(64, 0).addBox(-4 + i * 2.33F, -11 - (i == 1 || i == 2 ? 2 : 0), -4.4F, 1, 4 + (i == 1 || i == 2 ? 2 : 0), 1).texOffs(64, 0).addBox(-4.4F, -10, -4 + i * 2.33F, 1, 3, 1).texOffs(64, 0).addBox(3.4F, -10, -4 + i * 2.33F, 1, 3, 1);
            root.getChild("head").addOrReplaceChild("crown", crown, PartPose.ZERO);
            return LayerDefinition.create(mesh, 128, 64);
        });
        event.registerLayerDefinition(YETI, () -> {
            MeshDefinition mesh = BossRenderers.ColossusModel.mesh();
            mesh.getRoot().getChild("head").addOrReplaceChild("horns", CubeListBuilder.create().texOffs(40, 0).addBox(-8, -9, -3, 4, 2, 2).texOffs(40, 4).addBox(-9, -13, -3, 2, 5, 2)
                    .texOffs(40, 0).mirror().addBox(4, -9, -3, 4, 2, 2).texOffs(40, 4).mirror().addBox(7, -13, -3, 2, 5, 2), PartPose.ZERO);
            mesh.getRoot().getChild("body").addOrReplaceChild("mane", CubeListBuilder.create().texOffs(0, 90).addBox(-11, -12, -7, 22, 8, 14), PartPose.ZERO);
            return LayerDefinition.create(mesh, 128, 128);
        });
        event.registerLayerDefinition(VECH, VechModel::createLayer);
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ICY_MONKEY.get(), c -> new BossRenderers.BossRenderer<IcyMonkey, MonkeyModel>(c, new MonkeyModel(c.bakeLayer(MONKEY)), "icy_monkey", 1.45F, 0.8F));
        event.registerEntityRenderer(ModEntities.FROZEN_SORCERER.get(), SorcererRenderer::new);
        event.registerEntityRenderer(ModEntities.YETI.get(), c -> new BossRenderers.BossRenderer<Yeti, BossRenderers.ColossusModel<Yeti>>(c, new BossRenderers.ColossusModel<>(c.bakeLayer(YETI)), "yeti", 1.35F, 1.3F));
        event.registerEntityRenderer(ModEntities.VECH.get(), c -> new BossRenderers.BossRenderer<Vech, VechModel>(c, new VechModel(c.bakeLayer(VECH)), "vech", 1.15F, 0.5F));
        event.registerEntityRenderer(ModEntities.FROST_GHOST.get(), c -> new FrozenClient.Creature<FrostGhost>(c, "frost_ghost", ClientSetup.SHADE, 1.0F, true));
        event.registerEntityRenderer(ModEntities.ICE_MISSILE.get(), MissileRenderer::new);
        event.registerEntityRenderer(ModEntities.ICE_SPIKE.get(), SpikeRenderer::new);
    }

    // ---------------------------------------------------------------- the monkey
    static class MonkeyModel extends HierarchicalModel<IcyMonkey> {
        private final ModelPart root, head, rightArm, leftArm, rightLeg, leftLeg, tail;

        MonkeyModel(ModelPart root) {
            this.root = root;
            head = root.getChild("head");
            rightArm = root.getChild("right_arm");
            leftArm = root.getChild("left_arm");
            rightLeg = root.getChild("right_leg");
            leftLeg = root.getChild("left_leg");
            tail = root.getChild("tail");
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -7, -4, 8, 7, 7).texOffs(30, 0).addBox(-2.5F, -4, -6, 5, 4, 2)
                    .texOffs(46, 0).addBox(-6, -6, -1.5F, 2, 3, 2).texOffs(46, 0).mirror().addBox(4, -6, -1.5F, 2, 3, 2).texOffs(56, 0).addBox(-1, -9.5F, -2, 2, 3, 3), PartPose.offset(0, 9, -3));
            root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-4.5F, -3, -3, 9, 12, 7), PartPose.offsetAndRotation(0, 10, -1, 0.45F, 0, 0));
            root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(34, 16).addBox(-3, -1.5F, -1.5F, 3, 16, 3), PartPose.offset(-4.5F, 10, -2));
            root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(34, 16).mirror().addBox(0, -1.5F, -1.5F, 3, 16, 3), PartPose.offset(4.5F, 10, -2));
            root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(48, 16).addBox(-1.5F, 0, -2, 3, 7, 4), PartPose.offset(-2.6F, 17, 3));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(48, 16).mirror().addBox(-1.5F, 0, -2, 3, 7, 4), PartPose.offset(2.6F, 17, 3));
            PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 40).addBox(-1, -1, 0, 2, 2, 9), PartPose.offset(0, 17, 5));
            tail.addOrReplaceChild("end", CubeListBuilder.create().texOffs(24, 40).addBox(-1, -7, -1, 2, 8, 2), PartPose.offset(0, 0, 9));
            return LayerDefinition.create(mesh, 64, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(IcyMonkey monkey, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            head.yRot = headYaw * Mth.DEG_TO_RAD;
            head.xRot = headPitch * Mth.DEG_TO_RAD;
            float step = Mth.cos(limbSwing * 0.6F) * 1.1F * limbSwingAmount, blow = Mth.sin(attackTime * Mth.PI) * 2.2F;
            boolean inTheAir = !monkey.onGround() && monkey.isCasting();
            rightArm.xRot = -0.25F + step - blow;
            leftArm.xRot = -0.25F - step - (inTheAir ? 2.4F : 0);
            rightLeg.xRot = inTheAir ? -0.9F : -step;
            leftLeg.xRot = inTheAir ? -0.9F : step;
            rightArm.zRot = 0.1F;
            leftArm.zRot = -0.1F;
            tail.yRot = Mth.sin(age * 0.12F) * 0.4F;
            tail.xRot = 0.35F + Mth.sin(age * 0.07F) * 0.12F;
        }
    }

    // ---------------------------------------------------------------- the sorcerer
    static class SorcererRenderer extends BossRenderers.BossRenderer<FrozenSorcerer, LordRenderers.LordModel<FrozenSorcerer>> {
        private static final double DISTANCE = 1.8;
        private final BlockRenderDispatcher blocks;

        SorcererRenderer(EntityRendererProvider.Context c) {
            super(c, new LordRenderers.LordModel<>(c.bakeLayer(SORCERER), RenderType::entityCutoutNoCull), "frozen_sorcerer", 1.25F, 0.6F);
            addLayer(new ItemInHandLayer<>(this, c.getItemInHandRenderer()));
            this.blocks = c.getBlockRenderDispatcher();
        }

        /** The walls of the Ice Barrier turn around him; there are as many as are left. */
        @Override
        public void render(FrozenSorcerer boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(boss, yaw, partialTick, pose, buffer, light);
            for (int i = 0; i < boss.walls(); i++) {
                float angle = (boss.tickCount + partialTick) * 0.05F + i * Mth.TWO_PI / FrozenSorcerer.BARRIERS;
                pose.pushPose();
                pose.translate(Mth.cos(angle) * DISTANCE, 0.1, Mth.sin(angle) * DISTANCE);
                pose.mulPose(Axis.YP.rotation(-angle));
                pose.scale(0.22F, 2.7F, 1.6F);
                pose.translate(-0.5, 0, -0.5);
                blocks.renderSingleBlock((i % 2 == 0 ? Blocks.ICE : Blocks.LIGHT_BLUE_STAINED_GLASS).defaultBlockState(), pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }

    // ---------------------------------------------------------------- Vech
    /** A long cloak in the first life, wings in the second. */
    static class VechModel extends HumanoidModel<Vech> {
        private final ModelPart cloak, rightWing, leftWing;

        VechModel(ModelPart root) {
            super(root);
            cloak = body.getChild("cloak");
            rightWing = body.getChild("right_wing");
            leftWing = body.getChild("left_wing");
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            PartDefinition body = mesh.getRoot().getChild("body");
            body.addOrReplaceChild("cloak", CubeListBuilder.create().texOffs(64, 0).addBox(-6, 0, 0, 12, 21, 1), PartPose.offset(0, 0, 2.2F));
            body.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(92, 0).addBox(-5, -5, 2, 10, 6, 1), PartPose.ZERO);
            body.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(64, 24).addBox(-20, -7, 0, 20, 18, 1), PartPose.offset(-1.5F, 3, 2.5F));
            body.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(64, 24).mirror().addBox(0, -7, 0, 20, 18, 1), PartPose.offset(1.5F, 3, 2.5F));
            return LayerDefinition.create(mesh, 128, 64);
        }

        @Override
        public void setupAnim(Vech vech, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            boolean wings = vech.isSecondLife(), flying = vech.isFlying();
            super.setupAnim(vech, flying ? 0 : limbSwing, flying ? 0 : limbSwingAmount, age, headYaw, headPitch);
            cloak.visible = !wings;
            rightWing.visible = leftWing.visible = wings;
            cloak.xRot = 0.1F + limbSwingAmount * 0.7F + Mth.sin(age * 0.1F) * 0.04F;
            float beat = flying ? Mth.sin(age * 0.55F) * 0.75F : 1.05F + Mth.sin(age * 0.08F) * 0.05F;
            rightWing.yRot = beat;
            leftWing.yRot = -beat;
            if (flying) {
                rightLeg.xRot = leftLeg.xRot = 0.5F;
                rightArm.xRot = leftArm.xRot = 0.35F;
            } else if (vech.isCasting() && attackTime == 0) {
                rightArm.xRot = leftArm.xRot = -1.4F;
                rightArm.yRot = 0.5F;
                leftArm.yRot = -0.5F;
            }
        }
    }

    // ---------------------------------------------------------------- things in the air
    static class MissileRenderer extends EntityRenderer<IceMissile> {
        private static final RenderType CRYSTAL = RenderType.entityCutoutNoCull(Veilrealms.id("textures/entity/ice_crystal.png")), KNIFE = RenderType.entityCutoutNoCull(Veilrealms.id("textures/entity/snowy_knife.png"));
        private final BlockRenderDispatcher blocks;
        private final ItemRenderer items;

        MissileRenderer(EntityRendererProvider.Context c) {
            super(c);
            this.blocks = c.getBlockRenderDispatcher();
            this.items = c.getItemRenderer();
        }

        @Override
        public void render(IceMissile m, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            if (MissileLight.ice(m, partialTick, pose, buffer)) return;
            float age = m.tickCount + partialTick, size = m.size();
            pose.pushPose();
            pose.translate(0, size / 2, 0);
            switch (m.kind()) {
                case BANANA -> {
                    pose.mulPose(Axis.YP.rotationDegrees(age * 25));
                    pose.mulPose(Axis.ZP.rotationDegrees(age * 31));
                    items.renderStatic(ModItems.BANANA.get().getDefaultInstance(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffer, m.level(), m.getId());
                }
                case CRYSTAL, KNIFE -> {
                    Vec3 v = m.getDeltaMovement();
                    pose.mulPose(Axis.YP.rotation((float) Mth.atan2(v.x, v.z) - Mth.HALF_PI));
                    pose.mulPose(Axis.ZP.rotation((float) Mth.atan2(v.y, v.horizontalDistance())));
                    if (m.kind() == IceMissile.Kind.CRYSTAL) pose.mulPose(Axis.XP.rotationDegrees(age * 24));
                    VertexConsumer out = buffer.getBuffer(m.kind() == IceMissile.Kind.CRYSTAL ? CRYSTAL : KNIFE);
                    for (int i = 0; i < 2; i++) {
                        quad(out, pose.last(), 0.45F);
                        pose.mulPose(Axis.XP.rotationDegrees(90));
                    }
                }
                default -> {
                    if (m.kind() == IceMissile.Kind.ROCK) pose.mulPose(Axis.YP.rotationDegrees(m.getId() * 47 % 360));
                    else pose.mulPose(Axis.YP.rotation((float) Mth.atan2(m.getDeltaMovement().x, m.getDeltaMovement().z)));
                    pose.mulPose(Axis.XP.rotationDegrees(age * (m.kind() == IceMissile.Kind.ROCK ? 9 : 22)));
                    BlockState state = m.block();
                    // two cubes, turned against each other, look rounder than one
                    for (int i = 0; i < (m.kind() == IceMissile.Kind.ROCK ? 1 : 2); i++) {
                        pose.pushPose();
                        if (i == 1) pose.mulPose(Axis.of(new org.joml.Vector3f(1, 1, 0).normalize()).rotationDegrees(45));
                        pose.scale(size * 0.9F, size * 0.9F, size * 0.9F);
                        pose.translate(-0.5, -0.5, -0.5);
                        blocks.renderSingleBlock(state, pose, buffer, light, OverlayTexture.NO_OVERLAY);
                        pose.popPose();
                    }
                }
            }
            pose.popPose();
            super.render(m, yaw, partialTick, pose, buffer, light);
        }

        /** The tip of the picture is on its right side. */
        private static void quad(VertexConsumer out, PoseStack.Pose pose, float half) {
            for (int[] c : new int[][] {{0, 0}, {1, 0}, {1, 1}, {0, 1}}) {
                out.addVertex(pose, (c[0] * 2 - 1) * half, (c[1] * 2 - 1) * half, 0).setColor(-1).setUv(c[0], 1 - c[1]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
            }
        }

        @Override
        public ResourceLocation getTextureLocation(IceMissile m) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    static class SpikeRenderer extends EntityRenderer<IceSpike> {
        private final BlockRenderDispatcher blocks;

        SpikeRenderer(EntityRendererProvider.Context c) {
            super(c);
            this.blocks = c.getBlockRenderDispatcher();
        }

        /** Four blocks on top of each other, each thinner than the one below. */
        @Override
        public void render(IceSpike spike, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float up = spike.height(partialTick);
            if (up <= 0) return;
            MissileLight.spike(spike, up, partialTick, pose, buffer);
        }

        @Override
        public ResourceLocation getTextureLocation(IceSpike spike) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    private FrostBossClient() {}
}