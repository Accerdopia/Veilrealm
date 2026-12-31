package com.veilrealms.client;

import static com.veilrealms.client.Arcane.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.veilrealms.entity.IceMissile;
import com.veilrealms.entity.IceSpike;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.entity.boss.ForsakenKnight;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/** Everything the bosses throw, and the breath of the Hydra. */
final class MissileLight {
    private static final int WHITE = 0xFFFFFF, ICE = 0x9FE4FF;

    static class SkyRenderer extends EntityRenderer<SkyMissile> {
        SkyRenderer(EntityRendererProvider.Context c) {
            super(c);
        }

        @Override
        public void render(SkyMissile m, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            Vec3 origin = m.getPosition(partialTick), at = origin.add(0, m.getBbHeight() / 2, 0), v = m.getDeltaMovement();
            boolean flies = v.lengthSqr() > 1.0E-4;
            Vec3 dir = flies ? v.normalize() : new Vec3(Math.sin(m.getId() * 1.7), -0.4, Math.cos(m.getId() * 1.7)).normalize(), side = side(dir), up = side.cross(dir).normalize();
            float age = m.tickCount + partialTick, tail = flies ? Math.min(age, 4) * (float) v.length() + 0.4F : 0;
            int seed = m.getId() * 13 & 127;
            Arcane a = new Arcane(pose, buffer, origin);
            switch (m.kind()) {
                case ORB -> {
                    a.glow(at, 1.5F, 0x9A4BFF, 0.7F);
                    if (flies) a.strip(STREAM, seed, at, at.subtract(dir.scale(tail)), 0.5F, 0x9A4BFF, 1);
                    a.board(ORB, ECLIPSE, seed, at, 0.85F + 0.05F * Mth.sin(age), 0, 0xB56BFF, 1);
                    a.strip(BOLT, seed, at.add(up.scale(0.55)), at.subtract(up.scale(0.55)), 0.4F, 0xD9A0FF, 0.8F);
                }
                case SPEAR -> {
                    a.glow(at, 1.5F, 0xFFD070, 0.7F);
                    a.strip(STREAM, seed, at.add(dir.scale(0.6)), at.subtract(dir.scale(tail + 1.4)), 0.42F, 0xFFC95A, 1);
                    a.upright(SWORD, 0, seed, at.subtract(dir.scale(1.5)), dir, 3, 0.75F, 0xFFD884, 1);
                    a.spark(at.add(dir.scale(1.4)), 0.7F, seed, WHITE, 1);
                }
                case FIREBALL -> {
                    a.glow(at, 1.7F, 0xFF7A22, 0.75F);
                    a.strip(STREAM, seed, at.add(dir.scale(0.2)), at.subtract(dir.scale(tail + 0.6)), 0.62F, 0xFF6A1A, 1);
                    a.strip(STREAM, seed + 9, at.add(dir.scale(0.2)), at.subtract(dir.scale(tail * 0.6 + 0.4)), 0.36F, 0xFFD070, 1);
                    a.board(ORB, SUN, seed, at, 0.85F, 0, 0xFF8A2A, 1);
                }
                case FEATHER, PLUME -> {
                    boolean plume = m.kind() == SkyMissile.Kind.PLUME; // seven at once start at the shooter's eyes: their light grows only on the way
                    a.glow(at, plume ? Math.min(0.7F, 0.1F + age * 0.08F) : 0.8F, 0x9A4BFF, plume ? 0.4F : 0.6F);
                    double trail = Math.min(1.6, age * 1.3 - 2.5);
                    if (plume && trail > 0.1) a.strip(STREAM, seed, at, at.subtract(dir.scale(trail)), 0.2F, 0xB98CFF, 0.8F); // from behind a feather is hardly seen
                    a.blade(FEATHER, 0, seed, at.subtract(dir.scale(0.6)), dir, side, 1.25F, 0.24F, 0x7A3BD0, 1);
                    a.blade(FEATHER, 0, seed, at.subtract(dir.scale(0.6)), dir, up, 1.25F, 0.24F, 0x4A1F88, 0.8F);
                }
                case QI -> {
                    int color = m.getOwner() instanceof ForsakenKnight knight && knight.isFurious() ? 0xFF4A38 : 0xFFC040;
                    float size = 2.7F * Math.min(1, 0.4F + age * 0.2F);
                    a.glow(at, 2, color, 0.5F);
                    for (int i = -1; i <= 1; i++) { // lies flat, its round side first
                        Vec3 out = side.scale(Math.cos(i * 0.24)).add(up.scale(Math.sin(i * 0.24)));
                        a.plane(CRESCENT, 0, 0, seed + i + 1, at.subtract(dir.scale(size * 0.55)), out.scale(size), dir.scale(size), i == 0 ? 0xFFF0C8 : color, 1);
                    }
                    for (int i = 0; i < 5; i++) a.strip(STREAM, seed + i * 7, at.add(side.scale((i - 2) * 0.55)), at.add(side.scale((i - 2) * 0.55)).subtract(dir.scale(tail + 0.8)), 0.2F, color, 0.8F);
                }
                case STAR -> {
                    int color = seed % 3 == 0 ? 0xFFE0A0 : seed % 3 == 1 ? 0xB48CFF : 0x9FC8FF;
                    a.glow(at, 1.3F, color, 0.7F);
                    if (flies) {
                        a.strip(STREAM, seed, at, at.subtract(dir.scale(tail + 1.2)), 0.42F, color, 1);
                        a.strip(STREAM, seed + 9, at, at.subtract(dir.scale(tail * 0.6 + 0.6)), 0.2F, WHITE, 1);
                    }
                    a.board(ORB, SUN, seed, at, 0.55F, 0, color, 1);
                    a.board(SPARK, 0, seed, at, 1.1F, age * 0.12F, WHITE, 1);
                }
                case LANCE -> {
                    a.glow(at, 2.4F, 0x7A3CFF, 0.8F);
                    a.strip(BEAM, seed, at.add(dir.scale(2)), at.subtract(dir.scale(tail + 7)), 1.1F, 0x7A3CFF, 1);
                    a.crystal(0, seed, at.subtract(dir.scale(3)), dir, 6, 0.5F, 0x4A1FA8, 1);
                    for (int i = 0; i < 2; i++) a.gate(SIGIL, i % 2 == 0 ? 1 : 2, i, at.subtract(dir.scale(i * 3)), dir, 0.9F - i * 0.2F, 0xB48CFF, 0.7F);
                    a.spark(at.add(dir.scale(3)), 1.6F, seed, WHITE, 1);
                }
                case VENOM, FROST -> {
                    boolean venom = m.kind() == SkyMissile.Kind.VENOM;
                    int color = venom ? 0x8FE03A : ICE;
                    a.glow(at, 1.4F, color, 0.7F);
                    if (flies) a.strip(STREAM, seed, at, at.subtract(dir.scale(tail + 0.4)), 0.5F, color, 1);
                    a.board(ORB, venom ? VENOM : COLD, seed, at, 0.8F, 0, color, 1);
                    for (int i = 0; i < 5; i++) {
                        double t = age * 0.4 + i * 1.257;
                        Vec3 p = at.subtract(dir.scale(i * 0.3)).add(side.scale(Math.cos(t) * 0.5)).add(up.scale(Math.sin(t) * 0.5));
                        if (venom) a.glow(p, 0.14F, 0xD8FF7A, 1);
                        else a.board(FLAKE, 0, 0, p, 0.18F, age * 0.1F + i, ICE, 1);
                    }
                }
            }
        }

