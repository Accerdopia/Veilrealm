package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModItems;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The black wings on the back of whoever wears what the Dark Angel left behind. They move like an elytra. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class FallenWings {
    private static final ResourceLocation TEXTURE = Veilrealms.id("textures/entity/fallen_wings.png");

    @SubscribeEvent
    static void layers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) add(event.getSkin(skin), event.getEntityModels());
        add(event.getRenderer(EntityType.ARMOR_STAND), event.getEntityModels());
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void add(Object renderer, EntityModelSet models) {
        if (renderer instanceof LivingEntityRenderer living) living.addLayer(new Layer<>(living, models));
    }

    private static class Layer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        private final ElytraModel<T> wings;

        Layer(RenderLayerParent<T, M> parent, EntityModelSet models) {
            super(parent);
            wings = new ElytraModel<>(models.bakeLayer(ModelLayers.ELYTRA));
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, T who, float swing, float amount, float partialTick, float age, float yaw, float pitch) {
            var stack = who.getItemBySlot(EquipmentSlot.CHEST);
            if (!stack.is(ModItems.FALLEN_WINGS.get())) return;
            pose.pushPose();
            pose.translate(0, 0, 0.125F);
            getParentModel().copyPropertiesTo(wings);
            wings.setupAnim(who, swing, amount, age, yaw, pitch);
            wings.renderToBuffer(pose, ItemRenderer.getArmorFoilBuffer(buffer, RenderType.armorCutoutNoCull(TEXTURE), stack.hasFoil()), light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    private FallenWings() {}
}