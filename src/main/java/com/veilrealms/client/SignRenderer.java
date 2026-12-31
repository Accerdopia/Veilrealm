package com.veilrealms.client;

import static com.veilrealms.client.Arcane.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.boss.ForsakenKnight;
import com.veilrealms.entity.boss.Hydra;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The attacks of all bosses that come out of the ground or the sky. A sign that will do harm fills up from its middle: when the
 * light reaches the edge, it happens. The edge of the light is the edge of the danger.
 */
class SignRenderer extends EntityRenderer<MagicCircle> {
    private static final Vec3 UP = new Vec3(0, 1, 0), DOWN = new Vec3(0, -1, 0);
    private static final int GOLD = 0xFFC95A, WHITE = 0xFFFFFF, FLAME = 0xFF7A22;
    /** The outer line of the circles is drawn at this share of the picture. */
    private static final float EDGE = 0.96F;
    private final BlockRenderDispatcher blocks;

    SignRenderer(EntityRendererProvider.Context c) {
        super(c);
        this.blocks = c.getBlockRenderDispatcher();
    }

    @Override
    public void render(MagicCircle circle, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float age = circle.tickCount + partialTick, left = circle.life() - age;
        float shown = Mth.clamp(Math.min(age / 5, left / 5), 0, 1);
        if (shown <= 0) return;
        if (circle.kind() == MagicCircle.Kind.TILE && age >= circle.delay()) lava(circle, shown, pose, buffer);
        if (circle.kind() == MagicCircle.Kind.METEOR && age < circle.delay()) rock(circle, age, pose, buffer, blocks);
        if (circle.kind() == MagicCircle.Kind.CARD && age < circle.delay()) card(circle, age, pose, buffer);
        Vec3 origin = circle.getPosition(partialTick);
        Arcane a = new Arcane(pose, buffer, origin);
        a.fade = shown;
        new Sign(circle, a, origin, age, left).draw();
    }

    private static final class Sign {
        private final MagicCircle circle;
        private final Arcane a;
        private final Vec3 at, foot;
        private final int color, seed;
        /** Ticks since it was placed, until it is gone, and since it went off (negative before). */
        private final float age, left, active, r, near;

        Sign(MagicCircle circle, Arcane a, Vec3 at, float age, float left) {
            this.circle = circle;
            this.a = a;
            this.at = at;
            this.foot = at.add(0, 0.06 + circle.getId() % 8 * 0.006, 0);
            this.color = circle.color();
            this.seed = circle.getId() * 13 & 127;
            this.age = age;
            this.left = left;
            this.active = age - circle.delay();
            this.r = circle.radius();
            this.near = circle.delay() == 0 ? 0 : Mth.clamp(age / circle.delay(), 0, 1);
        }

