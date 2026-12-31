package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.Traveler;
import com.veilrealms.quest.Quest;
import com.veilrealms.quest.Quests;
import com.veilrealms.quest.TrialWorld;
import com.veilrealms.registry.ModEntities;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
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
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The seven travelers: one body, and for each world other clothes and luggage. */
final class TravelerClient {
    private static final Map<TrialWorld, ModelLayerLocation> LAYERS = new EnumMap<>(TrialWorld.class);

    static {
        for (TrialWorld w : TrialWorld.values()) LAYERS.put(w, new ModelLayerLocation(Veilrealms.id("traveler_" + w.getSerializedName()), "main"));
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (TrialWorld w : TrialWorld.values()) event.registerLayerDefinition(LAYERS.get(w), () -> body(w));
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.TRAVELER.get(), Renderer::new);
    }

    /** Where things are on the texture: hat 0 64, its brim or second part 0 80, luggage 64 64, what is tied to it 64 88, coat 64 32, scarf 64 48. */
    private static LayerDefinition body(TrialWorld world) {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        PartDefinition root = mesh.getRoot(), head = root.getChild("head"), body = root.getChild("body");
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        CubeListBuilder pack = CubeListBuilder.create().texOffs(64, 64).addBox(-4, 0, 2.2F, 8, 9, 5);
        switch (world) {
            case OVERWORLD -> { // a straw hat, and a basket full of green
                head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 80).addBox(-7, -7, -7, 14, 1, 14).texOffs(0, 64).addBox(-4, -10, -4, 8, 3, 8), PartPose.rotation(-0.1F, 0, 0.04F));
                body.addOrReplaceChild("pack", pack.texOffs(64, 88).addBox(-3.5F, -2, 2.7F, 7, 2, 4), PartPose.ZERO);
                coat(body, 9);
            }
            case NETHER -> { // a helmet with a lamp, bars and a coil of rope
                head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 64).addBox(-4, -4, -4, 8, 4, 8, new CubeDeformation(0.7F)).texOffs(0, 80).addBox(-1.5F, -4, -6.2F, 3, 3, 2), PartPose.offset(0, -5, 0));
                body.addOrReplaceChild("pack", pack.texOffs(64, 88).addBox(-6, 8, 2.5F, 12, 3, 4), PartPose.ZERO);
            }
            case END -> { // a pointed hat and a long coat of night
                head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 80).addBox(-6, -7.5F, -6, 12, 1, 12).texOffs(0, 64).addBox(-3.5F, -11.5F, -3.5F, 7, 4, 7).texOffs(32, 64).addBox(-2.2F, -15.5F, -1.5F, 4, 4, 4).texOffs(48, 64).addBox(-1.2F, -18.5F, 0, 2, 3, 2), PartPose.rotation(-0.12F, 0, 0));
                coat(body, 12);
            }
            case MOONLIT -> { // a hood, and a bedroll across the back
                head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 64).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.8F)), PartPose.ZERO);
                body.addOrReplaceChild("pack", CubeListBuilder.create().texOffs(64, 88).addBox(-7, 1, 2.3F, 14, 4, 4), PartPose.ZERO);
                coat(body, 12);
            }
            case FROZEN -> { // furs, a scarf, a heavy pack with a rolled blanket on top
                head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 64).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.6F)).texOffs(0, 80).addBox(-5.5F, -9.5F, -5.2F, 11, 11, 3, new CubeDeformation(0.05F)), PartPose.ZERO);
                scarf(body);
                body.addOrReplaceChild("pack", pack.texOffs(64, 88).addBox(-6, -4, 2.8F, 12, 4, 4), PartPose.ZERO);
                coat(body, 7);
            }
            case SKY -> { // a leather cap with goggles, a long scarf, rolled sailcloth
                head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 64).addBox(-4, -8, -4, 8, 6, 8, new CubeDeformation(0.5F)).texOffs(0, 80).addBox(-3.5F, -7.2F, -5.4F, 7, 3, 2), PartPose.ZERO);
                scarf(body);
                body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(96, 48).addBox(-2, 0, 0, 4, 10, 1), PartPose.offsetAndRotation(2, 1, 2.6F, 0.35F, 0, -0.15F));
                body.addOrReplaceChild("pack", CubeListBuilder.create().texOffs(64, 88).addBox(-2, -3, 2.4F, 4, 14, 4), PartPose.rotation(0, 0, 0.5F));
            }
            case FUNGAL -> { // the cap of a mushroom, and a basket
                head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 80).addBox(-7, -8.5F, -7, 14, 3, 14).texOffs(0, 64).addBox(-4.5F, -11.5F, -4.5F, 9, 3, 9), PartPose.rotation(-0.08F, 0, -0.06F));
                body.addOrReplaceChild("pack", pack.texOffs(64, 88).addBox(-3.5F, -2, 2.7F, 7, 2, 4), PartPose.ZERO);
                coat(body, 8);
            }
        }
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void coat(PartDefinition body, int length) {
        body.addOrReplaceChild("coat", CubeListBuilder.create().texOffs(64, 32).addBox(-4.5F, 0, -2.5F, 9, length, 5, new CubeDeformation(0.15F)), PartPose.offset(0, 11, 0));
    }

    private static void scarf(PartDefinition body) {
        body.addOrReplaceChild("scarf", CubeListBuilder.create().texOffs(64, 48).addBox(-4.5F, -0.6F, -3, 9, 2.6F, 6, new CubeDeformation(0.2F)), PartPose.ZERO);
    }

    private static class Model extends HumanoidModel<Traveler> {
        private final ModelPart tail;

        Model(ModelPart root) {
            super(root, RenderType::entityCutoutNoCull);
            tail = body.hasChild("tail") ? body.getChild("tail") : null;
        }

        @Override
        public void setupAnim(Traveler who, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(who, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            if (tail != null) tail.xRot = 0.35F + Mth.sin(age * 0.12F) * 0.12F;
            if (!who.isAfraid()) return;
            // both arms over the head, and it trembles
            float shiver = Mth.sin(age * 1.7F) * 0.05F;
            rightArm.xRot = -2.75F + shiver;
            leftArm.xRot = -2.75F - shiver;
            rightArm.zRot = -0.5F;
            leftArm.zRot = 0.5F;
            head.xRot = 0.45F;
            head.zRot = shiver * 0.6F;
        }
    }

    static class Renderer extends HumanoidMobRenderer<Traveler, HumanoidModel<Traveler>> {
        private final Map<TrialWorld, Model> models = new EnumMap<>(TrialWorld.class);

        Renderer(EntityRendererProvider.Context context) {
            super(context, new Model(context.bakeLayer(LAYERS.get(TrialWorld.OVERWORLD))), 0.5F);
            for (TrialWorld w : TrialWorld.values()) models.put(w, new Model(context.bakeLayer(LAYERS.get(w))));
        }

        @Override
        public ResourceLocation getTextureLocation(Traveler who) {
            return Veilrealms.id("textures/entity/traveler_" + who.world().getSerializedName() + ".png");
        }

        @Override
        public void render(Traveler who, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            model = models.get(who.world());
            super.render(who, yaw, partialTick, pose, buffer, light);
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen instanceof QuestScreen || mc.options.hideGui || who.isAfraid() || who.distanceTo(mc.player) > 40) return;
            Quests quests = Quests.get(mc.player);
            boolean rescued = quests.done(Quest.of(who.world(), "rescue"));
            if (rescued && quests.done(Quest.of(who.world(), "bring"))) return;
            sign(rescued ? "?" : "!", who, partialTick, pose, buffer);
        }

        /** Somebody who has something to ask is marked with a sign over the head. */
        private void sign(String sign, Traveler who, float partialTick, PoseStack pose, MultiBufferSource buffer) {
            Font font = getFont();
            pose.pushPose();
            pose.translate(0, who.getBbHeight() + 1.05 + Mth.sin((who.tickCount + partialTick) * 0.1F) * 0.08, 0);
            pose.mulPose(entityRenderDispatcher.cameraOrientation());
            pose.scale(0.075F, -0.075F, 0.075F);
            float x = -font.width(sign) / 2F + 0.5F;
            font.drawInBatch8xOutline(net.minecraft.network.chat.Component.literal(sign).getVisualOrderText(), x, 0, 0xFFE066, 0x4A2A0A, pose.last().pose(), buffer, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    private TravelerClient() {}
}