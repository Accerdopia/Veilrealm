package com.veilrealms.client;

import static com.veilrealms.client.Arcane.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MoonBolt;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** A small moon. With the rank of the spell it becomes a comet, a full moon, an eclipse, a golden moon and at last a galaxy. */
public class MoonBoltRenderer extends EntityRenderer<MoonBolt> {
    private static final int SILVER = 0xC9D6FF, VIOLET = 0x8F7CFF, GOLD = 0xFFC95A;

    public MoonBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(MoonBolt bolt, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        Vec3 origin = bolt.getPosition(partialTick), at = origin.add(0, 0.2, 0), way = bolt.getDeltaMovement();
        Vec3 dir = way.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : way.normalize(), side = side(dir), up = side.cross(dir).normalize();
        Arcane a = new Arcane(pose, buffer, origin);
        int rank = bolt.rank(), seed = bolt.getId() & 127;
        float age = bolt.tickCount + partialTick, tail = Math.min(1.4F + rank * 1.0F, age * 1.7F);
        // light close to the eyes would hide what one aims at
        a.fade = Mth.clamp((float) (at.distanceTo(a.eye()) - 2) / 6, 0.15F, 1);
        a.circles = Mth.clamp((12 - age) / 5, 0, 1);
        Vec3 behind = at.subtract(dir.scale(tail));
        int main = rank == 3 ? VIOLET : rank == 4 ? GOLD : SILVER;
        a.glow(at, 0.9F + rank * 0.25F, main, 0.75F);
        a.strip(STREAM | (rank == 5 ? PRISM : 0), seed, at, behind, 0.26F + rank * 0.09F, main, 0.95F);
        switch (rank) {
            case 0 -> a.board(ORB, MOON, seed, at, 0.27F, 0, SILVER, 1);
            case 1 -> {
                a.board(ORB, MOON, seed, at, 0.34F, 0, SILVER, 1);
                a.spark(at, 0.9F, seed, SILVER, 0.8F);
            }
            case 2 -> {
                a.board(ORB, MOON, seed, at, 0.42F, 0, SILVER, 1);
                a.gate(SIGIL, 2, seed, at, dir, 0.95F, SILVER, 1);
            }
            case 3 -> {
                a.board(ORB, ECLIPSE, seed, at, 1.15F, 0, VIOLET, 1);
                a.gate(SIGIL, 3, seed, at.subtract(dir.scale(0.25)), dir, 1.15F, VIOLET, 0.9F);
                small(a, at, side, up, age, 2, 0.95, 0.17F, SILVER, seed);
            }
            case 4 -> {
                a.board(RAYS, 0, seed, at, 1.7F, 0, GOLD, 0.8F);
                a.board(ORB, MOON, seed, at, 0.52F, 0, GOLD, 1);
                a.gate(SIGIL, 4, seed, at.subtract(dir.scale(0.2)), dir, 1.5F, GOLD, 1);
                small(a, at, side, up, age, 4, 1.15, 0.18F, GOLD, seed);
                wound(a, at, dir, side, up, age, tail, 2, GOLD, 0);
            }
            case 5 -> {
                a.board(RAYS | PRISM, 0, seed, at, 2.6F, 0, SILVER, 0.9F);
                a.plane(GALAXY, 0, 0, seed, at, side.scale(1.9), dir.scale(1.2).add(up.scale(1.4)), 0x9FB4FF, 1);
                a.board(ORB, COSMOS, seed, at, 0.62F, 0, 0x9FB4FF, 1);
                a.gate(SIGIL | PRISM, 5, seed, at.subtract(dir.scale(0.5)), dir, 2, SILVER, 1);
                small(a, at, side, up, age, 6, 1.5, 0.2F, SILVER, seed);
                wound(a, at, dir, side, up, age, tail, 3, SILVER, PRISM);
                for (int i = 0; i < 16; i++) {
                    double t = i * 2.4 + age * 0.2, r = 0.2 + i * 0.035;
                    a.board(SPARK | PRISM, 0, i, at.subtract(dir.scale(Math.min(tail, i * 0.42))).add(side.scale(Math.cos(t) * r)).add(up.scale(Math.sin(t) * r)), 0.42F, 0, 0xFFFFFF, 1 - i / 18F);
                }
            }
            default -> {}
        }
        super.render(bolt, yaw, partialTick, pose, buffer, light);
    }

    /** Moons around the moon. */
    private static void small(Arcane a, Vec3 at, Vec3 side, Vec3 up, float age, int count, double r, float size, int color, int seed) {
        for (int i = 0; i < count; i++) {
            double t = age * 0.4 + i * Mth.TWO_PI / count;
            a.board(ORB, MOON, seed + i, at.add(side.scale(Math.cos(t) * r)).add(up.scale(Math.sin(t) * r)), size, 0, color, 1);
        }
    }

    /** Threads of light that wind around the tail. */
    private static void wound(Arcane a, Vec3 at, Vec3 dir, Vec3 side, Vec3 up, float age, float tail, int threads, int color, int prism) {
        for (int i = 0; i < threads; i++) {
            Vec3[] path = new Vec3[14];
            for (int k = 0; k < path.length; k++) {
                double p = k / 13.0, t = age * 0.5 - p * 6 + i * Mth.TWO_PI / threads, r = 0.55 * (1 - p * 0.6);
                path[k] = at.subtract(dir.scale(p * tail)).add(side.scale(Math.cos(t) * r)).add(up.scale(Math.sin(t) * r));
            }
            a.path(STREAM | prism, i * 9, path, 0.16F, 0.04F, color, 0.9F);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(MoonBolt bolt) {
        return Veilrealms.id("textures/entity/moon_bolt.png");
    }
}