        void draw() {
            switch (circle.kind()) {
                case THUNDER -> {
                    if (active < 0) {
                        sign(2);
                        if (near > 0.5F) a.strip(BOLT, seed, foot.add(0, 9, 0), foot, 0.5F, color, near - 0.4F); // it gathers
                    } else thunder();
                }
                case JUDGEMENT -> judgement();
                case SIGIL -> {
                    if (active < 0) sign(CURSE);
                    else burst(color, 1);
                }
                case FIELD -> field();
                case FIRE -> fire();
                case SUMMON -> summon();
                case METEOR -> {
                    if (active < 0) {
                        sign(DANGER);
                        Vec3 rock = rock(active);
                        Vec3 way = new Vec3(0.35, 1, 0).normalize();
                        a.glow(rock, 3.4F, FLAME, 0.8F);
                        a.strip(STREAM, seed, rock.subtract(way.scale(1)), rock.add(way.scale(9)), 1.9F, FLAME, 1);
                        a.strip(STREAM, seed + 7, rock.subtract(way.scale(1)), rock.add(way.scale(5)), 1.1F, 0xFFD070, 1);
                    } else blast(1.25F);
                }
                case BOMB -> {
                    if (active < 0) sign(DANGER);
                    else blast(1.05F);
                }
                case TILE -> tile();
                case SEAL -> seal();
                case GATE -> {
                    Vec3 dir = a.eye().subtract(at).normalize();
                    float open = ease(age / 12);
                    a.board(RIFT, 1, seed, at, r * 0.95F * open, 0, color, 1);
                    a.gate(SIGIL, 4, seed, at.add(dir.scale(0.05)), dir, r * 1.35F * open, color, 1);
                    a.board(RAYS, 0, seed, at.subtract(dir.scale(0.1)), r * 2 * open, 0, color, 0.6F);
                }
                case TORNADO -> tornado();
                case CARD -> {
                    if (active < 0) sign(3);
                    else burst(color, 0.9F);
                }
                case BURST -> {
                    if (active < 0) sign(DANGER);
                    else burst(color, 1.1F);
                }
                case TOXIC -> {
                    if (active < 0) {
                        sign(CURSE);
                        return;
                    }
                    float open = ease(active / 8);
                    a.flat(GLOW, 0, 0, 0, foot, r * 1.7F, 0, color, 0.45F);
                    a.flat(POOL, 0, 0, seed, foot.add(0, 0.02, 0), r / 0.80F * open, seed, color, 1);
                    for (int i = 0; i < 5; i++) {
                        float up = (age * 0.018F + i * 0.21F) % 1;
                        Vec3 p = around(i, 5, r * 0.6);
                        a.board(SMOKE, 0, seed + i * 9, p.add(0, 0.5 + up * 1.4, 0), r * 0.42F * (0.6F + up), 0, color, 0.38F * (1 - up) * Math.min(1, up * 6));
                    }
                    motes(r * 0.85F, 10, 1.6F, color);
                }
                case WHIRL -> {
                    a.flat(WHIRL, 0, 0, seed, foot.add(0, 0.05, 0), r * 1.08F, 0, 0x2FB6C0, 1);
                    a.tube(WIND, 12, seed, foot, r * 0.92F, r * 1.1F, 0.7F, 0xCFF6FF, 0.55F);
                    a.flat(GLOW, 0, 0, 0, foot.add(0, 0.08, 0), r * 0.55F, 0, 0x062A38, 1);
                    motes(r, 14, 1.2F, 0xCFF6FF);
                }
                case FAN, CONE -> {
                    boolean fan = circle.kind() == MagicCircle.Kind.FAN;
                    a.flat(SECTOR, (int) Math.round(fan ? ForsakenKnight.SLASH_HALF : Hydra.CONE_HALF), circle.delay() == 0 ? 1 : near, seed, foot, r / 0.97F, circle.turn(), color, 1);
                    if (fan && active >= -1) { // the stroke itself
                        float t = Mth.clamp((active + 1) / 4, 0, 1);
                        for (int i = 0; i < 3; i++) a.flat(CRESCENT, 0, 0, seed + i, foot.add(0, 0.9 + i * 0.16, 0), r * (0.72F + 0.14F * i) * ease(t + 0.35F), circle.turn(), i == 1 ? WHITE : color, 1);
                    }
                }
                case LINE -> {
                    Vec3 dir = new Vec3(Math.sin(circle.turn()), 0, Math.cos(circle.turn()));
                    a.lane(LANE, circle.delay() == 0 ? 1 : near, foot, foot.add(dir.scale(r)), 1.72F, color, 1);
                }
                case CRACK -> {
                    float grown = ease(age / 26);
                    a.fade *= Mth.clamp(left / 20, 0, 1);
                    a.flat(CRACK, 0, grown, seed, foot, r, 0, color, 1);
                    motes(r * 0.9F * grown, 40, 4, 0xFF9A4A);
                }
                case WAVE -> {
                    float share = Mth.clamp(age / circle.life(), 0, 1), now = r * share, weak = Mth.clamp((1 - share) * 4, 0, 1);
                    a.flat(Arcane.WAVE, 0, share, seed, foot, r / 0.95F, 0, color, weak);
                    a.tube(AURORA, 12, seed, foot, now, now + 0.35F, 3.4F * weak, color, weak);
                    a.tube(AURORA, 9, seed + 9, foot, Math.max(0, now - 0.7F), Math.max(0, now - 0.5F), 1.8F * weak, WHITE, 0.6F * weak);
                }
                case SWORD -> sword();
                case STARFALL -> {
                    if (active < 0) {
                        sign(1);
                        Vec3 star = at.add(-active * 0.28, -active * 1.15 + 0.4, -active * 0.16), way = new Vec3(0.28, 1.15, 0.16).normalize();
                        a.strip(STREAM, seed, star, star.add(way.scale(7)), 0.55F, color, 1);
                        a.strip(STREAM, seed + 5, star, star.add(way.scale(4)), 0.3F, WHITE, 1);
                        a.board(ORB, SUN, seed, star, 0.8F, 0, color, 1);
                        a.spark(star, 1.5F, seed, WHITE, 1);
                    } else burst(color, 1.05F);
                }
                case ANNIHILATION -> annihilation();
                case GRAVITY -> gravity();
                case HAVEN -> {
                    float open = ease(age / 12);
                    a.flat(SIGIL, 4, 0, seed, foot, r / EDGE * open, 0, color, 1);
                    a.flat(GLOW, 0, 0, 0, foot, r * 2, 0, color, 0.8F);
                    a.wall(foot, r * open, 1.6F, color, 1);
                    a.board(ORB, HEXES, seed, at.add(0, 0.4, 0), r * 1.06F * open, 0, color, 0.8F);
                    a.strip(BEAM, seed, foot, foot.add(0, 40, 0), 0.8F, color, 0.9F);
                    motes(r, 20, 4, WHITE);
                }
                case VERDICT -> verdict();
                case NOVA -> {
                    if (active < 0) {
                        sign(DANGER);
                        for (int i = 0; i < 14; i++) { // light runs back to her
                            float p = (age * 0.05F + i * 0.618F) % 1;
                            double t = i * 2.4;
                            Vec3 far = at.add(Math.cos(t) * r * (1.1 - p), 0.5 + i % 4 * 0.7, Math.sin(t) * r * (1.1 - p));
                            a.strip(STREAM, seed + i, far, far.add(Math.cos(t) * 2, 0, Math.sin(t) * 2), 0.22F, color, p);
                        }
                    } else {
                        burst(color, 1.25F);
                        a.board(ORB, COSMOS, seed, at.add(0, 1.6, 0), r * 0.95F * ease(active / 6), 0, color, 1 - after());
                    }
                }
            }
        }

