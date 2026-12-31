package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;

/** How the Frozen Underworld and its creatures look. */
final class FrozenClient {
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.RIMEBOUND.get(), c -> new Creature<>(c, "rimebound", ClientSetup.KNIGHT, 1.0F, false));
        event.registerEntityRenderer(ModEntities.FROST_WRAITH.get(), c -> new Creature<>(c, "frost_wraith", ClientSetup.SHADE, 1.0F, true));
        event.registerEntityRenderer(ModEntities.FROST_GIANT.get(), c -> new Creature<>(c, "frost_giant", ClientSetup.KNIGHT, 2.15F, false));
    }

    /** No sky at all, only the fog of the cavern, and light that does not depend on which way a wall faces. */
    static class Effects extends DimensionSpecialEffects {
        Effects() {
            super(Float.NaN, false, SkyType.NONE, false, true);
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
            return color.lerp(new Vec3(0.14, 0.045, 0.035), depth());
        }

        /** 0 in the frozen realm, 1 in the burning prison below it. */
        private static float depth() {
            return Mth.clamp((float) (36 - Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().y) / 25, 0, 1);
        }

        @Override
        public boolean isFoggyAt(int x, int y) {
            return false;
        }

        /** Without a sky the game lights every dark place like a torch would, and snow looks like sand. Here only real lamps are warm. */
        @Override
        public void adjustLightmapColors(ClientLevel level, float partialTicks, float skyDarken, float flicker, float skyLight, int block, int sky, Vector3f colors) {
            float lamp = block / 15F, deep = depth(), bright = Math.max(Mth.lerp(deep, 0.44F, 0.52F), (colors.x + colors.y + colors.z) / 3);
            Vector3f cold = new Vector3f(bright * 0.76F, bright * 0.98F, bright * 1.22F), ember = new Vector3f(bright * 1.18F, bright * 0.92F, bright * 0.84F);
            colors.lerp(cold.lerp(ember, deep), 1 - lamp * lamp * 0.6F);
        }
    }

    /** A human shape with glowing eyes, in any size. */
    static class Creature<T extends Mob> extends HumanoidMobRenderer<T, HumanoidModel<T>> {
        private final ResourceLocation texture;
        private final float scale;

        Creature(EntityRendererProvider.Context context, String name, ModelLayerLocation layer, float scale, boolean ghost) {
            super(context, ghost ? new HumanoidModel<>(context.bakeLayer(layer), RenderType::entityTranslucent) : new HumanoidModel<>(context.bakeLayer(layer)), 0.5F * scale);
            this.texture = Veilrealms.id("textures/entity/" + name + ".png");
            this.scale = scale;
            addLayer(new ClientSetup.GlowLayer<>(this, name + "_eyes"));
        }

        @Override
        protected void scale(T mob, PoseStack pose, float partialTick) {
            pose.scale(scale, scale, scale);
        }

        @Override
        public ResourceLocation getTextureLocation(T mob) {
            return texture;
        }
    }

    private FrozenClient() {}
}