        @Override
        public ResourceLocation getTextureLocation(SkyMissile m) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    /** True if nothing else has to be drawn: splinters of ice. Rocks and snowballs only get a trail of snow. */
    static boolean ice(IceMissile m, float partialTick, PoseStack pose, MultiBufferSource buffer) {
        if (m.kind() == IceMissile.Kind.BANANA) return false;
        Vec3 origin = m.getPosition(partialTick), at = origin.add(0, m.size() / 2, 0), v = m.getDeltaMovement();
        if (v.lengthSqr() < 1.0E-6) return false;
        Vec3 dir = v.normalize(), side = side(dir), up = side.cross(dir).normalize();
        float age = m.tickCount + partialTick, size = m.size(), tail = Math.min(age, 4) * (float) v.length();
        int seed = m.getId() * 13 & 127;
        Arcane a = new Arcane(pose, buffer, origin);
        boolean sharp = m.kind() == IceMissile.Kind.CRYSTAL || m.kind() == IceMissile.Kind.KNIFE;
        a.strip(STREAM, seed, at, at.subtract(dir.scale(tail + 0.4)), sharp ? 0.3F : size * 0.55F, ICE, sharp ? 1 : 0.6F);
        for (int i = 0; i < 6; i++) {
            double t = age * 0.35 + i * 1.05, r = sharp ? 0.25 : size * 0.6;
            a.board(FLAKE, 0, 0, at.subtract(dir.scale(tail * i / 6)).add(side.scale(Math.cos(t) * r)).add(up.scale(Math.sin(t) * r)), 0.15F, age * 0.1F + i, ICE, 1 - i / 7F);
        }
        if (!sharp) return false;
        a.glow(at, 0.8F, ICE, 0.7F);
        a.crystal(0, seed, at.subtract(dir.scale(0.55)), dir, 1.25F, m.kind() == IceMissile.Kind.KNIFE ? 0.13F : 0.2F, ICE, 1);
        return true;
    }