        // ------------------------------------------------------------ before it happens
        private void sign(int design) {
            float open = ease(age / 6);
            a.dots(foot, r * 1.35F * open, color, 0.2F + 0.25F * near);
            a.flat(SIGIL, design, near, seed, foot.add(0, 0.01, 0), r / EDGE * open, 0, color, 0.75F + 0.25F * near);
            a.wall(foot, r * open, 0.25F + 0.6F * near, color, 0.5F + 0.5F * near);
            motes(r * 0.9F, 3 + (int) (near * 5), 1 + near, color);
        }

        /** Only looks; a large one is a finer drawing. */
        private void seal() {
            float open = ease(age / 9);
            int design = r > 9 ? 5 : r > 4 ? 4 : r > 1.6F ? 3 : 2;
            a.dots(foot, r * 1.2F * open, color, 0.2F);
            a.flat(SIGIL, design, near, seed, foot.add(0, 0.01, 0), r / EDGE * open, 0, color, 0.65F);
            motes(r * open, Math.min(18, 3 + (int) r), 1.8F, color);
        }

        // ------------------------------------------------------------ when it happens
        /** 0 to 1 while the light of the blow dies away. */
        private float after() {
            return Mth.clamp(active / Math.max(1, circle.life() - circle.delay()), 0, 1);
        }

        private void burst(int c, float reach) {
            float t = after(), open = ease(active / 6), weak = 1 - t * t;
            a.flat(Arcane.WAVE, 0, ease(t * 1.3F), seed, foot, r * 1.5F * reach, 0, c, weak);
            a.flat(RAYS, 0, 0, seed, foot.add(0, 0.03, 0), r * 1.6F, 0, c, weak);
            a.tube(AURORA, 10, seed, foot, r * 0.55F * open, r * 1.05F * open, (3 + r * 0.4F) * open, c, weak);
            a.glow(at.add(0, 0.9, 0), r * 1.1F * open, c, weak);
            a.board(ORB, PLASMA, seed, at.add(0, 0.8, 0), r * 0.8F * open, 0, c, weak);
            sparks(c, (int) Math.min(34, 12 + r * 4), r * 1.1F, open, weak);
        }

