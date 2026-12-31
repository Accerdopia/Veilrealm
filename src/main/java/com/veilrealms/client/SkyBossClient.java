package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.entity.boss.BossEcho;
import com.veilrealms.entity.boss.DarkAngel;
import com.veilrealms.entity.boss.Dragoon;
import com.veilrealms.entity.boss.FallenOne;
import com.veilrealms.entity.boss.Ghastanious;
import com.veilrealms.entity.boss.HellThrall;
import com.veilrealms.entity.boss.PowerDevice;
import com.veilrealms.entity.boss.Sanctuary;
import com.veilrealms.entity.boss.StormCrystal;
import com.veilrealms.entity.boss.TornadoWitch;
import com.veilrealms.registry.ModEntities;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.GhastModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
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
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The four lesser bosses of the Sky Islands, their circles, storms, missiles and servants. */
final class SkyBossClient {
    private static final ModelLayerLocation WITCH = layer("tornado_witch"), INFERNO = layer("armageddon"), DRAGON = layer("dragoon"), ANGEL = layer("dark_angel");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Veilrealms.id(name), "main");
    }

    private static ResourceLocation texture(String name) {
        return Veilrealms.id("textures/" + name + ".png");
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(WITCH, () -> {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            PartDefinition root = mesh.getRoot();
            root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12, 0));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12, 0));
            root.getChild("body").addOrReplaceChild("robe", CubeListBuilder.create().texOffs(64, 16).addBox(-5, 0, -3, 10, 12, 6), PartPose.offset(0, 11, 0));
            PartDefinition hat = root.getChild("head").addOrReplaceChild("brim", CubeListBuilder.create().texOffs(64, 0).addBox(-7, 0, -7, 14, 1, 14), PartPose.offset(0, -8, 0));
            PartDefinition cone = hat.addOrReplaceChild("cone", CubeListBuilder.create().texOffs(0, 34).addBox(-4, -5, -4, 8, 5, 8), PartPose.rotation(-0.06F, 0, 0.03F));
            PartDefinition tip = cone.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(32, 34).addBox(-2.5F, -5, -2.5F, 5, 5, 5), PartPose.offsetAndRotation(0, -4.6F, 0, -0.2F, 0, 0.1F));
            tip.addOrReplaceChild("end", CubeListBuilder.create().texOffs(52, 34).addBox(-1, -4, -1, 2, 4, 2), PartPose.offsetAndRotation(0, -4.4F, 0, -0.5F, 0, 0.2F));
            return LayerDefinition.create(mesh, 128, 64);
        });
        event.registerLayerDefinition(INFERNO, InfernoModel::createLayer);
        event.registerLayerDefinition(DRAGON, DragonModel::createLayer);
        event.registerLayerDefinition(ANGEL, AngelModel::createLayer);
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.TORNADO_WITCH.get(), c -> new BossRenderers.BossRenderer<TornadoWitch, LordRenderers.LordModel<TornadoWitch>>(c, new LordRenderers.LordModel<>(c.bakeLayer(WITCH), RenderType::entityCutoutNoCull), "tornado_witch", 1.2F, 0.6F));
        event.registerEntityRenderer(ModEntities.GHASTANIOUS.get(), GhastaniousRenderer::new);
        event.registerEntityRenderer(ModEntities.DRAGOON.get(), c -> new BossRenderers.BossRenderer<Dragoon, DragonModel<Dragoon>>(c, new DragonModel<>(c.bakeLayer(DRAGON)), "dragoon", 2.3F, 2.2F));
        event.registerEntityRenderer(ModEntities.DARK_ANGEL.get(), DarkAngelRenderer::new);
        event.registerEntityRenderer(ModEntities.FALLEN_ONE.get(), c -> new FrozenClient.Creature<FallenOne>(c, "fallen_one", ClientSetup.SHADE, 1.0F, false));
        event.registerEntityRenderer(ModEntities.SANCTUARY.get(), SanctuaryRenderer::new);
        event.registerEntityRenderer(ModEntities.HELL_THRALL.get(), c -> new FrozenClient.Creature<HellThrall>(c, "hell_thrall", ClientSetup.SHADE, 1.0F, false));
        event.registerEntityRenderer(ModEntities.BOSS_ECHO.get(), EchoRenderer::new);
        event.registerEntityRenderer(ModEntities.POWER_DEVICE.get(), DeviceRenderer::new);
        event.registerEntityRenderer(ModEntities.STORM_CRYSTAL.get(), CrystalRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_CIRCLE.get(), SignRenderer::new);
        event.registerEntityRenderer(ModEntities.SKY_MISSILE.get(), MissileLight.SkyRenderer::new);
    }

    // ---------------------------------------------------------------- Ghastanious and ARMAGEDDON
    /** Two bodies, two renderers: which one draws depends on what he is right now. */
    static class GhastaniousRenderer extends EntityRenderer<Ghastanious> {
        private final EntityRenderer<Ghastanious> ghast, man;

        GhastaniousRenderer(EntityRendererProvider.Context c) {
            super(c);
            this.ghast = new BossRenderers.BossRenderer<Ghastanious, GhastModel<Ghastanious>>(c, new GhastModel<>(c.bakeLayer(ModelLayers.GHAST)), "ghastanious", 3.7F, 1.8F);
            var human = new BossRenderers.BossRenderer<Ghastanious, InfernoModel<Ghastanious>>(c, new InfernoModel<>(c.bakeLayer(INFERNO), false), "armageddon", 1.25F, 0.6F);
            human.addLayer(new ItemInHandLayer<>(human, c.getItemInHandRenderer()));
            this.man = human;
            this.shadowRadius = 1;
        }

        private EntityRenderer<Ghastanious> body(Ghastanious boss) {
            return boss.isArmageddon() ? man : ghast;
        }

        @Override
        public void render(Ghastanious boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            body(boss).render(boss, yaw, partialTick, pose, buffer, light);
            if (!boss.isShielded() || boss.isInvisible() || EncyclopediaScreen.isPicture(boss)) return;
            float age = boss.tickCount + partialTick;
            SignRenderer.shield(pose, buffer, 1.7, 3.5F + 0.08F * Mth.sin(age * 0.15F), 0xFF8A2A, 1);
        }

        @Override
        public ResourceLocation getTextureLocation(Ghastanious boss) {
            return body(boss).getTextureLocation(boss);
        }
    }

    /** A burning man with horns and a cloak, who leans into his charges. */
    static class InfernoModel<T extends Mob> extends HumanoidModel<T> {
        private final ModelPart cloak;

        InfernoModel(ModelPart root, boolean ghost) {
            super(root, ghost ? RenderType::entityTranslucent : RenderType::entityCutoutNoCull);
            cloak = body.getChild("cloak");
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            PartDefinition head = mesh.getRoot().getChild("head");
            head.addOrReplaceChild("right_horn", CubeListBuilder.create().texOffs(96, 0).addBox(-1, -7, -1, 2, 7, 2), PartPose.offsetAndRotation(-3.5F, -7, -1, -0.3F, 0, -0.45F));
            head.addOrReplaceChild("left_horn", CubeListBuilder.create().texOffs(96, 0).mirror().addBox(-1, -7, -1, 2, 7, 2), PartPose.offsetAndRotation(3.5F, -7, -1, -0.3F, 0, 0.45F));
            mesh.getRoot().getChild("body").addOrReplaceChild("cloak", CubeListBuilder.create().texOffs(64, 0).addBox(-6, 0, 0, 12, 20, 1), PartPose.offset(0, 0, 2.2F));
            return LayerDefinition.create(mesh, 128, 64);
        }

        @Override
        public void setupAnim(T mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(mob, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            boolean charging = mob.getDeltaMovement().horizontalDistanceSqr() > 0.4;
            cloak.xRot = charging ? 1.35F : 0.1F + limbSwingAmount * 0.6F + Mth.sin(age * 0.15F) * 0.06F;
            if (charging) {
                rightArm.xRot = -1.55F;
                rightArm.yRot = -0.2F;
                leftArm.xRot = 0.9F;
            }
        }
    }

    // ---------------------------------------------------------------- the Dark Angel
    /** His shield gets thinner with every sanctuary that is saved. */
    static class DarkAngelRenderer extends BossRenderers.BossRenderer<DarkAngel, AngelModel<DarkAngel>> {
        DarkAngelRenderer(EntityRendererProvider.Context c) {
            super(c, new AngelModel<>(c.bakeLayer(ANGEL), false), "dark_angel", 1.3F, 0.6F);
        }

        @Override
        public void render(DarkAngel boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(boss, yaw, partialTick, pose, buffer, light);
            if (boss.shield() == 0 || boss.isInvisible() || EncyclopediaScreen.isPicture(boss)) return;
            float age = boss.tickCount + partialTick;
            SignRenderer.shield(pose, buffer, 1.5, 2.1F + 0.05F * Mth.sin(age * 0.15F), 0x9A4BFF, 0.25F + 0.25F * boss.shield());
        }
    }

    /** A pillar with a floating light: pale while it waits, golden under attack, green once saved, dark when it has fallen. */
    static class SanctuaryRenderer extends EntityRenderer<Sanctuary> {
        private final BlockRenderDispatcher blocks;

        SanctuaryRenderer(EntityRendererProvider.Context c) {
            super(c);
            this.blocks = c.getBlockRenderDispatcher();
            this.shadowRadius = 0.8F;
        }

        @Override
        public boolean shouldRender(Sanctuary shrine, Frustum frustum, double x, double y, double z) {
            return true;
        }

        @Override
        public void render(Sanctuary shrine, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            Sanctuary.State state = shrine.state();
            boolean broken = state == Sanctuary.State.BROKEN;
            float age = shrine.tickCount + partialTick;
            int overlay = OverlayTexture.pack(0, shrine.hurtTime > 0);
            DeviceRenderer.block(blocks, pose, buffer, broken ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS : Blocks.CHISELED_QUARTZ_BLOCK, 0, 1.6F, 0.3F, 0, light, overlay);
            DeviceRenderer.block(blocks, pose, buffer, broken ? Blocks.BASALT : Blocks.QUARTZ_PILLAR, 0.3F, 0.8F, broken ? 0.5F : 1, 0, light, overlay);
            if (broken) return;
            DeviceRenderer.block(blocks, pose, buffer, Blocks.CHISELED_QUARTZ_BLOCK, 1.3F, 1.1F, 0.2F, 0, light, overlay);
            boolean attacked = state == Sanctuary.State.ATTACKED, saved = state == Sanctuary.State.SAVED;
            DeviceRenderer.block(blocks, pose, buffer, saved ? Blocks.EMERALD_BLOCK : attacked ? Blocks.GOLD_BLOCK : Blocks.WHITE_STAINED_GLASS, 1.75F + 0.08F * Mth.sin(age * 0.1F), 0.5F, 0.5F, age * (attacked ? 9 : 2), LightTexture.FULL_BRIGHT, overlay);
            if (attacked || saved) SignRenderer.beam(pose, buffer, saved ? 0xFF6BFF9A : 0xFFFFD75A, saved ? 0.1F : 0.28F);
        }

        @Override
        public ResourceLocation getTextureLocation(Sanctuary shrine) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    /** Three pairs of wings; the small ones only show in the Final Seraph. */
    static class AngelModel<T extends Mob> extends HumanoidModel<T> {
        private static final String[] PAIRS = {"middle", "upper", "lower"};
        private final ModelPart robe, halo;
        private final ModelPart[] right = new ModelPart[3], left = new ModelPart[3];

        AngelModel(ModelPart root, boolean ghost) {
            super(root, ghost ? RenderType::entityTranslucent : RenderType::entityCutoutNoCull);
            robe = body.getChild("robe");
            halo = head.getChild("halo");
            for (int i = 0; i < 3; i++) {
                right[i] = body.getChild("right_" + PAIRS[i]);
                left[i] = body.getChild("left_" + PAIRS[i]);
            }
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            PartDefinition root = mesh.getRoot(), body = root.getChild("body");
            root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12, 0));
            root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12, 0));
            body.addOrReplaceChild("robe", CubeListBuilder.create().texOffs(64, 0).addBox(-5, 0, -3, 10, 12, 6), PartPose.offset(0, 11, 0));
            root.getChild("head").addOrReplaceChild("halo", CubeListBuilder.create().texOffs(0, 36).addBox(-7, 0, -7, 14, 0, 14), PartPose.offsetAndRotation(0, -11, 1, 0.15F, 0, 0));
            for (int i = 0; i < 3; i++) {
                float y = 3 + (i == 1 ? -1.5F : i == 2 ? 4 : 0), z = 2.4F + i * 0.15F;
                body.addOrReplaceChild("right_" + PAIRS[i], CubeListBuilder.create().texOffs(64, 24).addBox(-26, -9, 0, 26, 22, 0), PartPose.offset(-1.5F, y, z));
                body.addOrReplaceChild("left_" + PAIRS[i], CubeListBuilder.create().texOffs(64, 24).mirror().addBox(0, -9, 0, 26, 22, 0), PartPose.offset(1.5F, y, z));
            }
            return LayerDefinition.create(mesh, 128, 64);
        }

        @Override
        public void setupAnim(T mob, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(mob, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            boolean six = mob instanceof DarkAngel angel && angel.hasSixWings(), spread = six || mob instanceof DarkAngel a && a.isSpread() || mob instanceof BossEcho;
            robe.xRot = 0.08F + limbSwingAmount * 0.4F + Mth.sin(age * 0.1F) * 0.04F;
            halo.yRot = age * 0.04F;
            float beat = spread ? 0.12F + Mth.sin(age * (six ? 0.18F : 0.3F)) * 0.22F : 1.0F + Mth.sin(age * 0.07F) * 0.06F;
            for (int i = 0; i < 3; i++) {
                right[i].visible = left[i].visible = i == 0 || six;
                right[i].yRot = beat + i * 0.08F;
                left[i].yRot = -right[i].yRot;
                right[i].zRot = i == 1 ? 0.75F : i == 2 ? -0.7F : 0.12F;
                left[i].zRot = -right[i].zRot;
            }
            if (six) {
                rightArm.zRot = 1.1F;
                leftArm.zRot = -1.1F;
                rightArm.xRot = leftArm.xRot = -0.3F;
            } else if (spread && attackTime == 0) {
                rightArm.xRot = leftArm.xRot = -1.5F;
                rightArm.yRot = 0.5F;
                leftArm.yRot = -0.5F;
            }
        }
    }

    // ---------------------------------------------------------------- copies
    static class EchoRenderer extends EntityRenderer<BossEcho> {
        private final Copy<InfernoModel<BossEcho>> inferno;
        private final Copy<AngelModel<BossEcho>> angel;

        EchoRenderer(EntityRendererProvider.Context c) {
            super(c);
            inferno = new Copy<>(c, new InfernoModel<>(c.bakeLayer(INFERNO), true), "armageddon_echo", 1.25F);
            inferno.addLayer(new ItemInHandLayer<>(inferno, c.getItemInHandRenderer()));
            angel = new Copy<>(c, new AngelModel<>(c.bakeLayer(ANGEL), true), "dark_angel_echo", 1.3F);
        }

        @Override
        public void render(BossEcho echo, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            (echo.isInferno() ? inferno : angel).render(echo, yaw, partialTick, pose, buffer, LightTexture.FULL_BRIGHT);
        }

        @Override
        public ResourceLocation getTextureLocation(BossEcho echo) {
            return (echo.isInferno() ? inferno : angel).getTextureLocation(echo);
        }
    }

    static class Copy<M extends EntityModel<BossEcho>> extends MobRenderer<BossEcho, M> {
        private final ResourceLocation texture;
        private final float scale;

        Copy(EntityRendererProvider.Context c, M model, String name, float scale) {
            super(c, model, 0);
            this.texture = texture("entity/" + name);
            this.scale = scale;
        }

        @Override
        protected void scale(BossEcho echo, PoseStack pose, float partialTick) {
            pose.scale(scale, scale, scale);
        }

        @Override
        public ResourceLocation getTextureLocation(BossEcho echo) {
            return texture;
        }
    }

    // ---------------------------------------------------------------- the machines of the crater
    static class DeviceRenderer extends EntityRenderer<PowerDevice> {
        private final BlockRenderDispatcher blocks;

        DeviceRenderer(EntityRendererProvider.Context c) {
            super(c);
            this.blocks = c.getBlockRenderDispatcher();
            this.shadowRadius = 0.7F;
        }

        /** Its light has to be seen from everywhere. */
        @Override
        public boolean shouldRender(PowerDevice device, Frustum frustum, double x, double y, double z) {
            return true;
        }

        @Override
        public void render(PowerDevice device, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            boolean on = device.isRunning();
            float age = device.tickCount + partialTick;
            block(blocks, pose, buffer, Blocks.POLISHED_BLACKSTONE, 0, 1.2F, 0.35F, 0, light, OverlayTexture.NO_OVERLAY);
            block(blocks, pose, buffer, Blocks.LODESTONE, 0.35F, 0.85F, 0.75F, 0, light, OverlayTexture.NO_OVERLAY);
            block(blocks, pose, buffer, on ? Blocks.EMERALD_BLOCK : Blocks.REDSTONE_BLOCK, 1.3F + 0.08F * Mth.sin(age * 0.12F), 0.42F, 0.42F, age * (on ? 14 : 3), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            SignRenderer.beam(pose, buffer, on ? 0xFF4CFF6A : 0xFFFF3A2A, 0.22F);
            super.render(device, yaw, partialTick, pose, buffer, light);
        }

        static void block(BlockRenderDispatcher blocks, PoseStack pose, MultiBufferSource buffer, net.minecraft.world.level.block.Block block, float y, float wide, float high, float turn, int light, int overlay) {
            pose.pushPose();
            pose.translate(0, y, 0);
            pose.mulPose(Axis.YP.rotationDegrees(turn));
            pose.scale(wide, high, wide);
            pose.translate(-0.5, 0, -0.5);
            blocks.renderSingleBlock(block.defaultBlockState(), pose, buffer, light, overlay);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(PowerDevice device) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    // ---------------------------------------------------------------- the crystals on the pillars
    static class CrystalRenderer extends EntityRenderer<StormCrystal> {
        private final BlockRenderDispatcher blocks;

        CrystalRenderer(EntityRendererProvider.Context c) {
            super(c);
            this.blocks = c.getBlockRenderDispatcher();
            this.shadowRadius = 0.8F;
        }

        @Override
        public boolean shouldRender(StormCrystal crystal, Frustum frustum, double x, double y, double z) {
            return true; // the beam can be in view while the crystal is not
        }

        @Override
        public void render(StormCrystal crystal, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float age = crystal.tickCount + partialTick, high = 1 + Mth.sin(age * 0.08F) * 0.15F;
            for (int i = 0; i < 2; i++) {
                pose.pushPose();
                pose.translate(0, high, 0);
                pose.mulPose(Axis.YP.rotationDegrees(age * (i == 0 ? 3 : -4)));
                pose.mulPose(Axis.ZP.rotationDegrees(45));
                pose.mulPose(Axis.XP.rotationDegrees(35.3F));
                float size = i == 0 ? 0.85F : 1.35F;
                pose.scale(size, size, size);
                pose.translate(-0.5, -0.5, -0.5);
                blocks.renderSingleBlock((i == 0 ? Blocks.AMETHYST_BLOCK : Blocks.PURPLE_STAINED_GLASS).defaultBlockState(), pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.pack(0, crystal.hurtTime > 0));
                pose.popPose();
            }
            for (Dragoon dragon : crystal.level().getEntitiesOfClass(Dragoon.class, crystal.getBoundingBox().inflate(64), Mob::isAlive)) {
                Arcane a = new Arcane(pose, buffer, crystal.getPosition(partialTick));
                Vec3 from = crystal.getPosition(partialTick).add(0, high, 0), to = dragon.getPosition(partialTick).add(0, 1.6, 0);
                a.strip(Arcane.BEAM, crystal.getId() & 127, from, to, 0.7F, 0xC77BFF, 0.9F);
                a.strip(Arcane.BOLT, crystal.getId() & 127, from, to, 0.9F, 0xE6B8FF, 0.6F);
                a.glow(from, 1.8F, 0xC77BFF, 0.8F);
            }
            super.render(crystal, yaw, partialTick, pose, buffer, light);
        }

        @Override
        public ResourceLocation getTextureLocation(StormCrystal crystal) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    private SkyBossClient() {}
}
