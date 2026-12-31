package com.veilrealms.client;

import static com.veilrealms.client.Arcane.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModParticles;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** A particle that is drawn with the light of {@link Arcane}. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class Mote extends Particle {
    private enum Look {
        EMBER(0.17F, 22, 0xFF8A2A, -0.05F), MAGMA(0.20F, 34, 0xFF6A1A, 0.9F), SOULFIRE(0.17F, 22, 0x4FE0FF, -0.05F), HOLY(0.34F, 30, 0xFFF0C0, 0), GOLD(0.32F, 28, 0xFFC040, 0.05F), SHADE(0.24F, 26, 0xB060FF, -0.03F),
        DUSK(0.42F, 26, 0x5A22A8, -0.02F), FROST(0.10F, 30, 0x8FDCFF, 0.05F), VOLT(0.55F, 9, 0xBFD8FF, 0), MIST(0.65F, 26, 0xDCE6F2, -0.01F), SMOKE(0.75F, 36, 0x2E2A30, -0.05F), VENOM(0.24F, 28, 0x9BE03A, 0.06F),
        SPORE(0.18F, 46, 0xC8FF8A, 0.02F), BLAST(1.7F, 16, 0xFF9A3A, 0), GREAT_BLAST(4.4F, 24, 0xFF8A2A, 0), SLASH(1.5F, 8, 0xE8F0FF, 0), RIPPLE(2.4F, 14, 0x7FD8FF, 0), FLARE(3.2F, 9, 0xFFF4E0, 0);

        final float size, gravity;
        final int life, color;

        Look(float size, int life, int color, float gravity) {
            this.size = size;
            this.life = life;
            this.color = color;
            this.gravity = gravity;
        }
    }

    private static final PoseStack.Pose STILL = new PoseStack().last();
    private final Look look;
    private final float size, turn;
    private final int seed;

    private Mote(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, Look look) {
        super(level, x, y, z);
        this.look = look;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.gravity = look.gravity;
        this.friction = 0.94F;
        this.hasPhysics = look == Look.MAGMA;
        this.lifetime = Math.max(4, (int) (look.life * (0.7F + random.nextFloat() * 0.6F)));
        this.size = look.size * (0.7F + random.nextFloat() * 0.6F);
        this.turn = random.nextFloat() * Mth.TWO_PI;
        this.seed = random.nextInt(128);
        if (look == Look.MAGMA) {
            this.xd += (random.nextDouble() - 0.5) * 0.22;
            this.zd += (random.nextDouble() - 0.5) * 0.22;
            this.yd += 0.18 + random.nextDouble() * 0.24;
        }
        if (look == Look.EMBER || look == Look.SOULFIRE || look == Look.SPORE) {
            this.xd += (random.nextDouble() - 0.5) * 0.03;
            this.zd += (random.nextDouble() - 0.5) * 0.03;
        }
        setSize(size, size);
    }

    @Override
    public void render(VertexConsumer out, Camera camera, float partialTick) {
        Vec3 eye = camera.getPosition(), at = new Vec3(Mth.lerp(partialTick, xo, x), Mth.lerp(partialTick, yo, y), Mth.lerp(partialTick, zo, z));
        float t = Mth.clamp((age + partialTick) / lifetime, 0, 1), fade = Math.min(1, t * 8) * (1 - t * t);
        double near = at.distanceTo(eye);
        if (near < 1.6) fade *= (float) Math.max(0, near - 0.6); // never right in front of the eyes
        if (fade <= 0.01F) return;
        Arcane a = new Arcane(STILL, out, eye, camera);
        int c = look.color;
        switch (look) {
            case EMBER, SOULFIRE -> {
                a.glow(at, size * 1.6F * (1 - t * 0.5F), c, fade * 0.8F);
                a.glow(at, size * 0.55F, Ui.blend(c, 0xFFFFFF, 0.6F), fade);
            }
            case MAGMA -> {
                Vec3 speed = new Vec3(xd, yd, zd);
                if (speed.lengthSqr() > 1.0E-4) a.strip(STREAM, seed, at, at.subtract(speed.scale(3.2)), size * 0.7F, c, fade);
                a.glow(at, size * 1.5F, c, fade);
                a.glow(at, size * 0.6F, 0xFFE0A0, fade);
            }
            case HOLY, GOLD, SHADE -> a.board(SPARK, 0, seed, at, size * 1.7F, 0, c, fade);
            case DUSK -> {
                a.board(SMOKE, 0, seed, at, size * (0.8F + t), turn, c, fade * 0.7F);
                a.glow(at, size * 0.4F, 0xC78BFF, fade * 0.8F);
            }
            case FROST -> { // most are only a glint, every third is a flake
                if (seed % 3 == 0) a.board(FLAKE, 0, 0, at, size * 1.3F, turn + t * 2, c, fade * 0.9F);
                else a.glow(at, size * 1.1F, c, fade * 0.8F);
            }
            case VOLT -> {
                Vec3 way = new Vec3(Math.cos(turn), Math.sin(seed), Math.sin(turn)).normalize().scale(size);
                a.strip(BOLT, seed, at.subtract(way), at.add(way), size * 0.7F, c, fade);
                a.glow(at, size * 0.4F, c, fade * 0.7F);
            }
            case MIST, SMOKE -> a.board(SMOKE, 0, seed, at, size * (0.7F + t * 1.1F), turn, c, fade * (look == Look.SMOKE ? 0.75F : 0.45F));
            case VENOM -> {
                a.board(ORB, BUBBLE, seed, at, size * (0.6F + t * 0.6F), 0, c, fade);
                a.glow(at, size, c, fade * 0.5F);
            }
            case SPORE -> {
                a.glow(at, size * 1.3F, c, fade * 0.8F);
                a.glow(at, size * 0.4F, 0xFFFFFF, fade);
            }
            case SLASH -> { // a cut that runs through the air
                float cut = ease(t * 2);
                Vec3 to = eye.subtract(at).normalize(), s = to.cross(new Vec3(0, 1, 0));
                if (s.lengthSqr() < 1.0E-4) return;
                s = s.normalize();
                Vec3 up = s.cross(to).normalize(), x = s.scale(Math.cos(turn)).add(up.scale(Math.sin(turn))), y = up.scale(Math.cos(turn)).subtract(s.scale(Math.sin(turn)));
                a.plane(CRESCENT, 0, 0, seed, at, x.scale(size * cut), y.scale(size * 0.8 * cut), c, fade);
            }
            case RIPPLE -> {
                a.board(WAVE, 0, seed, at, size * (0.4F + t), 0, c, fade);
                a.glow(at, size * 0.7F, c, fade * 0.7F);
            }
            case FLARE -> {
                a.board(RAYS, 0, seed, at, size * 1.4F, 0, c, fade);
                a.glow(at, size, c, fade);
            }
            case BLAST, GREAT_BLAST -> {
                float open = ease(t * 1.8F), weak = (1 - t) * Math.min(1, near < 6 ? (float) near / 6 : 1);
                a.board(SMOKE, 0, seed, at.add(0, t * size * 0.5, 0), size * (0.5F + t), turn, 0x3A2A24, weak * 0.7F);
                a.board(ORB, SUN, seed, at, size * 1.25F * open, 0, c, weak * (1 - t));
                a.board(RAYS, 0, seed, at, size * 1.7F * open, 0, 0xFFC070, weak);
                a.glow(at, size * 1.3F * open, c, weak);
                for (int i = 0; i < (look == Look.BLAST ? 5 : 12); i++) {
                    double y = 1 - 2 * (i + 0.5) / 12, r = Math.sqrt(1 - y * y), s = i * 2.4 + turn;
                    a.spark(at.add(new Vec3(Math.cos(s) * r, y, Math.sin(s) * r).scale(size * 1.2 * open)), size * 0.16F, i, 0xFFD890, weak);
                }
            }
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return Arcane.PARTICLES;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return 0xF000F0;
    }

    @SubscribeEvent
    static void onProviders(RegisterParticleProvidersEvent event) {
        for (Look look : Look.values()) for (DeferredHolder<net.minecraft.core.particles.ParticleType<?>, ? extends net.minecraft.core.particles.ParticleType<?>> type : ModParticles.PARTICLES.getEntries().stream().toList()) {
            if (!type.getId().getPath().equals(look.name().toLowerCase(java.util.Locale.ROOT))) continue;
            event.registerSpecial((SimpleParticleType) type.get(), (options, level, x, y, z, vx, vy, vz) -> new Mote(level, x, y, z, vx, vy, vz, look));
        }
    }
}