        private void blast(float reach) {
            float t = after(), open = ease(active / 7), weak = 1 - t * t;
            a.flat(CRACK, 0, open, seed, foot, r * 1.15F, 0, FLAME, weak);
            a.flat(Arcane.WAVE, 0, ease(t * 1.2F), seed, foot.add(0, 0.03, 0), r * 1.8F * reach, 0, 0xFFB060, weak);
            a.board(ORB, SUN, seed, at.add(0, 1.1, 0), r * 1.5F * open, 0, FLAME, weak);
            a.glow(at.add(0, 1.2, 0), r * 2.1F * open, FLAME, weak);
            for (int i = 0; i < 9; i++) a.upright(FIRE, 0, seed + i * 7, around(i, 9, r * 0.75 * open).add(0, -0.1, 0), UP, (1.6F + i % 3 * 0.8F) * (0.5F + 0.5F * open), 0.75F + r * 0.12F, FLAME, weak);
            for (int i = 0; i < 6; i++) a.board(SMOKE, 0, seed + i * 11, around(i, 6, r * 0.5 * open).add(0, 1 + t * 3 + i % 3 * 0.5, 0), r * 0.7F * (0.5F + t), 0, 0x2B2320, 0.65F * weak);
            sparks(0xFFC070, 26, r * 1.4F, open, weak);
        }

        private void thunder() {
            float t = after(), weak = 1 - t, flash = Mth.clamp(1 - active / 7, 0, 1);
            Vec3 sky = foot.add(Math.sin(seed) * 3, 32, Math.cos(seed) * 3);
            for (int i = 0; i < 4; i++) a.strip(BOLT, seed + i * 17, sky, foot, 1.8F + i * 0.8F, i % 2 == 0 ? color : 0x9FC4FF, flash);
            a.strip(BEAM, seed, sky, foot, 1.1F, color, flash * 0.8F);
            a.flat(Arcane.WAVE, 0, ease(t * 1.3F), seed, foot, r * 1.7F, 0, color, weak);
            a.flat(RAYS, 0, 0, seed, foot.add(0, 0.03, 0), r * 1.6F, 0, color, weak);
            a.glow(foot.add(0, 0.6, 0), r * 1.9F, color, weak);
            a.spark(foot.add(0, 0.7, 0), r * 1.2F, seed, WHITE, flash);
            for (int i = 0; i < 7; i++) a.strip(BOLT, seed + i * 5, foot.add(0, 0.2, 0), around(i, 7, r).add(0, 0.25, 0), 0.45F, color, weak);
            sparks(color, 16, r, ease(active / 6), weak);
        }

        /** Starlight runs together over one place until it cannot hold any more. */
        private void annihilation() {
            Vec3 heart = at.add(0, 2.2, 0);
            if (active < 0) {
                sign(DANGER);
                for (int i = 0; i < 16; i++) {
                    float p = (age * 0.04F + i * 0.618F) % 1;
                    double t = i * 2.4, y = i % 5 * 1.6;
                    Vec3 dir = new Vec3(Math.cos(t), y / 5, Math.sin(t));
                    a.strip(STREAM, seed + i * 5, heart.add(dir.scale((1 - p) * r * 1.8)), heart.add(dir.scale((1 - p) * r * 1.8 + 2.2)), 0.26F, i % 3 == 0 ? WHITE : color, p);
                }
                a.board(ORB, COSMOS, seed, heart, 0.4F + near * near * 1.7F, 0, color, 1);
                a.spark(heart, 1 + near * 3, seed, WHITE, near);
                return;
            }
            float t = after(), weak = 1 - t * t;
            burst(color, 1.2F);
            a.board(ORB, SUN, seed, heart, r * 1.5F * ease(active / 5), 0, color, weak);
            a.strip(BEAM, seed, foot, foot.add(0, 34, 0), r * 0.9F * (1 - t), WHITE, weak);
            a.board(RAYS, 0, seed, heart, r * 2.6F, 0, color, weak);
        }

