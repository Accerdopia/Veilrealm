package com.veilrealms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** For pictures only: all magic circles next to each other on the ground around 3000, 500, small ones and large ones. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
public final class CircleGallery {
    public static boolean on;
    private static final int[] COLORS = {0x7FD6FF, 0x62E08A, 0xFFB648, 0xB070FF, 0xFFD25A, 0xFF7AD0, 0xFF3B3B, 0x9BE4FF, 0xC02BFF};

    @SubscribeEvent
    static void draw(RenderLevelStageEvent event) {
        if (!on || event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Vec3 eye = event.getCamera().getPosition();
        PoseStack pose = new PoseStack();
        pose.translate(-eye.x, -eye.y, -eye.z);
        var buffer = Minecraft.getInstance().renderBuffers().bufferSource();
        Arcane a = Arcane.here(pose, buffer);
        for (int i = 0; i < 9; i++) {
            Vec3 at = new Vec3(3000.5 + (i % 3 - 1) * 8, -59.94, 500.5 - (i / 3 - 1) * 8);
            a.dots(at, 4.6F, COLORS[i], 0.5F);
            a.flat(Arcane.SIGIL | (i == 5 ? Arcane.PRISM : 0), i, 0, 7 + i, at, 3.4F, 0, COLORS[i], 1);
            a.wall(at, 3.3F, 0.9F, COLORS[i], 0.8F);
            Vec3 far = at.add(40, 0, 0);
            a.flat(Arcane.SIGIL, i, 0.6F, 7 + i, far, i % 3 == 0 ? 1.2F : i % 3 == 1 ? 2 : 3.8F, 0, COLORS[i], 1);
        }
        buffer.endBatch();
    }
}