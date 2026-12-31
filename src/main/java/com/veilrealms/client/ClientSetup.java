package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.accessory.AccessoryMenu;
import com.veilrealms.entity.GraveboundKnight;
import com.veilrealms.entity.Shade;
import com.veilrealms.registry.ModEntities;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid = Veilrealms.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    static final ModelLayerLocation SHADE = new ModelLayerLocation(Veilrealms.id("shade"), "main");
    static final ModelLayerLocation KNIGHT = new ModelLayerLocation(Veilrealms.id("gravebound_knight"), "main");
    static final ModelLayerLocation KING = new ModelLayerLocation(Veilrealms.id("hollow_king"), "main");

    @SubscribeEvent
    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SHADE, () -> LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0), 64, 64));
        event.registerLayerDefinition(KNIGHT, () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(0.3F), 0), 64, 64));
        event.registerLayerDefinition(KING, HollowKingModel::createLayer);
        BossRenderers.layers(event);
        LordRenderers.layers(event);
        FrostBossClient.layers(event);
        SkyClient.layers(event);
        FungalClient.layers(event);
        SkyBossClient.layers(event);
        FungalBossClient.layers(event);
        KnightClient.layers(event);
        HydraClient.layers(event);
        SemiClient.layers(event);
        TravelerClient.layers(event);
        AstraClient.layers(event);
        BeastClient.layers(event);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.LIGHTNING_BOLT, RealmLightningRenderer::new);
        event.registerEntityRenderer(ModEntities.SHADE.get(), ShadeRenderer::new);
        event.registerEntityRenderer(ModEntities.GRAVEBOUND_KNIGHT.get(), KnightRenderer::new);
        FrozenClient.renderers(event);
        FrostBossClient.renderers(event);
        SkyClient.renderers(event);
        FungalClient.renderers(event);
        SkyBossClient.renderers(event);
        FungalBossClient.renderers(event);
        KnightClient.renderers(event);
        HydraClient.renderers(event);
        SemiClient.renderers(event);
        TravelerClient.renderers(event);
        AstraClient.renderers(event);
        BeastClient.renderers(event);
        event.registerEntityRenderer(ModEntities.HOLLOW_KING.get(), HollowKingRenderer::new);
        event.registerEntityRenderer(ModEntities.MOON_BOLT.get(), MoonBoltRenderer::new);
        event.registerEntityRenderer(ModEntities.MOONFANG_ALPHA.get(), BossRenderers::moonfang);
        event.registerEntityRenderer(ModEntities.SILK_MATRON.get(), BossRenderers::matron);
        event.registerEntityRenderer(ModEntities.CRAG_COLOSSUS.get(), BossRenderers::colossus);
        event.registerEntityRenderer(ModEntities.PALE_SEER.get(), BossRenderers::seer);
        event.registerEntityRenderer(ModEntities.PANDEA.get(), LordRenderers::pandea);
        event.registerEntityRenderer(ModEntities.JENIVIA.get(), LordRenderers::jenivia);
        event.registerEntityRenderer(ModEntities.BABY_DRAGON.get(), LordRenderers.BabyRenderer::new);
        event.registerEntityRenderer(ModEntities.EXILE_CHAIN.get(), ExileClient.ChainRenderer::new);
        event.registerEntityRenderer(ModEntities.VOID.get(), LordRenderers.VoidRenderer::new);
        event.registerEntityRenderer(ModEntities.SHADOW_MASK.get(), TrialClient.MaskRenderer::new);
        event.registerEntityRenderer(ModEntities.VIGIL_LIGHT.get(), VigilClient.LightRenderer::new);
        event.registerEntityRenderer(ModEntities.NIGHT_STALKER.get(), VigilClient.StalkerRenderer::new);
        event.registerEntityRenderer(ModEntities.LOST_STAR.get(), TrialClient.StarRenderer::new);
        event.registerEntityRenderer(ModEntities.SHADOW_CLONE.get(), LordRenderers.CloneRenderer::new);
        event.registerEntityRenderer(ModEntities.REALM_CRYSTAL.get(), LordRenderers.CrystalRenderer::new);
    }

    @SubscribeEvent
    static void gui(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, Veilrealms.id("endless_blindness"), BlindnessOverlay::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, Veilrealms.id("magic"), MagicHud::render);
        event.registerAbove(VanillaGuiLayers.HOTBAR, Veilrealms.id("beast"), BeastClient::overlay);
        event.registerAbove(VanillaGuiLayers.HOTBAR, Veilrealms.id("veil_map"), MapHud::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, Veilrealms.id("force_warning"), ForceWarning::render);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, Veilrealms.id("exile_chains"), ExileClient::overlay);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, Veilrealms.id("lord_trials"), TrialClient::overlay);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, Veilrealms.id("last_light"), VigilClient::overlay);
        event.registerAbove(VanillaGuiLayers.BOSS_OVERLAY, Veilrealms.id("fungal_bosses"), FungalBossClient::overlay);
        event.registerBelow(VanillaGuiLayers.BOSS_OVERLAY, Veilrealms.id("astra"), AstraSky::overlay);
    }

    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(AccessoryMenu.TYPE.get(), AccessoryScreen::new);
        BeastClient.items();
        com.veilrealms.item.BossEncyclopediaItem.open = () -> net.minecraft.client.Minecraft.getInstance().setScreen(new EncyclopediaScreen());
    }

    @SubscribeEvent
    static void effects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(Veilrealms.id("moonlit"), new MoonlitEffects());
        event.register(Veilrealms.id("frozen"), new FrozenClient.Effects());
        event.register(Veilrealms.id("sky"), new SkyClient.Effects());
        event.register(Veilrealms.id("fungal"), new FungalClient.Effects());
    }

    /** Clear starry sky without clouds, and fog that stays blue instead of fading to black at night. */
    static class MoonlitEffects extends DimensionSpecialEffects {
        MoonlitEffects() {
            super(Float.NaN, true, SkyType.NORMAL, false, false);
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
            return color;
        }

        @Override
        public boolean isFoggyAt(int x, int y) {
            return false;
        }
    }

    /** Full-bright overlay for the parts of a mob that glow. */
    static class GlowLayer<T extends Mob, M extends EntityModel<T>> extends EyesLayer<T, M> {
        private final RenderType type;

        GlowLayer(RenderLayerParent<T, M> parent, String texture) {
            super(parent);
            this.type = RenderType.eyes(Veilrealms.id("textures/entity/" + texture + ".png"));
        }

        @Override
        public RenderType renderType() {
            return type;
        }

        /** Eyes would otherwise keep floating where an invisible boss stands. */
        @Override
        public void render(PoseStack pose, MultiBufferSource buffer, int light, T mob, float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
            if (!mob.isInvisible()) super.render(pose, buffer, light, mob, limbSwing, limbSwingAmount, partialTick, age, headYaw, headPitch);
        }
    }

    static class ShadeRenderer extends HumanoidMobRenderer<Shade, HumanoidModel<Shade>> {
        private static final ResourceLocation TEXTURE = Veilrealms.id("textures/entity/shade.png");

        ShadeRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(SHADE), RenderType::entityTranslucent), 0.3F);
            addLayer(new GlowLayer<>(this, "shade_eyes"));
        }

        @Override
        public ResourceLocation getTextureLocation(Shade entity) {
            return TEXTURE;
        }
    }

    static class KnightRenderer extends HumanoidMobRenderer<GraveboundKnight, HumanoidModel<GraveboundKnight>> {
        private static final ResourceLocation TEXTURE = Veilrealms.id("textures/entity/gravebound_knight.png");

        KnightRenderer(EntityRendererProvider.Context context) {
            super(context, new HumanoidModel<>(context.bakeLayer(KNIGHT)), 0.6F);
        }

        @Override
        protected void scale(GraveboundKnight entity, com.mojang.blaze3d.vertex.PoseStack pose, float partialTick) {
            pose.scale(1.08F, 1.08F, 1.08F);
        }

        @Override
        public ResourceLocation getTextureLocation(GraveboundKnight entity) {
            return TEXTURE;
        }
    }

    private ClientSetup() {}
}