        private void gravity() {
            if (active < 0) {
                sign(CURSE);
                return;
            }
            float open = ease(active / 10);
            a.flat(GALAXY, 0, 0, seed, foot, r * 1.05F * open, 0, color, 1);
            for (int i = 0; i < 3; i++) { // rings that fall inwards
                float p = 1 - (age * 0.03F + i / 3F) % 1;
                a.flat(Arcane.WAVE, 0, p, seed + i, foot.add(0, 0.05, 0), r * 1.05F, 0, color, 0.9F * (1 - p * 0.5F));
            }
            Vec3 heart = at.add(0, 1.3, 0);
            a.board(HOLE, 0, seed, heart, 2.6F * open, 0.25F, color, 1);
            for (int i = 0; i < 18; i++) {
                float p = (age * 0.022F + i * 0.618F) % 1;
                double t = i * 2.4 + p * 5, far = r * (1 - p);
                a.board(SMOKE, 0, seed + i, heart.add(Math.cos(t) * far, (1 - p) * (i % 4 * 0.4 - 0.9), Math.sin(t) * far), 0.18F, 0, color, p);
                a.spark(heart.add(Math.cos(t) * far, (1 - p) * (i % 4 * 0.5 - 0.9), Math.sin(t) * far), 0.3F, i, i % 3 == 0 ? WHITE : color, p);
            }
            a.tube(AURORA, 14, seed, foot, r * open, r * 0.96F * open, 0.8F, color, 0.7F);
        }

        /** A circle in the sky, and a pillar as wide as the sign. */
        private void verdict() {
            Vec3 sky = foot.add(0, 26, 0);
            if (active < 0) {
                sign(DANGER);
                a.flat(SIGIL, 5, 0, seed, sky.subtract(0, 9, 0), r * 0.9F * ease(age / 12), 0, color, 1);
                a.flat(RAYS, 0, 0, seed, sky.subtract(0, 9.2, 0), r * 1.6F * near, 0, color, near);
                a.strip(BEAM, seed, sky, foot, 0.4F + r * 0.22F * near * near, color, 0.4F + 0.6F * near);
                return;
            }
            float t = after(), hit = Math.min(1, active / 3) * (1 - t * t);
            a.strip(BEAM, seed, foot.add(0, 60, 0), foot.subtract(0, 1, 0), r * 2 * hit, color, hit);
            a.strip(BEAM, seed + 9, foot.add(0, 60, 0), foot.subtract(0, 1, 0), r * 1.1F * hit, WHITE, hit);
            a.tube(AURORA, 24, seed, foot, r * hit, r * 1.05F * hit, 26, color, hit);
            a.flat(RAYS, 0, 0, seed, foot.add(0, 0.05, 0), r * 2.2F, 0, color, hit);
            a.flat(CRACK, 0, ease(active / 8), seed, foot, r * 1.1F, 0, color, 1 - t);
            for (int i = 0; i < 3; i++) a.flat(Arcane.WAVE, 0, ease(Mth.clamp(t * 1.5F - i * 0.2F, 0, 1)), seed + i, foot.add(0, 0.05 + i * 0.03, 0), r * 1.6F, 0, i == 1 ? WHITE : color, 1 - t);
            a.glow(at.add(0, 2, 0), r * 1.7F * hit, color, hit);
            sparks(color, 40, r * 1.2F, ease(active / 8), 1 - t);
        }

        private void judgement() {
            float hit = active < 0 ? 0 : Mth.clamp(Math.min(active / 4, left / 8), 0, 1);
            sign(4);
            a.flat(SIGIL, 2, 0, seed, foot.add(0, 16, 0), r * 1.3F * ease(age / 10), 0, GOLD, 0.9F); // the eye in the sky
            if (hit <= 0) {
                a.strip(BEAM, seed, foot.add(0, 40, 0), foot, 0.16F + 0.3F * near, color, 0.4F + 0.5F * near);
                return;
            }
            a.strip(BEAM, seed, foot.add(0, 46, 0), foot.subtract(0, 0.5, 0), r * 1.9F * hit, color, hit);
            a.strip(BEAM, seed + 9, foot.add(0, 46, 0), foot.subtract(0, 0.5, 0), r * 1.1F * hit, GOLD, hit);
            a.tube(AURORA, 14, seed, foot, r * hit, r * 1.08F * hit, 15, GOLD, 0.8F * hit);
                        a.flat(RAYS, 0, 0, seed, foot.add(0, 0.05, 0), r * 2 * hit, 0, GOLD, 0.9F * hit);
            a.flat(Arcane.WAVE, 0, active % 14 / 14, seed, foot.add(0, 0.06, 0), r * 1.6F, 0, color, (1 - active % 14 / 14) * hit);
            motes(r, 34, 8, 0xFFF0C0);
        }

