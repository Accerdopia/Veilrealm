package com.veilrealms.client;

import static com.veilrealms.client.Arcane.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.phys.Vec3;

/** Lightning inside the realms is drawn with the light of the mod. Everywhere else it stays as it is. */
final class RealmLightningRenderer extends LightningBoltRenderer {
    RealmLightningRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(LightningBolt bolt, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        if (!bolt.level().dimension().location().getNamespace().equals(Veilrealms.MODID)) {
            super.render(bolt, yaw, partialTick, pose, buffer, light);
            return;
        }
        Arcane a = Arcane.here(pose, buffer);
        float age = bolt.tickCount + partialTick, weak = Mth.clamp(1.2F - age / 9, 0, 1);
        int seed = (int) (bolt.seed & 127);
        Vec3 foot = bolt.getPosition(partialTick), sky = foot.add(Math.sin(seed) * 6, 48, Math.cos(seed) * 6);
        for (int i = 0; i < 3; i++) a.strip(BOLT, seed + i * 13, sky, foot, 1.4F + i * 0.9F, i == 1 ? 0xC8B4FF : 0x9FC4FF, weak);
        a.glow(foot.add(0, 0.5, 0), 3.2F, 0x9FC4FF, weak);
        a.spark(foot.add(0, 0.6, 0), 2.2F, seed, 0xFFFFFF, weak);
        a.flat(WAVE, 0, ease(age / 9), seed, foot.add(0, 0.05, 0), 3.4F, 0, 0x9FC4FF, weak);
    }
}