package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.Hydra;
import com.veilrealms.registry.ModEntities;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The Hydra: one body, and up to seven necks that bend to wherever the heads are just now. */
final class HydraClient {
    private static final ModelLayerLocation BODY = new ModelLayerLocation(Veilrealms.id("hydra"), "main"), HEAD = new ModelLayerLocation(Veilrealms.id("hydra"), "head");

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(BODY, HydraModel::createLayer);
        event.registerLayerDefinition(HEAD, HydraClient::createHead);
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.HYDRA.get(), HydraRenderer::new);
    }

    // ---------------------------------------------------------------- the body
    static class HydraModel extends HierarchicalModel<Hydra> {
        private final ModelPart root, body;
        private final ModelPart[] legs = new ModelPart[4], tail = new ModelPart[5];

        HydraModel(ModelPart root) {
            this.root = root;
            body = root.getChild("body");
            for (int i = 0; i < 4; i++) legs[i] = root.getChild("leg" + i);
            ModelPart part = body;
            for (int i = 0; i < 5; i++) tail[i] = part = part.getChild("tail" + i);
        }

        static LayerDefinition createLayer() {
            MeshDefinition mesh = new MeshDefinition();
            PartDefinition root = mesh.getRoot();
            PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-13, -10, -17, 26, 20, 34).texOffs(124, 0).addBox(-11, -14, -15, 22, 6, 16), PartPose.offset(0, 7, 0));
            for (int i = 0; i < 4; i++) body.addOrReplaceChild("plate" + i, CubeListBuilder.create().texOffs(124, 24).addBox(-1, -6, -3, 2, 6, 6), PartPose.offsetAndRotation(0, i < 2 ? -13 : -9, -9 + i * 7.5F, -0.35F, 0, 0));
            int[][] size = {{16, 14, 0, 56}, {12, 11, 62, 56}, {9, 8, 116, 56}, {6, 5, 164, 56}, {3, 3, 206, 56}};
            PartDefinition last = body;
            for (int i = 0; i < 5; i++) {
                int wide = size[i][0], high = size[i][1], length = i == 4 ? 12 : 14;
                CubeListBuilder cubes = CubeListBuilder.create().texOffs(size[i][2], size[i][3]).addBox(-wide / 2F, -high / 2F, -1, wide, high, length);
                if (i < 4) cubes.texOffs(124, 24).addBox(-1, -high / 2F - 5 + i, 3, 2, 6, 6);
                else cubes.texOffs(142, 24).addBox(-0.5F, -6, 5, 1, 8, 10);
                last = last.addOrReplaceChild("tail" + i, cubes, PartPose.offset(0, i == 0 ? 2 : 0.6F, i == 0 ? 16 : 12.5F));
            }
            for (int i = 0; i < 4; i++) {
                int side = i % 2 == 0 ? -1 : 1;
                root.addOrReplaceChild("leg" + i, CubeListBuilder.create().texOffs(204, 0).addBox(-4, 0, -5, 8, 12, 10).texOffs(204, 24).addBox(-5, 9, -8, 10, 3, 4), PartPose.offsetAndRotation(side * 12, 12, i < 2 ? -11 : 11, 0, side * -0.25F, 0));
            }
            return LayerDefinition.create(mesh, 256, 128);
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Hydra hydra, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            root.getAllParts().forEach(ModelPart::resetPose);
            for (int i = 0; i < 4; i++) legs[i].xRot = Mth.cos(limbSwing * 0.5F + (i == 0 || i == 3 ? 0 : Mth.PI)) * 0.9F * limbSwingAmount;
            body.y += Mth.sin(age * 0.07F) * 0.5F;
            float t = hydra.moveTime(age - hydra.tickCount), sweep = hydra.move() == Hydra.Move.TAIL ? t < Hydra.TAIL_AT - 4 ? -Mth.clamp(t / 10, 0, 1) : Mth.lerp(Mth.clamp((t - Hydra.TAIL_AT + 4) / 7, 0, 1), -1, 1) * Mth.clamp((Hydra.TAIL_AT + 14 - t) / 8, 0, 1) : 0;
            for (int i = 0; i < 5; i++) {
                tail[i].yRot = Mth.sin(age * 0.06F - i * 0.7F) * 0.14F + sweep * 0.42F;
                tail[i].xRot = i == 0 ? -0.16F : i < 3 ? -0.03F : 0.12F;
            }
        }
    }

    // ---------------------------------------------------------------- one head, one piece of neck
    private static LayerDefinition createHead() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition skull = root.addOrReplaceChild("skull", CubeListBuilder.create().texOffs(0, 0).addBox(-6, -5, -8, 12, 8, 9).texOffs(44, 0).addBox(-5, -3, -17, 10, 5, 9)
                .texOffs(110, 0).addBox(-4.5F, 2, -16, 1, 4, 1).texOffs(110, 0).addBox(3.5F, 2, -16, 1, 4, 1).texOffs(110, 0).addBox(-4.5F, 2, -12, 1, 3, 1).texOffs(110, 0).addBox(3.5F, 2, -12, 1, 3, 1), PartPose.ZERO);
        skull.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 18).addBox(-5, 0, -14, 10, 3, 15), PartPose.offset(0, 2.4F, -1));
        for (int side : new int[] {-1, 1}) {
            skull.addOrReplaceChild(side < 0 ? "horn_right" : "horn_left", CubeListBuilder.create().texOffs(84, 0).addBox(-1, -1, 0, 2, 2, 10), PartPose.offsetAndRotation(side * 4, -4, -1, 0.55F, side * 0.35F, 0));
            skull.addOrReplaceChild(side < 0 ? "hood_right" : "hood_left", CubeListBuilder.create().texOffs(22, 38).mirror(side > 0).addBox(side < 0 ? -9 : 0, -5, 0, 9, 11, 1), PartPose.offsetAndRotation(side * 4.5F, 0, 0, 0, side * -0.5F, 0));
        }
        root.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(52, 18).addBox(-4.5F, -4.5F, -5, 9, 9, 10).texOffs(92, 14).addBox(-1, -7, -3, 2, 3, 5), PartPose.ZERO);
        root.addOrReplaceChild("wound", CubeListBuilder.create().texOffs(92, 24).addBox(-4, -4, -3, 8, 8, 3), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    static class HydraRenderer extends MobRenderer<Hydra, HydraModel> {
        private static final ResourceLocation SKIN = texture("hydra"), BREATH = texture("hydra_breath");
        private static final ResourceLocation[] HEADS = {texture("hydra_venom"), texture("hydra_ember"), texture("hydra_frost")};
        private static final RenderType[] EYES = {RenderType.eyes(texture("hydra_venom_eyes")), RenderType.eyes(texture("hydra_ember_eyes")), RenderType.eyes(texture("hydra_frost_eyes"))};
        private static final int PIECES = 11;
        private final ModelPart skull, jaw, neck, wound;

        private static ResourceLocation texture(String name) {
            return Veilrealms.id("textures/entity/" + name + ".png");
        }

        HydraRenderer(EntityRendererProvider.Context c) {
            super(c, new HydraModel(c.bakeLayer(BODY)), 2.4F);
            ModelPart root = c.bakeLayer(HEAD);
            skull = root.getChild("skull");
            jaw = skull.getChild("jaw");
            neck = root.getChild("neck");
            wound = root.getChild("wound");
        }

        @Override
        protected void scale(Hydra hydra, PoseStack pose, float partialTick) {
            pose.scale(1.9F, 1.9F, 1.9F);
        }

        /** It does not fall over: its heads sink to the ground. */
        @Override
        protected float getFlipDegrees(Hydra hydra) {
            return 0;
        }

        @Override
        public ResourceLocation getTextureLocation(Hydra hydra) {
            return SKIN;
        }

        @Override
        public void render(Hydra hydra, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            boolean picture = EncyclopediaScreen.isPicture(hydra);
            double sunk = picture ? 0 : hydra.sunk(hydra.moveTime(partialTick));
            if (sunk > 7.4) return;
            pose.pushPose();
            pose.translate(0, -sunk, 0);
            super.render(hydra, yaw, partialTick, pose, buffer, light);
            pose.popPose();
            float body = Mth.rotLerp(partialTick, hydra.yBodyRotO, hydra.yBodyRot), age = hydra.tickCount + partialTick;
            int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(hydra.hurtTime > 0 || hydra.deathTime > 0));
            for (int i = 0; i < Hydra.MOST; i++) {
                Hydra.State state = picture ? i < 5 ? Hydra.State.ALIVE : Hydra.State.GONE : hydra.state(i);
                if (state == Hydra.State.GONE) continue;
                Vec3 at = picture ? Hydra.rest(i, body, 0) : hydra.headAt(i, partialTick), look = picture ? at.add(Hydra.local(body, 0, -1.4, 8)) : hydra.headLook(i, partialTick);
                head(hydra, i, state, at, look, body, (float) sunk, age, partialTick, pose, buffer, light, overlay, picture);
            }
        }

        /** Turns the model so that what looks forwards in it looks along this way. */
        private static void along(PoseStack pose, Vec3 way) {
            pose.mulPose(Axis.YP.rotation((float) Mth.atan2(way.x, way.z)));
            pose.mulPose(Axis.XP.rotation((float) -Mth.atan2(way.y, way.horizontalDistance())));
        }

        private void head(Hydra hydra, int slot, Hydra.State state, Vec3 at, Vec3 look, float body, float sunk, float age, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay, boolean picture) {
            boolean alive = state == Hydra.State.ALIVE;
            int kind = Hydra.element(slot).ordinal(), color = state == Hydra.State.BURNED ? 0xFF4A3C38 : -1;
            Vec3 gaze = look.subtract(at), dir = gaze.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : gaze.normalize();
            double side = slot == 0 ? 0 : (slot % 2 == 1 ? -1 : 1) * (slot > 4 ? 0.45 : slot > 2 ? 1.15 : 0.75);
            Vec3 joint = at.subtract(dir.scale(alive ? 0.9 : 0)), root = Hydra.local(body, side, 2.3 - sunk, 1.3);
            Vec3 b = root.add(Hydra.local(body, side * 0.9, alive ? 2.4 : 0.8, 1.2)), c = joint.subtract(dir.scale(alive ? 2.1 : 0.8)).add(0, alive ? 0.7 : 0, 0);
            VertexConsumer skin = buffer.getBuffer(RenderType.entityCutoutNoCull(HEADS[kind]));
            Vec3 last = root;
            for (int i = 1; i <= PIECES; i++) {
                double t = i / (double) PIECES;
                Vec3 next = root.scale((1 - t) * (1 - t) * (1 - t)).add(b.scale(3 * t * (1 - t) * (1 - t))).add(c.scale(3 * t * t * (1 - t))).add(joint.scale(t * t * t)), step = next.subtract(last), middle = next.add(last).scale(0.5);
                float wide = Mth.lerp((float) t, 2.5F, alive ? 1.55F : 1.9F), length = (float) step.length() * 1.6F * 1.25F; // the piece is 10 pixels long
                pose.pushPose();
                pose.translate(middle.x, middle.y, middle.z);
                along(pose, step);
                pose.scale(wide, -wide, -length);
                neck.render(pose, skin, light, overlay, color);
                pose.popPose();
                last = next;
            }
            pose.pushPose();
            pose.translate(joint.x, joint.y, joint.z);
            along(pose, dir);
            if (alive) {
                float size = 1.9F;
                pose.scale(size, -size, -size);
                jaw.xRot = 0.1F + (picture ? 0.25F : hydra.jaw(slot, partialTick) * 0.75F) + Mth.sin(age * 0.09F + slot) * 0.04F;
                skull.render(pose, skin, light, overlay, color);
                skull.render(pose, buffer.getBuffer(EYES[kind]), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1);
            } else {
                float beat = state == Hydra.State.STUMP ? 1 + (hydra.isSwelling(slot) ? 0.22F : 0.05F) * Mth.sin(age * (hydra.isSwelling(slot) ? 1.1F : 0.3F)) : 0.9F, size = 2.1F * beat;
                pose.scale(size, -size, -size);
                wound.render(pose, skin, state == Hydra.State.STUMP ? LightTexture.FULL_BRIGHT : light, overlay, state == Hydra.State.STUMP ? -1 : 0xFF2A1A14);
            }
            pose.popPose();
            if (alive && !picture && hydra.isBreathing(slot)) MissileLight.breath(at.add(dir.scale(1.1)), look, Hydra.element(slot).color, age, pose, buffer);
        }

    }

    private HydraClient() {}
}