        // ------------------------------------------------------------ what stays
        private void field() {
            if (active < 0) {
                sign(2);
                return;
            }
            a.flat(GLOW, 0, 0, 0, foot, r * 1.5F, 0, color, 0.5F);
            a.flat(SIGIL, 1, 0, seed, foot, r / EDGE, 0, color, 0.7F);
            int beat = (int) (age / 3);
            for (int i = 0; i < 6; i++) {
                double p = (beat * 7 + i * 13) % 19 * 0.33, q = p + 1.6 + i * 0.4;
                a.strip(BOLT, seed + i * 9, foot.add(Math.cos(p) * r * 0.9, 0.12, Math.sin(p) * r * 0.9), foot.add(Math.cos(q) * r * 0.9, 0.12 + i % 2 * 0.7, Math.sin(q) * r * 0.9), 0.5F, i % 2 == 0 ? color : WHITE, 1);
            }
            motes(r, 8, 1.4F, color);
        }

        private void fire() {
            if (active < 0) {
                a.flat(GLOW, 0, 0, 0, foot, r * 1.4F, 0, color, near * 0.6F);
                return;
            }
            float open = ease(active / 6);
            a.flat(CRACK, 0, open, seed, foot, r * 1.1F, seed, color, 0.9F);
            a.flat(GLOW, 0, 0, 0, foot.add(0, 0.02, 0), r * 1.8F, 0, color, 0.6F);
            int flames = 4 + (int) (r * 2);
            for (int i = 0; i < flames; i++) a.upright(FIRE, 0, seed + i * 7, around(i, flames, r * 0.7).add(0, -0.08, 0), UP, (0.9F + (i * 5 + seed) % 4 * 0.28F) * open, 0.42F + r * 0.1F, color, 1);
            motes(r * 0.8F, 8, 2.2F, 0xFFC070);
        }

        private void summon() {
            float open = ease(age / 12);
            a.flat(GLOW, 0, 0, 0, foot, r * 1.8F, 0, color, 0.5F);
            a.flat(SIGIL, CURSE, near >= 1 ? 0 : near, seed, foot, r / EDGE * open, 0, color, 1);
            if (active < 0) return;
            a.flat(RIFT, 0, 0, seed, foot.add(0, 0.03, 0), r * 0.95F * ease(active / 8), 0, color, 1);
            for (int i = 0; i < 9; i++) a.upright(FIRE, 0, seed + i * 7, around(i, 9, r * 0.95), UP, 1.1F + i % 3 * 0.35F, 0.45F, color, 0.95F);
            motes(r, 16, 3, 0xFF9A5A);
        }

        private void tile() {
            float blink = active < 0 ? 0.5F + 0.5F * Mth.sin(age * (0.35F + age * 0.012F)) : 0.35F;
            a.plane(Arcane.TILE, 0, active < 0 ? 0.2F + 0.8F * near * blink : 0, seed, foot.add(0, active < 0 ? 0 : 0.1, 0), new Vec3(r, 0, 0), new Vec3(0, 0, r), color, active < 0 ? 0.55F + 0.45F * blink : 0.7F);
            if (active < 0) return;
            a.flat(GLOW, 0, 0, 0, foot.add(0, 0.12, 0), r * 1.7F, 0, FLAME, 0.55F);
            for (int i = 0; i < 5; i++) a.upright(FIRE, 0, seed + i * 7, around(i, 5, r * 0.75), UP, 0.9F + i % 3 * 0.4F, 0.5F, FLAME, 0.9F);
            motes(r, 10, 2.4F, 0xFFC070);
        }

