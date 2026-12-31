package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.wild.Beast;
import com.veilrealms.entity.wild.BeastFriends;
import com.veilrealms.entity.wild.DragonBreed;
import com.veilrealms.entity.wild.DragonEgg;
import com.veilrealms.entity.wild.Drake;
import com.veilrealms.item.BeastJournalItem;
import com.veilrealms.item.BeastWhistleItem;
import com.veilrealms.item.DragonArmorItem;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

/** How animals, dragons and their eggs look, what their rider sees, and how the reins work. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class BeastClient {
    /** How much larger than they were drawn. */
    private static final Map<String, Float> SIZES = Map.of("highland_elk", 1.1F, "frost_mammoth", 1.3F, "void_ray", 1.4F, "sky_whale", 2F, "bounce_toad", 1.5F, "magpie", 0.85F);

    private static ModelLayerLocation layer(String name) {
        return new ModelLayerLocation(Veilrealms.id("beast/" + name), "main");
    }

    static String name(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
    }

    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        List<String> names = new ArrayList<>(ModEntities.beasts().stream().map(t -> t.getId().getPath()).toList());
        for (DragonBreed breed : DragonBreed.values()) names.add(breed.getSerializedName() + "_egg");
        for (String name : names) {
            var body = BeastModel.read(name);
            event.registerLayerDefinition(layer(name), () -> body);
        }
    }

    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (var type : ModEntities.beasts()) register(event, type.get());
        event.registerEntityRenderer(ModEntities.DRAGON_EGG.get(), EggRenderer::new);
    }

    private static <T extends Beast> void register(EntityRenderersEvent.RegisterRenderers event, EntityType<T> type) {
        event.registerEntityRenderer(type, context -> new BeastRenderer<>(context, name(type)));
    }

    /** Called once when the game starts. */
    static void items() {
        BeastJournalItem.open = () -> Minecraft.getInstance().setScreen(new BeastJournalScreen());
        ItemProperties.register(ModItems.BEAST_WHISTLE.get(), Veilrealms.id("full"), (stack, level, holder, seed) -> BeastWhistleItem.isFull(stack) ? 1 : 0);
    }

    // ---------------------------------------------------------------- the reins
    private static boolean sentBreath, sentFast;

    @SubscribeEvent
    static void reins(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof Beast beast) || beast.getControllingPassenger() != mc.player) {
            sentBreath = sentFast = false;
            return;
        }
        beast.reinsUp = mc.options.keyJump.isDown();
        beast.reinsDown = Keys.DESCEND.isDown();
        beast.reinsFast = mc.options.keySprint.isDown();
        boolean breath = Keys.BREATH.isDown();
        if (!(beast instanceof Drake) || breath == sentBreath && beast.reinsFast == sentFast) return;
        sentBreath = breath;
        sentFast = beast.reinsFast;
        PacketDistributor.sendToServer(new BeastFriends.Reins(sentBreath, sentFast));
    }

    // ---------------------------------------------------------------- what the rider sees
    private static final int[] BREATHS = {0x8EDB5A, 0xFF9A3C, 0xB06CFF, 0xDCE8FF, 0x7FD6FF, 0xFFE45C, 0x5CE6B4};

    /** One bar instead of up to thirty hearts, in the place of the food, which nobody needs while riding. */
    @SubscribeEvent
    static void hearts(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.VEHICLE_HEALTH) && Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() instanceof Beast) event.setCanceled(true);
    }

    static void overlay(GuiGraphics gui, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator() || !(mc.player.getVehicle() instanceof Beast beast)) return;
        int x = gui.guiWidth() / 2 + 10, w = 81, y = gui.guiHeight() - 39;
        if (beast instanceof Drake drake) {
            Ui.bar(gui, x, y, w, drake.breath() / 100F, BREATHS[drake.breed.ordinal()]);
            y -= 10;
        }
        Ui.bar(gui, x, y, w, beast.getHealth() / beast.getMaxHealth(), 0xE8503C);
        String life = Mth.ceil(beast.getHealth()) + "";
        gui.drawString(mc.font, life, x + w - mc.font.width(life), y - 9, 0xFFFFB3A6);
        // a long name starts further left than the bar
        String name = mc.font.plainSubstrByWidth(beast.getDisplayName().getString(), 130);
        gui.drawString(mc.font, name, Math.min(x, x + w - mc.font.width(life) - 5 - mc.font.width(name)), y - 9, 0xFFF4F8FF);
    }

    // ---------------------------------------------------------------- bodies
    static class BeastRenderer<T extends Beast> extends MobRenderer<T, BeastModel<T>> {
        private final ResourceLocation texture;
        private final float size;

        BeastRenderer(EntityRendererProvider.Context context, String name) {
            super(context, new BeastModel<>(context.bakeLayer(layer(name)), name), 0.5F);
            texture = Veilrealms.id("textures/entity/beast/" + name + ".png");
            size = name.endsWith("_dragon") ? Drake.SIZE : SIZES.getOrDefault(name, 1F);
            RenderType glow = RenderType.eyes(Veilrealms.id("textures/entity/beast/" + name + "_glow.png"));
            addLayer(new RenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, MultiBufferSource buffer, int light, T beast, float swing, float amount, float partialTick, float age, float yaw, float pitch) {
                    if (!beast.isInvisible()) getParentModel().renderToBuffer(pose, buffer.getBuffer(glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                }
            });
            if (name.endsWith("_dragon")) addLayer(new ArmorLayer<>(this, Veilrealms.id("textures/entity/beast/" + name + "_armor.png")));
        }

        @Override
        protected float getShadowRadius(T beast) {
            return Math.min(2, beast.getBbWidth() * 0.55F);
        }

        @Override
        protected void scale(T beast, PoseStack pose, float partialTick) {
            float s = size * beast.getAgeScale();
            pose.scale(s, s, s);
        }

        /** Dragons lean into their turns and point their nose where they fly. */
        @Override
        protected void setupRotations(T beast, PoseStack pose, float bob, float bodyYaw, float partialTick, float scale) {
            super.setupRotations(beast, pose, bob, bodyYaw, partialTick, scale);
            if (!(beast instanceof Drake)) return;
            float air = Mth.lerp(partialTick, beast.airO, beast.air);
            if (air <= 0) return;
            float middle = beast.getBbHeight() * 0.55F;
            pose.translate(0, middle, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(-Mth.lerp(partialTick, beast.bankO, beast.bank) * air));
            pose.mulPose(Axis.XP.rotationDegrees(-Mth.clamp(beast.getViewXRot(partialTick) * 0.55F, -28, 28) * air));
            pose.translate(0, -middle, 0);
        }

        @Override
        public ResourceLocation getTextureLocation(T beast) {
            return texture;
        }
    }

    private static class ArmorLayer<T extends Beast> extends RenderLayer<T, BeastModel<T>> {
        private final RenderType type;

        ArmorLayer(RenderLayerParent<T, BeastModel<T>> parent, ResourceLocation texture) {
            super(parent);
            type = RenderType.entityCutoutNoCull(texture);
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, T beast, float swing, float amount, float partialTick, float age, float yaw, float pitch) {
            if (beast.getBodyArmorItem().getItem() instanceof DragonArmorItem armor && !beast.isInvisible()) getParentModel().renderToBuffer(pose, buffer.getBuffer(type), light, OverlayTexture.NO_OVERLAY, armor.color);
        }
    }

    static class EggRenderer extends EntityRenderer<DragonEgg> {
        private final ModelPart[] bodies = new ModelPart[DragonBreed.values().length];

        EggRenderer(EntityRendererProvider.Context context) {
            super(context);
            shadowRadius = 0.35F;
            for (DragonBreed breed : DragonBreed.values()) bodies[breed.ordinal()] = context.bakeLayer(layer(breed.getSerializedName() + "_egg"));
        }

        @Override
        public void render(DragonEgg egg, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            super.render(egg, yaw, partialTick, pose, buffer, light);
            pose.pushPose();
            float age = egg.tickCount + partialTick;
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            // the closer to hatching, the more often and the harder it shakes
            float life = Math.max(0, egg.ready() - 40) / 60F, shake = Mth.sin(age * 0.11F) > 1 - life * 0.9F ? Mth.sin(age * 1.6F) * 9 * life : 0;
            pose.mulPose(Axis.ZP.rotationDegrees(shake));
            pose.scale(-1, -1, 1);
            pose.translate(0, -1.5F, 0);
            ModelPart body = bodies[egg.breed().ordinal()];
            ResourceLocation texture = getTextureLocation(egg);
            body.render(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY);
            int glow = (int) (150 + 70 * Mth.sin(age * 0.08F) + 35 * life);
            body.render(pose, buffer.getBuffer(RenderType.eyes(texture.withPath(p -> p.replace(".png", "_glow.png")))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF000000 | glow << 16 | glow << 8 | glow);
            pose.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(DragonEgg egg) {
            return Veilrealms.id("textures/entity/beast/" + egg.breed().getSerializedName() + "_egg.png");
        }
    }

    private BeastClient() {}
}