    /** A cluster of crystals that breaks out of the ground. */
    static void spike(IceSpike spike, float up, float partialTick, PoseStack pose, MultiBufferSource buffer) {
        Vec3 at = spike.getPosition(partialTick);
        Arcane a = new Arcane(pose, buffer, at);
        int seed = spike.getId() * 13 & 127;
        a.flat(GLOW, 0, 0, 0, at.add(0, 0.05, 0), 1.3F, 0, ICE, 0.6F * up);
        a.crystal(0, seed, at.subtract(0, 0.2, 0), new Vec3(Math.sin(seed) * 0.12, 1, Math.cos(seed) * 0.12).normalize(), 2.5F * up, 0.38F, ICE, 1);
        for (int i = 0; i < 4; i++) {
            double t = i * 1.571 + seed;
            a.crystal(0, seed + i * 3, at.add(Math.cos(t) * 0.18, -0.15, Math.sin(t) * 0.18), new Vec3(Math.cos(t) * 0.5, 1, Math.sin(t) * 0.5).normalize(), (1.0F + i % 2 * 0.45F) * up, 0.2F, i % 2 == 0 ? 0xC4EFFF : 0x6FB8FF, 1);
        }
    }

    /** From the mouth to where it looks; both in the space of the pose stack. */
    static void breath(Vec3 from, Vec3 to, int color, float age, PoseStack pose, MultiBufferSource buffer) {
        Arcane a = Arcane.here(pose, buffer);
        Vec3 begin = a.origin().add(from), end = a.origin().add(to), way = end.subtract(begin), dir = way.normalize(), side = side(dir), up = side.cross(dir).normalize();
        double length = way.length() * 1.6; // the stream fades out behind the middle of its strip
        for (int i = 0; i < 6; i++) {
            double t = i * 1.047 + age * 0.05, r = i == 0 ? 0 : 0.75;
            Vec3 bend = side.scale(Math.cos(t) * r).add(up.scale(Math.sin(t) * r));
            Vec3[] path = new Vec3[7];
            for (int k = 0; k < 7; k++) path[k] = begin.add(dir.scale(length * k / 6)).add(bend.scale(k / 6.0));
            a.path(STREAM, i * 11, path, 0.4F, 2.3F, i % 3 == 0 ? Ui.blend(color, WHITE, 0.45F) : color, 0.75F);
        }
        a.glow(begin, 1.3F, color, 1);
        for (int i = 0; i < 9; i++) {
            float p = (age * 0.06F + i * 0.111F) % 1;
            Vec3 at = begin.add(way.scale(p)).add(side.scale(Math.cos(i * 2.4) * p)).add(up.scale(Math.sin(i * 2.4) * p));
            a.board(SMOKE, 0, i * 9, at, 0.4F + p * 1.3F, 0, color, 0.4F * (1 - p));
            a.spark(at, 0.35F, i, color, 1 - p);
        }
    }

    private MissileLight() {}
}