        private void tornado() {
            float unit = r / 1.5F, tall = 6.6F * unit;
            int rings = 7;
            for (int i = 0; i < rings; i++) { // it sways like a rope
                float y = i * tall / rings * a.fade, low = (0.35F + i * 0.24F) * unit, high = (0.35F + (i + 1.4F) * 0.24F) * unit;
                Vec3 p = at.add(Mth.sin(age * 0.17F + i * 0.6F) * 0.13F * i * unit, y, Mth.cos(age * 0.13F + i * 0.55F) * 0.13F * i * unit);
                a.tube(WIND, i * 3, seed + i, p, low, high, tall / rings * 1.6F, color, 1);
                a.tube(WIND, i * 3 + 6, seed + i + 40, p, low * 0.6F, high * 0.6F, tall / rings * 1.6F, 0x8FA6D8, 0.7F);
            }
            for (int i = 0; i < 9; i++) {
                double t = i * 0.698 - age * 0.22;
                a.board(SMOKE, 0, seed + i * 9, at.add(Math.cos(t) * r * 0.95, 0.35 + i % 3 * 0.2, Math.sin(t) * r * 0.95), 0.75F * unit, 0, 0xB9B4A8, 0.5F);
            }
            for (int i = 0; i < 18; i++) { // what it carries
                double t = i * 2.4 - age * 0.45, up = (age * 0.04 + i * 0.37) % 1, far = (0.45 + up * 1.7) * unit;
                a.spark(at.add(Math.cos(t) * far, up * tall, Math.sin(t) * far), 0.2F, i, WHITE, (float) (1 - up));
            }
            a.flat(Arcane.WAVE, 0, age % 16 / 16, seed, foot, r * 1.5F, 0, color, 1 - age % 16 / 16);
        }

        private void sword() {
            if (active < 0) sign(DANGER);
            // it hangs in the sky, then falls in a third of a second and stays in the ground for a while
            float high = active < -7 ? 23 + Mth.sin(age * 0.2F) * 0.3F : active < 0 ? 23 * (active * active / 49) : 0, tall = 14;
            Vec3 top = at.add(0, high - 1.6 + tall, 0);
            a.upright(Arcane.SWORD, 0, seed, top, DOWN, tall, 3.1F, color, 1);
            a.glow(at.add(0, high + tall * 0.4, 0), 5, color, 0.4F);
            if (active >= -7 && active < 3) a.strip(STREAM, seed, at.add(0, high + 4, 0), at.add(0, high + 24, 0), 2, color, 0.9F);
            if (active < 0) {
                a.flat(SIGIL, 4, 0, seed, at.add(0, high + tall * 0.55, 0), 3.4F * ease(age / 9), 0, color, 0.9F);
                return;
            }
            float t = Mth.clamp(active / 14, 0, 1);
            a.flat(CRACK, 0, ease(active / 5), seed, foot, r * 1.25F, 0, color, 1);
            a.flat(Arcane.WAVE, 0, ease(t), seed, foot.add(0, 0.04, 0), r * 2, 0, color, 1 - t);
            a.tube(AURORA, 10, seed, foot, r * 0.5F * ease(active / 5), r * ease(active / 5), 4, color, 1 - t);
            sparks(color, 24, r * 1.2F, ease(active / 7), 1 - t);
        }

        // ------------------------------------------------------------ parts
        private Vec3 around(int i, int count, double far) {
            double t = i * Mth.TWO_PI / count + seed;
            return foot.add(Math.cos(t) * far * (0.75 + 0.25 * Math.sin(i * 5.1)), 0, Math.sin(t) * far * (0.75 + 0.25 * Math.sin(i * 5.1)));
        }

        private void motes(float radius, int count, float high, int c) {
            for (int i = 0; i < count; i++) {
                float up = (age * (0.05F + i % 5 * 0.012F) + i * 0.61F) % high;
                double t = i * 2.4 + up * 0.6 + seed, far = radius * Math.sqrt((i + 0.5) / count);
                Vec3 p = foot.add(Math.cos(t) * far, up, Math.sin(t) * far);
                a.pixel(p, (i % 3 == 0 ? 0.125F : 0.0625F) * (up / high > 0.7F ? 0.5F : 1), i % 4 == 0 ? WHITE : c, 1);
            }
        }

