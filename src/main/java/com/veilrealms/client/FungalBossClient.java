package com.veilrealms.client;

import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.WildCard;
import com.veilrealms.entity.boss.CurtainTrial;
import com.veilrealms.entity.boss.MagicBox;
import com.veilrealms.entity.boss.Magician;
import com.veilrealms.entity.boss.PhantomGhost;
import com.veilrealms.entity.boss.PhantomMatrix;
import com.veilrealms.entity.boss.ShadowShark;
import com.veilrealms.entity.boss.SharkFin;
import com.veilrealms.entity.boss.StageCurtain;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** The Magician and the Shadow Shark, and everything they bring along. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class FungalBossClient {
    private static final ModelLayerLocation MAGICIAN = layer("magician"), SHARK = layer("shadow_shark");

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Veilrealms.id(name), "main");
    }

    private static ResourceLocation texture(String name) {
        return Veilrealms.id("textures/entity/" + name + ".png");
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(MAGICIAN, () -> {
            MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
            PartDefinition head = mesh.getRoot().getChild("head");
            head.addOrReplaceChild("brim", CubeListBuilder.create().texOffs(64, 24).addBox(-7, -1, -7, 14, 1, 14), PartPose.offsetAndRotation(0, -7.4F, 0, -0.08F, 0, 0.1F))
                    .addOrReplaceChild("tube", CubeListBuilder.create().texOffs(0, 34).addBox(-4.5F, -11, -4.5F, 9, 11, 9), PartPose.offset(0, -0.5F, 0));
            mesh.getRoot().getChild("body").addOrReplaceChild("robe", CubeListBuilder.create().texOffs(64, 0).addBox(-7, 0, 0, 14, 21, 1), PartPose.offset(0, 0, 2.2F));
            return LayerDefinition.create(mesh, 128, 64);
        });
        event.registerLayerDefinition(SHARK, SharkModel::createLayer);
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.MAGICIAN.get(), MagicianRenderer::new);
        event.registerEntityRenderer(ModEntities.PHANTOM_GHOST.get(), GhostRenderer::new);
        event.registerEntityRenderer(ModEntities.PHANTOM_MATRIX.get(), MatrixRenderer::new);
        event.registerEntityRenderer(ModEntities.MAGIC_BOX.get(), BoxRenderer::new);
        event.registerEntityRenderer(ModEntities.STAGE_CURTAIN.get(), CurtainRenderer::new);
        event.registerEntityRenderer(ModEntities.WILD_CARD.get(), CardRenderer::new);
        event.registerEntityRenderer(ModEntities.SHADOW_SHARK.get(), SharkRenderer::new);
        event.registerEntityRenderer(ModEntities.SHARK_FIN.get(), FinRenderer::new);
    }

    private static void corner(PoseStack pose, VertexConsumer out, float x, float y, float z, float u, float v, int color, int light) {
        out.addVertex(pose.last(), x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), 0, 1, 0);
    }

    // ---------------------------------------------------------------- the Magician and his doubles
    /** While reality collapses, pieces of the stage float up around him. */
    static class MagicianRenderer extends BossRenderers.BossRenderer<Magician, LordRenderers.LordModel<Magician>> {
        private static final int PIECES = 46;
        private final BlockRenderDispatcher blocks;

        MagicianRenderer(EntityRendererProvider.Context c) {
            super(c, new LordRenderers.LordModel<>(c.bakeLayer(MAGICIAN), RenderType::entityCutoutNoCull), "magician", 1.15F, 0.5F);
            blocks = c.getBlockRenderDispatcher();
        }

        @Override
        public boolean shouldRender(Magician boss, Frustum frustum, double x, double y, double z) {
            return boss.collapsing() > 0 || super.shouldRender(boss, frustum, x, y, z);
        }

        @Override
        public void render(Magician boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(boss, yaw, partialTick, pose, buffer, light);
            if (boss.collapsing() <= 0) return;
            float time = boss.collapsing() + partialTick, grown = Mth.clamp(time / 40, 0, 1) * Mth.clamp((Magician.COLLAPSE_TIME - time) / 15, 0, 1);
            Vec3 at = boss.getPosition(partialTick);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int i = 0; i < PIECES; i++) {
                double a = i * 2.4, r = 3 + i % 9 * 2;
                float rise = (time * (0.05F + i % 5 * 0.012F) + i * 1.7F) % 12, size = (0.5F + i % 4 * 0.22F) * grown * Mth.clamp((12 - rise) / 3, 0, 1);
                if (size <= 0) continue;
                double x = at.x + Math.cos(a + time * 0.004) * r, z = at.z + Math.sin(a + time * 0.004) * r;
                p.set(x, at.y - 7, z); // the floor below that piece
                for (int k = 0; k < 6 && boss.level().getBlockState(p).isAir(); k++) p.move(0, -1, 0);
                BlockState floor = boss.level().getBlockState(p);
                if (floor.getRenderShape() != RenderShape.MODEL || !floor.isSolid()) continue;
                pose.pushPose();
                pose.translate(x - at.x, p.getY() + 1 + rise - at.y, z - at.z);
                pose.mulPose(Axis.YP.rotationDegrees(time * 3 + i * 40));
                pose.mulPose(Axis.XP.rotationDegrees(time * 2 + i * 70));
                pose.scale(size, size, size);
                pose.translate(-0.5, -0.5, -0.5);
                blocks.renderSingleBlock(floor, pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }

    /** Pale and half transparent; a double cannot be told from the real one. */
    static class GhostRenderer extends MobRenderer<PhantomGhost, LordRenderers.LordModel<PhantomGhost>> {
        private static final ResourceLocation GHOST = texture("phantom_ghost"), DOUBLE = texture("magician");

        GhostRenderer(EntityRendererProvider.Context c) {
            super(c, new LordRenderers.LordModel<>(c.bakeLayer(MAGICIAN), RenderType::entityTranslucent), 0.4F);
            addLayer(new ClientSetup.GlowLayer<>(this, "magician_eyes"));
        }

        @Override
        protected void scale(PhantomGhost ghost, PoseStack pose, float partialTick) {
            pose.scale(1.15F, 1.15F, 1.15F);
        }

        @Override
        protected boolean shouldShowName(PhantomGhost ghost) {
            return false;
        }

        @Override
        public ResourceLocation getTextureLocation(PhantomGhost ghost) {
            return ghost.isDouble() ? DOUBLE : GHOST;
        }
    }

    // ---------------------------------------------------------------- Phantom Matrix
    /** A gate of dark stone, and in it signs that run down like rain. */
    static class MatrixRenderer extends EntityRenderer<PhantomMatrix> {
        private static final ResourceLocation SIGNS = texture("matrix");
        private final BlockRenderDispatcher blocks;

        MatrixRenderer(EntityRendererProvider.Context c) {
            super(c);
            blocks = c.getBlockRenderDispatcher();
            shadowRadius = 1;
        }

        @Override
        public void render(PhantomMatrix matrix, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float age = matrix.tickCount + partialTick, whole = matrix.getHealth() / matrix.getMaxHealth();
            int overlay = OverlayTexture.pack(0, matrix.hurtTime > 0);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-matrix.getYRot()));
            SkyBossClient.DeviceRenderer.block(blocks, pose, buffer, Blocks.CRYING_OBSIDIAN, 0, 2.7F, 0.2F, 0, light, overlay);
            for (int side : new int[] {-1, 1}) {
                pose.pushPose();
                pose.translate(side * 1.3, 0, 0);
                SkyBossClient.DeviceRenderer.block(blocks, pose, buffer, Blocks.PURPUR_PILLAR, 0.2F, 0.3F, 3, 0, LightTexture.FULL_BRIGHT, overlay);
                pose.popPose();
            }
            VertexConsumer out = buffer.getBuffer(RenderType.entityTranslucentEmissive(SIGNS));
            for (int i = 0; i < 2; i++) { // two layers that run at different speeds
                float z = i == 0 ? -0.06F : 0.06F, run = -age * (i == 0 ? 0.02F : 0.034F) % 1;
                int color = matrix.hurtTime > 0 ? 0xFFFF6A6A : i == 0 ? 0xFF8A5CFF : (int) (120 + 110 * whole) << 24 | 0xE58CFF;
                corner(pose, out, -1.2F, 0.2F, z, 0, run + 1.3F, color, LightTexture.FULL_BRIGHT);
                corner(pose, out, 1.2F, 0.2F, z, 1, run + 1.3F, color, LightTexture.FULL_BRIGHT);
                corner(pose, out, 1.2F, 3.1F, z, 1, run, color, LightTexture.FULL_BRIGHT);
                corner(pose, out, -1.2F, 3.1F, z, 0, run, color, LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
            super.render(matrix, yaw, partialTick, pose, buffer, light);
        }

        @Override
        protected boolean shouldShowName(PhantomMatrix matrix) {
            return false;
        }

        @Override
        public ResourceLocation getTextureLocation(PhantomMatrix matrix) {
            return SIGNS;
        }
    }

    // ---------------------------------------------------------------- Curtain Call
    private static int contentColor(MagicBox.Content content) {
        return switch (content) {
            case DEATH -> 0xFFFF2A2A;
            case ILLUSION -> 0xFF9A6BFF;
            case REBIRTH -> 0xFF5CFF7A;
        };
    }

    /** From afar the picture above the box changes all the time and means nothing. Close up it opens a little, and light of the right colour comes out. */
    static class BoxRenderer extends EntityRenderer<MagicBox> {
        private static final ItemStack[] PICTURES = {new ItemStack(Items.WITHER_SKELETON_SKULL), new ItemStack(Items.ENDER_EYE), new ItemStack(Items.TOTEM_OF_UNDYING)};
        private final BlockRenderDispatcher blocks;
        private final ItemRenderer items;

        BoxRenderer(EntityRendererProvider.Context c) {
            super(c);
            blocks = c.getBlockRenderDispatcher();
            items = c.getItemRenderer();
            shadowRadius = 0.9F;
        }

        @Override
        public boolean shouldRender(MagicBox box, Frustum frustum, double x, double y, double z) {
            return true;
        }

        @Override
        public void render(MagicBox box, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float age = box.tickCount + partialTick, broken = 1 - box.whole();
            MagicBox.Content shown = box.shown();
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(age * 1.7F) * broken * 7));
            block(pose, buffer, Blocks.GOLD_BLOCK, 0, 1.62F, 0.14F, light);
            block(pose, buffer, Blocks.PURPLE_CONCRETE, 0.14F, 1.5F, 0.85F, light);
            block(pose, buffer, Blocks.GOLD_BLOCK, 0.5F, 1.54F, 0.12F, light);
            float lid = shown == null ? 0.99F : 1.32F + 0.05F * Mth.sin(age * 0.3F);
            if (shown != null) block(pose, buffer, switch (shown) { case DEATH -> Blocks.REDSTONE_BLOCK; case ILLUSION -> Blocks.AMETHYST_BLOCK; case REBIRTH -> Blocks.EMERALD_BLOCK; }, 0.99F, 1.2F, 0.33F, LightTexture.FULL_BRIGHT);
            block(pose, buffer, Blocks.GOLD_BLOCK, lid, 1.62F, 0.1F, light);
            block(pose, buffer, Blocks.MAGENTA_CONCRETE, lid + 0.1F, 1.5F, 0.3F, light);
            pose.popPose();
            SignRenderer.beam(pose, buffer, shown == null ? 0xFFE8D8FF : contentColor(shown), shown == null ? 0.1F : 0.34F);
            pose.pushPose();
            pose.translate(0, 2.45 + 0.1 * Mth.sin(age * 0.12F), 0);
            pose.mulPose(Axis.YP.rotationDegrees(age * 5));
            float size = shown == null ? 1.1F : 1.9F;
            pose.scale(size, size, size);
            ItemStack picture = PICTURES[shown == null ? (int) (age / 7 + box.getId()) % 3 : shown.ordinal()];
            items.renderStatic(picture, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffer, box.level(), box.getId());
            pose.popPose();
            super.render(box, yaw, partialTick, pose, buffer, light);
        }

        private void block(PoseStack pose, MultiBufferSource buffer, Block block, float y, float wide, float high, int light) {
            SkyBossClient.DeviceRenderer.block(blocks, pose, buffer, block, y, wide, high, 0, light, OverlayTexture.NO_OVERLAY);
        }

        @Override
        public ResourceLocation getTextureLocation(MagicBox box) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    /** Violet cloth in deep folds. It comes down around the stage, and in the end it closes over the middle. */
    static class CurtainRenderer extends EntityRenderer<StageCurtain> {
        private static final ResourceLocation CLOTH = texture("stage_curtain");
        private static final int FOLDS = 72;
        private static final float HIGH = 15;

        CurtainRenderer(EntityRendererProvider.Context c) {
            super(c);
        }

        @Override
        public boolean shouldRender(StageCurtain curtain, Frustum frustum, double x, double y, double z) {
            return true;
        }

        @Override
        public void render(StageCurtain curtain, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float down = curtain.down(partialTick), closed = curtain.closed(partialTick), age = curtain.tickCount + partialTick;
            down = down * down * (3 - 2 * down);
            float radius = (float) CurtainTrial.RADIUS * (1 - closed * closed), bottom = HIGH * (1 - down);
            if (radius < 0.3F) return;
            VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(CLOTH));
            for (int i = 0; i < FOLDS; i++) {
                float a = Mth.TWO_PI * i / FOLDS, b = Mth.TWO_PI * (i + 1) / FOLDS;
                float ra = radius + fold(i, age), rb = radius + fold(i + 1, age);
                int shade = i % 2 == 0 ? 0xFFFFFFFF : 0xFFB8A8C8;
                corner(pose, out, Mth.cos(a) * ra, bottom, Mth.sin(a) * ra, 0, 1, shade, LightTexture.FULL_BRIGHT);
                corner(pose, out, Mth.cos(b) * rb, bottom, Mth.sin(b) * rb, 1, 1, shade, LightTexture.FULL_BRIGHT);
                corner(pose, out, Mth.cos(b) * radius, HIGH, Mth.sin(b) * radius, 1, 0, shade, LightTexture.FULL_BRIGHT);
                corner(pose, out, Mth.cos(a) * radius, HIGH, Mth.sin(a) * radius, 0, 0, shade, LightTexture.FULL_BRIGHT);
            }
        }

        private static float fold(int i, float age) {
            return (i % 2 == 0 ? 0.45F : -0.45F) + 0.15F * Mth.sin(age * 0.08F + i % FOLDS * 0.7F);
        }

        @Override
        public ResourceLocation getTextureLocation(StageCurtain curtain) {
            return CLOTH;
        }
    }

    /** A flat card that spins as it flies. */
    static class CardRenderer extends EntityRenderer<WildCard> {
        static final ResourceLocation[] FACES = {texture("card_damage"), texture("card_stun"), texture("card_heal")};
        static final ResourceLocation BACK = texture("card_back");
        private static final ResourceLocation GLOW = texture("black_hole");

        CardRenderer(EntityRendererProvider.Context c) {
            super(c);
        }

        @Override
        public void render(WildCard card, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float age = card.tickCount + partialTick;
            pose.pushPose();
            pose.translate(0, 0.3, 0);
            pose.pushPose();
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            pose.scale(1.9F, 1.9F, 1);
            LordRenderers.flat(pose, buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW)), 0xB0000000 | card.suit().color);
            pose.popPose();
            pose.mulPose(Axis.YP.rotationDegrees(age * 38));
            pose.mulPose(Axis.XP.rotationDegrees(25));
            draw(pose, buffer, FACES[card.suit().ordinal()], 0.8F, 1.15F);
            pose.popPose();
        }

        static void draw(PoseStack pose, MultiBufferSource buffer, ResourceLocation face, float wide, float high) {
            for (int i = 0; i < 2; i++) {
                VertexConsumer out = buffer.getBuffer(RenderType.entityCutout(i == 0 ? face : BACK));
                float s = i == 0 ? wide / 2 : -wide / 2;
                corner(pose, out, -s, -high / 2, 0, 0, 1, -1, LightTexture.FULL_BRIGHT);
                corner(pose, out, s, -high / 2, 0, 1, 1, -1, LightTexture.FULL_BRIGHT);
                corner(pose, out, s, high / 2, 0, 1, 0, -1, LightTexture.FULL_BRIGHT);
                corner(pose, out, -s, high / 2, 0, 0, 0, -1, LightTexture.FULL_BRIGHT);
            }
        }

        @Override
        public ResourceLocation getTextureLocation(WildCard card) {
            return BACK;
        }
    }

    // ---------------------------------------------------------------- the Shadow Shark
    static class SharkModel extends HierarchicalModel<ShadowShark> {
        private final ModelPart root, body, jaw, tail, end, rightFin, leftFin;
        final ModelPart dorsal;

        SharkModel(ModelPart root) {
            super(RenderType::entityCutoutNoCull);
            this.root = root;
            body = root.getChild("body");
            dorsal = body.getChild("dorsal");
            jaw = body.getChild("head").getChild("jaw");
            tail = body.getChild("tail");
            end = tail.getChild("end");
            rightFin = body.getChild("right_fin");
            leftFin = body.getChild("left_fin");
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition body = mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-6, -5, -9, 12, 10, 18), PartPose.offset(0, 18, 0));
            PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(60, 0).addBox(-5, -4, -10, 10, 7, 10), PartPose.offset(0, -0.5F, -9));
            head.addOrReplaceChild("snout", CubeListBuilder.create().texOffs(100, 0).addBox(-4, -2.5F, -6, 8, 4, 6), PartPose.offsetAndRotation(0, -0.5F, -10, 0.12F, 0, 0));
            head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(60, 18).addBox(-4, 0, -12, 8, 2, 12), PartPose.offset(0, 2.6F, -1));
            body.addOrReplaceChild("dorsal", CubeListBuilder.create().texOffs(104, 34).addBox(-1, -10, 0, 2, 11, 7), PartPose.offsetAndRotation(0, -4.5F, -3, -0.45F, 0, 0));
            body.addOrReplaceChild("right_fin", CubeListBuilder.create().texOffs(66, 34).addBox(-11, 0, 0, 11, 1, 6), PartPose.offsetAndRotation(-5.5F, 2.5F, -4, 0, 0.45F, -0.35F));
            body.addOrReplaceChild("left_fin", CubeListBuilder.create().texOffs(66, 34).mirror().addBox(0, 0, 0, 11, 1, 6), PartPose.offsetAndRotation(5.5F, 2.5F, -4, 0, -0.45F, 0.35F));
            PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 28).addBox(-4, -3.5F, 0, 8, 7, 12), PartPose.offset(0, -0.5F, 9));
            PartDefinition end = tail.addOrReplaceChild("end", CubeListBuilder.create().texOffs(40, 42).addBox(-2, -2, 0, 4, 4, 9), PartPose.offset(0, -0.5F, 12));
            end.addOrReplaceChild("upper", CubeListBuilder.create().texOffs(0, 47).addBox(-0.5F, -12, 0, 1, 12, 5), PartPose.offsetAndRotation(0, 0, 6, -0.6F, 0, 0));
            end.addOrReplaceChild("lower", CubeListBuilder.create().texOffs(14, 47).addBox(-0.5F, 0, 0, 1, 8, 4), PartPose.offsetAndRotation(0, 0, 6, 0.6F, 0, 0));
            return LayerDefinition.create(mesh, 128, 64);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(ShadowShark shark, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            boolean stranded = shark.move() == ShadowShark.Move.STRANDED, fast = shark.move() == ShadowShark.Move.RUSH || shark.isApex();
            float beat = Mth.sin(age * (fast ? 1.1F : stranded ? 0.7F : 0.35F));
            body.zRot = stranded ? 0.5F + beat * 0.12F : 0;
            tail.yRot = beat * 0.35F;
            end.yRot = Mth.sin(age * (fast ? 1.1F : stranded ? 0.7F : 0.35F) - 0.9F) * 0.5F;
            rightFin.zRot = -0.35F + beat * 0.08F;
            leftFin.zRot = 0.35F - beat * 0.08F;
            boolean bite = shark.move() == ShadowShark.Move.BITE || shark.move() == ShadowShark.Move.RUSH;
            jaw.xRot = bite ? 0.55F + 0.3F * Mth.sin(age * 0.6F) : 0.18F + 0.06F * Mth.sin(age * 0.1F);
            float climb = (float) (shark.getY() - shark.yo);
            body.xRot = Mth.clamp(-climb * 1.3F, -1.2F, 1.2F);
        }
    }

    /** As the Apex Predator it brings its own water: a dark surface over the whole arena. */
    static class SharkRenderer extends BossRenderers.BossRenderer<ShadowShark, SharkModel> {
        private static final int TILES = 14, TILE = 4;

        SharkRenderer(EntityRendererProvider.Context c) {
            super(c, new SharkModel(c.bakeLayer(SHARK)), "shadow_shark", 2.2F, 0);
        }

        @Override
        public boolean shouldRender(ShadowShark shark, Frustum frustum, double x, double y, double z) {
            return shark.isApex() || super.shouldRender(shark, frustum, x, y, z);
        }

        @Override
        public void render(ShadowShark shark, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(shark, yaw, partialTick, pose, buffer, light);
            if (!shark.isApex()) return;
            var water = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.withDefaultNamespace("block/water_still"));
            Vec3 eye = entityRenderDispatcher.camera.getPosition(), at = shark.getPosition(partialTick);
            float age = shark.tickCount + partialTick, high = (float) (shark.flood() - at.y) - (1 - flood) * 1.2F;
            double x0 = Math.floor(eye.x / TILE) * TILE - at.x, z0 = Math.floor(eye.z / TILE) * TILE - at.z;
            VertexConsumer out = buffer.getBuffer(RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS));
            for (int side = 0; side < 2; side++) for (int i = -TILES; i < TILES; i++) for (int k = -TILES; k < TILES; k++) for (int c = 0; c < 4; c++) {
                int n = side == 0 ? c : 3 - c; // seen from above and from below
                float dx = n == 2 || n == 3 ? TILE : 0, dz = n == 1 || n == 2 ? TILE : 0;
                float x = (float) (x0 + i * TILE + dx), z = (float) (z0 + k * TILE + dz);
                float wave = 0.07F * Mth.sin((float) (x + at.x) * 0.5F + age * 0.09F) + 0.05F * Mth.sin((float) (z + at.z) * 0.6F - age * 0.07F);
                corner(pose, out, x, high + wave, z, dx > 0 ? water.getU1() : water.getU0(), dz > 0 ? water.getV1() : water.getV0(), (int) (0xC8 * flood) << 24 | 0x14404A, LightTexture.FULL_BRIGHT);
            }
        }
    }

    /** The shape of a shark as seen from above, dark on the water, and its fin. */
    static class FinRenderer extends EntityRenderer<SharkFin> {
        private static final ResourceLocation SHADOW = texture("shark_shadow"), SKIN = texture("shadow_shark");
        private final ModelPart dorsal;

        FinRenderer(EntityRendererProvider.Context c) {
            super(c);
            dorsal = new SharkModel(c.bakeLayer(SHARK)).dorsal;
        }

        @Override
        public void render(SharkFin fin, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            float age = fin.tickCount + partialTick, shown = Math.min(1, age / 12);
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, fin.yRotO, fin.getYRot())));
            pose.pushPose();
            pose.translate(0, 0.14, 0);
            pose.mulPose(Axis.YP.rotationDegrees(Mth.sin(age * 0.4F) * 6));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(2.4F, 5.2F, 1);
            LordRenderers.flat(pose, buffer.getBuffer(RenderType.entityTranslucent(SHADOW)), (int) (210 * shown) << 24 | 0xFFFFFF);
            pose.popPose();
            // the model stands on its head and looks the other way
            pose.translate(0, -0.5 + 0.75 * shown, 0);
            pose.scale(-1.7F, -1.7F, 1.7F);
            pose.translate(0, 0.2, 0);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            dorsal.setPos(0, 0, 0);
            dorsal.render(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(SKIN)), LightTexture.pack(8, 8), OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(SharkFin fin) {
            return SHADOW;
        }
    }

    // ---------------------------------------------------------------- the dark water, and words on the screen
    private static float flood, floodBefore;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        floodBefore = flood;
        boolean apex = false;
        if (mc.level != null && mc.player != null) for (Entity e : mc.level.entitiesForRendering()) if (e instanceof ShadowShark shark && shark.isApex() && shark.isAlive() && shark.distanceTo(mc.player) < 80) apex = true;
        flood = Mth.clamp(flood + (apex ? 0.04F : -0.06F), 0, 1);
    }

    @SubscribeEvent
    static void fog(ViewportEvent.RenderFog event) {
        float now = Mth.lerp((float) event.getPartialTick(), floodBefore, flood);
        if (now <= 0) return;
        event.setNearPlaneDistance(Mth.lerp(now, event.getNearPlaneDistance(), 1));
        event.setFarPlaneDistance(Mth.lerp(now, Math.min(event.getFarPlaneDistance(), 160), 17));
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true); // or it would not be used
    }

    @SubscribeEvent
    static void color(ViewportEvent.ComputeFogColor event) {
        float now = Mth.lerp((float) event.getPartialTick(), floodBefore, flood);
        if (now <= 0) return;
        event.setRed(Mth.lerp(now, event.getRed(), 0.01F));
        event.setGreen(Mth.lerp(now, event.getGreen(), 0.05F));
        event.setBlue(Mth.lerp(now, event.getBlue(), 0.065F));
    }

    static void overlay(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator() || !mc.player.isAlive()) return;
        int w = gui.guiWidth(), h = gui.guiHeight();
        if (flood > 0) {
            int dark = (int) (flood * 190) << 24 | 0x031417;
            gui.fillGradient(0, 0, w, h / 3, dark, 0x00031417);
            gui.fillGradient(0, h - h / 3, w, h, 0x00031417, dark);
        }
        float beat = 0.18F * Mth.sin((mc.level.getGameTime() % 1000 + delta.getGameTimeDeltaPartialTick(false)) * 0.6F);
        if (mc.player.hasEffect(ModEffects.PREDATOR_MARK)) {
            ExileClient.big(gui, mc, Component.translatable("message.veilrealms.shark.prey"), w, 1.9F + beat, 0xFFFF3A3A);
            return;
        }
        MagicBox near = null;
        boolean game = false;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof MagicBox box) || box.distanceTo(mc.player) > 40) continue;
            game = true;
            if (box.shown() != null && box.distanceTo(mc.player) < 4.5F && (near == null || box.distanceTo(mc.player) < near.distanceTo(mc.player))) near = box;
        }
        if (near != null) ExileClient.big(gui, mc, Component.translatable("message.veilrealms.curtain.big_" + near.shown().name().toLowerCase(java.util.Locale.ROOT)), w, 2.3F + beat, contentColor(near.shown()));
        else if (game) ExileClient.big(gui, mc, Component.translatable("message.veilrealms.curtain.big"), w, 1.8F, 0xFFE0B0FF);
    }

    private FungalBossClient() {}
}