        private void sparks(int c, int count, float reach, float open, float strength) {
            for (int i = 0; i < count; i++) {
                double y = (i + 0.5) / count, flat = Math.sqrt(1 - y * y), t = i * 2.39996 + seed, far = reach * (0.6 + i % 4 * 0.25) * open;
                Vec3 p = foot.add(Math.cos(t) * flat * far, y * far * 1.1 - active * active * 0.006, Math.sin(t) * flat * far);
                a.spark(p, 0.3F + i % 3 * 0.1F, i, i % 3 == 0 ? WHITE : c, strength);
            }
        }

        private Vec3 rock(float active) {
            float high = -active * 1.1F;
            return at.add(high * 0.35, high + 0.8, 0);
        }
    }

    // ---------------------------------------------------------------- solid parts
    private static void rock(MagicCircle circle, float age, PoseStack pose, MultiBufferSource buffer, BlockRenderDispatcher blocks) {
        float high = (circle.delay() - age) * 1.1F;
        pose.pushPose();
        pose.translate(high * 0.35, high + 0.8, 0);
        pose.mulPose(Axis.YP.rotationDegrees(circle.getId() * 57 % 360));
        pose.mulPose(Axis.XP.rotationDegrees(age * 14));
        for (int i = 0; i < 2; i++) {
            pose.pushPose();
            if (i == 1) pose.mulPose(Axis.of(new org.joml.Vector3f(1, 1, 0).normalize()).rotationDegrees(45));
            pose.scale(1.7F, 1.7F, 1.7F);
            pose.translate(-0.5, -0.5, -0.5);
            blocks.renderSingleBlock(Blocks.MAGMA_BLOCK.defaultBlockState(), pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void card(MagicCircle circle, float age, PoseStack pose, MultiBufferSource buffer) {
        pose.pushPose();
        pose.translate(0, (circle.delay() - age) * 0.75F + 0.9, 0);
        pose.mulPose(Axis.YP.rotationDegrees(age * 24 + circle.getId() * 67 % 360));
        pose.mulPose(Axis.XP.rotationDegrees(18));
        FungalBossClient.CardRenderer.draw(pose, buffer, FungalBossClient.CardRenderer.FACES[circle.getId() % 3], 1.25F, 1.8F);
        pose.popPose();
    }

    private static void lava(MagicCircle tile, float shown, PoseStack pose, MultiBufferSource buffer) {
        var lava = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.withDefaultNamespace("block/lava_still"));
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        int r = (int) tile.radius();
        pose.pushPose();
        pose.translate(0, 0.07 * shown, 0);
        for (int x = -r; x < r; x++) for (int z = -r; z < r; z++) for (int i = 0; i < 4; i++) {
            int dx = i == 1 || i == 2 ? 1 : 0, dz = i > 1 ? 1 : 0;
            out.addVertex(pose.last(), x + dx, 0, z + dz).setColor(-1).setUv(dx == 0 ? lava.getU0() : lava.getU1(), dz == 0 ? lava.getV0() : lava.getV1())
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
        }
        pose.popPose();
    }

    /** A pillar of light that shows from afar where something stands. The pose stack may only have been moved. */
    static void beam(PoseStack pose, MultiBufferSource buffer, int color, float wide) {
        Arcane a = Arcane.here(pose, buffer);
        a.strip(BEAM, 0, a.origin(), a.origin().add(0, 60, 0), wide * 2.6F, color, 0.9F);
    }

    /** A shield of light around somebody. */
    static void shield(PoseStack pose, MultiBufferSource buffer, double high, float radius, int color, float strength) {
        Arcane a = Arcane.here(pose, buffer);
        a.board(ORB, HEXES, color & 127, a.origin().add(0, high, 0), radius / EDGE, 0, color, strength);
        a.board(ORB, BUBBLE, 3, a.origin().add(0, high, 0), radius * 1.06F / EDGE, 0, color, strength * 0.6F);
    }

    @Override
    public ResourceLocation getTextureLocation(MagicCircle circle) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}