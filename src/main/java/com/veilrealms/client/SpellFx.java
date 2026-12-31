package com.veilrealms.client;

import static com.veilrealms.client.Arcane.*;

import com.veilrealms.Veilrealms;
import com.veilrealms.magic.Spell;
import com.veilrealms.magic.SpellShow;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The look of the player's spells. No rank is the one before with something added: each has a magic circle of its own, and every
 * spell takes another shape at every rank. A Sorcerer Supreme stands on a galaxy, and the light of their spells is a rainbow.
 */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
public final class SpellFx {
    private static final int GOLD = 0xFFC95A, WHITE = 0xFFFFFF, MOST = 60, SUPREME = 5;
    /** The second colour of each spell, from Master on. */
    private static final int[] SECOND = {0x7F8CFF, 0xFF4FD8, 0xB08CFF, 0x4F7BFF, 0xB58CFF, 0x5F9CFF, 0x6FFFD0, 0xFF7AD9, 0xFFC46A};
    private static final List<Fx> ACTIVE = new ArrayList<>();
    private static int clock;

    /** So many ticks after a cast every magic circle is gone, whatever the rank, and so long it takes to fade. */
    private static final int CIRCLE = 14, LEAVE = 6;
    /** While a great show of the same spell is younger than this, the next cast shows only its circle and its light: they would pile up. */
    private static final int AGAIN = 30;

    private record Fx(SpellShow show, int start, int life, boolean brief) {}

    // ---------------------------------------------------------------- life
    public static void show(SpellShow show) {
        if (ACTIVE.size() >= MOST) ACTIVE.remove(0);
        int rank = show.rank().ordinal(), life = switch (show.kind()) {
            case SpellShow.STRIKE -> 14 + rank * 2;
            case SpellShow.RISE -> 110;
            default -> switch (show.spell()) {
                case LUNAR_WARD -> 50 + rank * 6;
                case LIFE_BLOOM, SPORE_BURST, FROST_NOVA -> 32 + rank * 4;
                default -> 22 + rank * 3;
            };
        };
        boolean brief = show.kind() != SpellShow.RISE && rank >= 3 && ACTIVE.stream().anyMatch(fx -> !fx.brief && clock - fx.start < AGAIN
                && fx.show.kind() == show.kind() && fx.show.spell() == show.spell() && fx.show.caster() == show.caster());
        ACTIVE.add(new Fx(show, clock, brief ? 16 : rank >= 3 && show.kind() == SpellShow.CAST ? life + 6 : life, brief));
        CastMotion.begin(show, clock);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (Minecraft.getInstance().isPaused()) return;
        clock++;
        ACTIVE.removeIf(fx -> clock - fx.start > fx.life);
    }

    static int clock() {
        return clock;
    }

    @SubscribeEvent
    static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE.clear();
    }

    @SubscribeEvent
    static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || ACTIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
        Arcane light = new Arcane(event.getPoseStack(), buffer, event.getCamera().getPosition());
        for (Fx fx : ACTIVE) {
            Entity caster = mc.level.getEntity(fx.show.caster());
            Vec3 at = caster == null || fx.show.kind() == SpellShow.STRIKE ? fx.show.from() : caster.getPosition(partial);
            // in the caster's own eyes nothing may stand in the way
            boolean own = caster == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
            new Painter(fx, light, at, clock - fx.start + partial, own).paint();
        }
        buffer.endBatch();
    }

    /** Draws one show at one moment. */
    private static final class Painter {
        private final SpellShow show;
        private final Spell spell;
        private final Arcane a;
        private final Vec3 at, look;
        /** Seed: every cast looks a little different. */
        private final int rank, color, second, life, seed;
        private final float age;
        private final boolean own, brief;

        Painter(Fx fx, Arcane light, Vec3 at, float age, boolean own) {
            this.show = fx.show;
            this.spell = show.spell();
            this.rank = show.rank().ordinal();
            this.color = spell.color;
            this.second = SECOND[spell.ordinal()];
            this.life = fx.life;
            this.seed = fx.start * 7 & 127;
            this.a = light;
            this.at = at;
            this.look = show.look();
            this.age = age;
            this.own = own;
            this.brief = fx.brief;
            if (show.kind() != SpellShow.RISE) a.circles = Mth.clamp((CIRCLE - age) / LEAVE, 0, 1);
            a.fade = Mth.clamp(Math.min(age / 2.5F, (life - age) / Math.min(12, life * 0.4F)), 0, 1) * (own ? 1 - rank * 0.07F : 1);
        }

        void paint() {
            if (show.kind() == SpellShow.STRIKE) {
                strike();
                return;
            }
            if (show.kind() == SpellShow.RISE) {
                rise();
                return;
            }
            ground((spell == Spell.GALE_LEAP || spell == Spell.SHADOW_STEP ? show.from() : at).add(0, 0.07, 0));
            switch (spell) {
                case MOON_BOLT -> moon();
                case SHADOW_STEP -> shadow();
                case LUNAR_WARD -> ward();
                case GLACIAL_LANCE -> lance();
                case FROST_NOVA -> nova();
                case CHAIN_LIGHTNING -> lightning();
                case GALE_LEAP -> gale();
                case SPORE_BURST -> spores();
                case LIFE_BLOOM -> bloom();
            }
        }

        /** 0 before "from", then up to 1 within so many ticks. */
        private float grow(float from, float ticks) {
            return ease((age - from) / ticks);
        }

        // ------------------------------------------------------------ under the caster
        private void ground(Vec3 foot) {
            float open = grow(0, 4), keep = a.fade;
            a.fade *= a.circles;
            switch (rank) {
                case 0 -> {
                    a.flat(GLOW, 0, 0, 0, foot, 1.3F * open, 0, color, 0.5F);
                    a.flat(SIGIL, 0, 0, seed, foot, 0.85F * open, 0, color, 0.75F);
                }
                case 1 -> {
                    a.flat(GLOW, 0, 0, 0, foot, 2.2F * open, 0, color, 0.5F);
                    a.flat(SIGIL, 1, 0, seed, foot, 1.5F * open, 0, color, 0.95F);
                    motes(foot, 1.3F, 6, 1.6F, color, 0.12F);
                }
                case 2 -> {
                    a.flat(GLOW, 0, 0, 0, foot, 3.2F * open, 0, color, 0.5F);
                    a.flat(SIGIL, 2, 0, seed, foot, 2.2F * open, 0, color, 1);
                    ring(foot, 3.2F, 10, color);
                    motes(foot, 1.9F, 12, 2.2F, color, 0.13F);
                }
                case 3 -> {
                    a.flat(GLOW, 0, 0, 0, foot, 4.4F * open, 0, second, 0.5F);
                    a.flat(SIGIL, 3, 0, seed, foot, 3.0F * open, 0, color, 1);
                    a.wall(0, foot, 2.9F * open, 2.9F * open, 0.6F * open, color, own ? 0.45F : 0.9F);
                    ring(foot, 4.6F, 12, second);
                    motes(foot, 2.6F, 11, 2.4F, color, 0.12F);
                    charge(foot, 10, 4, color);
                }
                case 4 -> {
                    a.flat(GLOW, 0, 0, 0, foot, 6 * open, 0, GOLD, 0.45F);
                    a.flat(SIGIL, 4, 0, seed, foot, 3.5F * open, 0, Ui.blend(color, GOLD, 0.45F), 1);
                    a.flat(RAYS, 0, 0, seed, foot.add(0, 0.03, 0), 4.6F * open, 0, GOLD, 0.25F);
                    a.wall(0, foot, 3.4F * open, 3.4F * open, 0.8F * open, color, own ? 0.4F : 0.9F);
                    charge(foot, 16, 5, GOLD);
                    ring(foot, 6.5F, 14, GOLD);
                    motes(foot, 3.2F, 15, 3, GOLD, 0.13F);
                }
                default -> cosmos(foot);
            }
            a.fade = keep;
        }

        /** The place of a Sorcerer Supreme: a galaxy as the floor, curtains of light around it, a crown behind and comets in between. */
        private void cosmos(Vec3 foot) {
            float open = grow(0, show.kind() == SpellShow.RISE ? 9 : 5);
            a.flat(GALAXY, 0, 0, seed, foot, 5.2F * open, 0, color, 0.55F);
            a.flat(SIGIL | PRISM, 5, 0, seed, foot.add(0, 0.05, 0), 4.2F * open, 0, color, 1);
            a.wall(PRISM, foot, 4.1F * open, 4.1F * open, 1.1F * grow(2, 12), color, own ? 0.4F : 0.9F);
            float part = age / 18;
            if (part < 1) a.flat(WAVE | PRISM, 0, ease(part), seed, foot.add(0, 0.1, 0), 13, 0, color, 1 - part);
            motes(foot, 4, own ? 12 : 24, 4, WHITE, 0.13F);
            comets(foot.add(0, own ? 0.5 : 1.3, 0), 3.6F * open, 6, own ? 0.35F : 1);
            if (own) return;
            Vec3 flat = look.multiply(1, 0, 1), back = flat.lengthSqr() < 0.001 ? new Vec3(0, 0, 1) : flat.normalize(), crown = at.add(0, 1.55, 0).subtract(back.scale(0.9));
            a.gate(RAYS | PRISM, 0, seed, crown.subtract(back.scale(0.1)), back, 2.8F * open, color, 0.35F);
            a.gate(SIGIL, 4, seed, crown, back, 1.5F * open, GOLD, 0.8F);
            charge(foot, 26, 8, color);
            for (int i = 0; i < 3; i++) {
                double t = i * 2.094 + age * 0.01;
                a.board(STARDUST, 0, seed + i * 9, foot.add(Math.cos(t) * 3.4, 1.6 + i % 3 * 1.1, Math.sin(t) * 3.4), 1.8F * open, 0, i % 2 == 0 ? color : second, 0.4F);
            }
        }

        // ------------------------------------------------------------ Moon Bolt: the bolts themselves are in MoonBoltRenderer
        private void moon() {
            Vec3 gate = show.from().add(0, 1.45, 0).add(look.scale(own ? 2.4 : 1.3));
            float open = grow(0, 4) * (own ? 0.6F : 1), seen = own ? 0.35F : 1;
            a.glow(gate, (0.7F + rank * 0.2F) * open, color, 0.8F * seen * a.circles);
            if (rank > 0) a.gate(SIGIL | (rank == SUPREME ? PRISM : 0), rank, seed, gate, look, (0.5F + rank * 0.24F) * open, rank == 4 ? GOLD : color, seen);
            if (own || brief) return;
            Vec3 flat = look.multiply(1, 0, 1).normalize(), side = side(flat), up = side.cross(look).normalize();
            switch (rank) {
                case 3 -> { // an eclipse rises behind the caster and a blade of moonlight cuts forward
                    Vec3 p = at.subtract(flat.scale(1.6)).add(0, 0.4 + 2.2 * grow(0, 9), 0);
                    a.board(ORB, ECLIPSE, seed, p, 3F * grow(0, 6), 0, second, Mth.clamp((18 - age) / 6, 0, 1)); // dark and large: it must not hide the fight
                    for (int i = 0; i < 3; i++) {
                        float t = age - 2 - i * 3;
                        if (t < 0 || t > 14) continue;
                        double lean = (i - 1) * 0.9;
                        Vec3 x = side.scale(Math.cos(lean)).add(up.scale(Math.sin(lean)));
                        float size = 1.2F + t * 0.16F;
                        a.plane(CRESCENT, 0, 0, seed + i, gate.add(look.scale(t * 1.5 - 1)), x.scale(size), look.scale(size), i == 1 ? 0xFFFFFF : color, 1 - t / 14);
                    }
                }
                case 4 -> { // gates open around the caster, one after the other, and each sends a moon
                    for (int i = 0; i < 11; i++) {
                        double t = (i - 5) * 0.31;
                        Vec3 door = at.subtract(flat.scale(1.1)).add(side.scale(Math.sin(t) * 3.4)).add(0, 0.9 + Math.cos(t) * 2.7, 0);
                        float wait = 1 + Math.abs(i - 5) * 1.2F, open2 = grow(wait - 1, 4), fly = age - wait - 4;
                        a.gate(RIFT, 0, seed + i, door, look, 0.55F * open2, GOLD, 1);
                        if (fly < 0) {
                            a.board(ORB, MOON, seed + i, door.add(look.scale(0.25)), 0.26F * open2, 0, GOLD, 1);
                            continue;
                        }
                        Vec3 to = at.add(0, 0.6, 0).add(look.scale(20)).add(side.scale((i - 5) * 0.5)), moon = door.lerp(to, Math.min(1, fly / 9));
                        if (fly < 9) {
                            a.board(ORB, MOON, seed + i, moon, 0.34F, 0, GOLD, 1);
                            a.strip(STREAM, seed + i, moon, moon.subtract(to.subtract(door).normalize().scale(2.8)), 0.34F, GOLD, 1);
                        } else a.glow(to, 1.8F * (1 - (fly - 9) / 12), GOLD, 1);
                    }
                }
                case 5 -> { // the moon comes down behind the caster, and stars rain out of the sky where they look
                    Vec3 p = at.subtract(flat.scale(4.5)).add(0, 12 - 7.6 * grow(0, 14), 0);
                    a.board(RAYS | PRISM, 0, seed, p, 8, 0, color, 0.8F);
                    a.board(ORB, MOON, seed, p, 3.6F, 0, color, 1);
                    a.board(SIGIL | PRISM, 5, seed, p, 4.8F * open, 0, color, 0.5F);
                    a.board(GALAXY, 0, seed, gate.subtract(look.scale(0.2)), 1.7F * open, 0, color, 0.9F);
                    Vec3 field = at.add(flat.scale(13));
                    a.flat(SIGIL | PRISM, 5, 0, seed, field.add(0, 13, 0), 7 * grow(2, 10), 0, color, 0.7F);
                    for (int i = 0; i < 22; i++) {
                        double t = i * 2.4, r = 7 * Math.sqrt((i + 0.5) / 22);
                        Vec3 ground = field.add(Math.cos(t) * r, 0.1, Math.sin(t) * r), sky = ground.add(-flat.x * 5, 13, -flat.z * 5);
                        float fall = (age - 5 - i * 0.9F) / 7;
                        if (fall < 0) continue;
                        if (fall < 1) {
                            Vec3 star = sky.lerp(ground, fall);
                            a.strip(STREAM | PRISM, seed + i, star, star.add(sky.subtract(ground).normalize().scale(4)), 0.4F, color, 1);
                            a.spark(star, 1.1F, i, 0xFFFFFF, 1);
                        } else if (fall < 2.4F) {
                            float s = (fall - 1) / 1.4F;
                            a.flat(WAVE | PRISM, 0, ease(s), seed + i, ground, 2.3F, 0, color, 1 - s);
                            a.glow(ground.add(0, 0.4, 0), 1.7F, color, 1 - s);
                        }
                    }
                }
                default -> {}
            }
        }
        private void strike() {
            float open = grow(0, 8), part = Mth.clamp(age / (8 + rank * 2), 0, 1);
            int prism = rank == SUPREME ? PRISM : 0, main = rank == 4 ? GOLD : color;
            a.glow(at, (1.4F + rank * 0.75F) * open, main, 0.95F);
            a.plane(WAVE | prism, 0, ease(part), seed, at, side(look).scale(1.6 + rank * 0.8), side(look).cross(look).normalize().scale(1.6 + rank * 0.8), main, 1 - part);
            sparks(at, (1.4F + rank * 0.6F), brief ? 8 : 8 + rank * 9, main);
            if (brief) return;
            switch (rank) {
                case 1 -> a.gate(SIGIL, 1, seed, at, look, 1.1F * open, color, 1);
                case 2 -> {
                    a.gate(SIGIL, 2, seed, at, look, 1.7F * open, color, 1);
                    for (int i = 0; i < 5; i++) fly(i, 5, 1.6F, 0.22F, MOON, color);
                }
                case 3 -> { // an eclipse that swallows the light, then lets it go
                    a.board(ORB, ECLIPSE, seed, at, 3.4F * Mth.sin(Math.min(1, age / 16) * Mth.PI), 0, second, 1);
                    a.board(RAYS, 0, seed, at, 3.2F * grow(6, 8), 0, second, 0.8F);
                    a.gate(SIGIL, 3, seed, at, look, 1.8F * open, color, 0.8F);
                }
                case 4 -> { // a golden moon falls onto it and becomes a sun
                    if (age < 5) {
                        Vec3 fall = at.add(3 * (1 - age / 5), 12 * (1 - age / 5), 0);
                        a.board(ORB, MOON, seed, fall, 1.6F, 0, GOLD, 1);
                        a.strip(STREAM, seed, fall, fall.add(2, 8, 0), 1.6F, GOLD, 1);
                        return;
                    }
                    a.board(ORB, SUN, seed, at, 2.5F * open, 0, GOLD, 1);
                    a.gate(SIGIL, 4, seed, at, look, 2.2F * open, GOLD, 0.8F);
                    for (int i = 0; i < 10; i++) {
                        Vec3 dir = ball(i, 10);
                        a.strip(BEAM, seed + i, at.add(dir.scale(0.4)), at.add(dir.scale(4.4 * open)), 0.24F, GOLD, 0.9F);
                    }
                }
                case 5 -> { // everything falls into a black hole; then a star is born
                    if (age < 9) {
                        float in = age / 9;
                        a.board(HOLE, 0, seed, at, 1.5F + 3 * in, 0.2F, color, 1);
                        for (int i = 0; i < 16; i++) {
                            Vec3 dir = ball(i, 16), far = at.add(dir.scale(7 * (1 - in * in) + 0.4));
                            a.strip(STREAM | PRISM, seed + i, at.add(dir.scale(0.4)), far, 0.3F, color, 0.9F);
                        }
                        return;
                    }
                    a.board(RAYS | PRISM, 0, seed, at, 8 * open, 0, color, 1);
                    a.gate(GALAXY, 0, seed, at, look, 5.4F * grow(1, 12), color, 1);
                    a.gate(SIGIL | PRISM, 5, seed, at, look, 3 * open, color, 0.8F);
                    a.board(ORB, COSMOS, seed, at, 1.2F * open, 0, color, 1);
                    a.spark(at, 5.5F * (1 - part) + 1.4F, seed, WHITE, 1);
                    for (int i = 0; i < 14; i++) {
                        Vec3 dir = ball(i, 14), far = at.add(dir.scale(6.5 * grow(0, 12)));
                        a.strip(STREAM | PRISM, seed + i * 5, far, far.subtract(dir.scale(2.6)), 0.34F, color, 0.9F);
                    }
                }
                default -> {}
            }
        }

        private void fly(int i, int count, float far, float size, int orb, int c) {
            Vec3 p = at.add(ball(i, count).scale(far * grow(0, 9)));
            a.board(ORB, orb, seed + i, p, size, 0, c, 1);
        }

        // ------------------------------------------------------------ Shadow Step
        private void shadow() {
            if (show.marks().isEmpty()) return;
            Vec3 from = show.from().add(0, 1.05, 0), to = show.marks().get(0).add(0, 1.05, 0), dir = to.subtract(from).normalize(), side = side(dir), up = side.cross(dir).normalize();
            float open = grow(0, 5), seen = own ? 0.35F : 1;
            int prism = rank == SUPREME ? PRISM : 0;
            a.strip(STREAM | prism, seed, to, from, 0.35F + rank * 0.16F, rank >= 3 ? second : color, 0.9F * seen);
            for (int i = 0; i < 4 + rank; i++) { // smoke that stays on the way
                Vec3 p = from.lerp(to, i / (3.0 + rank)).add(up.scale(Math.sin(i * 2.4) * 0.35 + age * 0.012));
                if (!own || i < 3 + rank) a.board(SMOKE, 0, seed + i * 11, p, (0.9F + rank * 0.12F) * (0.6F + 0.4F * open), 0, 0x3A1466, 0.75F * seen);
            }
            for (int end = 0; end < 2; end++) {
                Vec3 gate = end == 0 ? from : to;
                if (own && end == 1 || rank == 0) continue;
                float size = (1.15F + rank * 0.22F) * open;
                a.gate(RIFT | prism, rank == SUPREME ? 1 : 0, seed + end * 40, gate, dir, size, color, 1);
                if (rank == 2 || rank == 3) a.gate(SIGIL, CURSE, seed, gate.add(dir.scale(0.05)), dir, size * 1.25F, rank == 3 ? second : color, 1);
                if (rank == 4) a.gate(SIGIL, 4, seed, gate.add(dir.scale(0.05)), dir, size * 1.45F, GOLD, 1);
                if (rank == SUPREME) {
                    a.gate(SIGIL | PRISM, 5, seed, gate.add(dir.scale(0.06)), dir, size * 1.5F, color, 1);
                    a.board(STARDUST | PRISM, 0, seed, gate, size * 1.8F, 0, color, 0.7F);
                }
            }
            if (own) return;
            if (rank >= 2) for (int i = 0; i < rank; i++) a.strip(BOLT | prism, seed + i * 13, from, to, 0.7F + rank * 0.1F, i % 2 == 0 ? second : color, 0.9F);
            double length = from.distanceTo(to);
            switch (rank) {
                case 3 -> { // four shadows run ahead and cut
                    for (int i = 0; i < 4; i++) {
                        float t = Mth.clamp((age - i * 1.5F) / 6, 0, 1);
                        Vec3 p = from.lerp(to, 0.2 + 0.25 * i).add(side.scale((i % 2 == 0 ? 1.6 : -1.6) * Math.sin(t * Math.PI)));
                        a.upright(SMOKE, 0, seed + i * 17, p.subtract(0, 1, 0), new Vec3(0, 1, 0), 2.2F, 0.6F, 0x7A2BFF, 1 - t * 0.4F);
                        a.spark(p.add(0, 0.65, 0), 0.5F, i, second, 1);
                        float cut = grow(2 + i * 2, 4);
                        for (int s = -1; s <= 1; s += 2) {
                            Vec3 x = side.scale(0.8).add(up.scale(0.6 * s)).normalize(), y = up.scale(0.8).subtract(side.scale(0.6 * s)).normalize();
                            a.plane(CRESCENT, 0, 0, seed + i, from.lerp(to, 0.2 + 0.25 * i), x.scale(2.6 * cut), y.scale(1.9 * cut), s > 0 ? second : color, cut * Mth.clamp(1.6F - (age - i * 2) / 12, 0, 1));
                        }
                    }
                }
                case 4 -> { // the caster falls apart into a flock of birds
                    for (int i = 0; i < 46; i++) {
                        float t = Mth.clamp((age - i * 0.12F) / 11, 0, 1);
                        double turn = i * 2.4, wide = 0.3 + i % 6 * 0.42;
                        Vec3 off = side.scale(Math.cos(turn) * wide).add(up.scale(Math.sin(turn) * wide * 0.8));
                        Vec3 p = from.lerp(to, ease(t)).add(off.scale(Math.sin(t * Math.PI) * 2 + 0.25));
                        float free = Math.max(0, age - i * 0.12F - 11); // there they fly off to all sides
                        Vec3 away = new Vec3(Math.cos(turn), 0.55 + i % 4 * 0.15, Math.sin(turn)).normalize();
                        p = p.add(away.scale(free * 0.34)).add(0, Math.sin(free * 0.3 + i) * 0.2, 0);
                        if (free > 0) off = away.scale(8);
                        bird(p, dir.add(off.scale(0.2)).normalize(), i, 0.75F, i % 5 == 0 ? GOLD : 0x3B1470, i % 5 == 0 ? GOLD : 0x7A3BD0);
                    }
                    if (age > 8) a.flat(WAVE, 0, grow(8, 10), seed, to.subtract(0, 0.95, 0), 5, 0, GOLD, 1 - (age - 8) / 20);
                }
                case 5 -> { // the world breaks like glass along the way
                    Vec3 middle = from.lerp(to, 0.5);
                    float tear = grow(1, 5) * Mth.clamp((life - age) / 14, 0, 1);
                    a.plane(RIFT | PRISM, 1, 0, seed, middle, dir.scale(length * 0.72 * grow(0, 4)), up.scale(2.3 * tear), color, 1);
                    a.plane(RIFT | PRISM, 1, 0, seed + 9, middle, dir.scale(length * 0.72 * grow(0, 4)), side.scale(2.0 * tear), color, 1);
                    for (int i = 0; i < 44; i++) {
                        Vec3 spot = from.lerp(to, (i * 0.618) % 1), out = side.scale(Math.cos(i * 2.4)).add(up.scale(Math.sin(i * 2.4)));
                        float t = Mth.clamp((age - 4) / 10, 0, 1), back = Mth.clamp((age - 20) / 10, 0, 1); // out, and together again
                        Vec3 p = spot.add(out.scale(0.8 + 3.6 * ease(t) * (1 - ease(back)))).lerp(to, ease(back));
                        double spin = age * 0.12 * (1 - back) + i;
                        Vec3 x = new Vec3(Math.cos(spin), Math.sin(spin * 0.7), Math.sin(spin)).normalize();
                        a.crystal(i % 2 == 0 ? PRISM : 0, seed + i, p, x, 0.7F + i % 4 * 0.3F, 0.2F + i % 3 * 0.08F, i % 3 == 0 ? second : color, 1 - back);
                    }
                    if (age > 26) a.board(RAYS | PRISM, 0, seed, to, 5 * grow(26, 8), 0, color, 1);
                }
                default -> {}
            }
        }

        /** Two wings that beat, and a body. */
        private void bird(Vec3 p, Vec3 way, int i, float size, int c, int glow) {
            Vec3 side = side(way);
            double flap = Math.sin(age * 0.9 + i * 1.3) * 0.75;
            for (int s = -1; s <= 1; s += 2) {
                Vec3 out = side.scale(s * Math.cos(flap)).add(0, Math.sin(flap), 0).subtract(way.scale(0.3)).normalize();
                a.blade(FEATHER, 0, i, p, out, way, size, size * 0.34F, c, 1);
            }
            a.strip(STREAM, i, p.add(way.scale(0.2)), p.subtract(way.scale(size * 1.3)), size * 0.16F, glow, 0.9F);
        }
        // ------------------------------------------------------------ Lunar Ward
        private void ward() {
            Vec3 middle = at.add(0, 1, 0);
            float open = grow(0, 7), size = 1.62F * open, seen = own ? 0.3F : 1;
            Vec3 up = new Vec3(0, 1, 0);
            if (rank == 3) size *= grow(6, 5);
            if (!own) switch (rank) {
                case 0 -> a.board(ORB, BUBBLE, seed, middle, size, 0, color, 0.6F);
                case 1 -> a.board(ORB, HEXES, seed, middle, size, 0, color, 0.85F);
                case 2, 3 -> {
                    a.board(ORB, HEXES, seed, middle, size * 1.05F, 0, color, 1);
                    if (rank == 3) a.board(ORB, BUBBLE, seed, middle, size * 1.3F, 0, second, 0.8F);
                }
                case 4 -> {
                    a.board(ORB, HEXES, seed, middle, size * 1.1F, 0, color, 0.9F);
                    a.board(ORB, BUBBLE, seed, middle, size * 1.35F, 0, GOLD, 0.75F);
                    a.board(RAYS, 0, seed, middle, 3.2F * open, 0, GOLD, 0.35F);
                }
                default -> {
                    a.board(ORB | PRISM, HEXES, seed, middle, size * 1.15F, 0, color, 1);
                    a.board(ORB | PRISM, BUBBLE, seed, middle, size * 1.75F, 0, second, 0.9F);
                    a.board(RAYS | PRISM, 0, seed, middle, 4.6F * open, 0, color, 0.4F);
                }
            }
            if (rank == 2) tilted(SIGIL, 2, middle, size * 1.35F, 0.12, 0, color, 0.9F * seen);
            if (rank == 3) for (int i = 0; i < 1; i++) tilted(SIGIL, i == 0 ? 2 : 1, middle, size * (1.45F - i * 0.1F), 0.5, i * Math.PI + age * 0.02, i == 0 ? color : second, 0.9F * seen);
            if (rank == 4) for (int i = 0; i < 1; i++) tilted(SIGIL, 4 - i, middle, size * (1.7F - i * 0.13F), 0.35 + i * 0.45, i * 2.1 + age * 0.035, i == 1 ? color : GOLD, 0.9F * seen);
            if (rank == SUPREME) {
                tilted(GALAXY, 0, middle, size * 2.3F, 0.3, age * 0.015, color, 0.8F * seen);
                for (int i = 0; i < 2; i++) tilted(SIGIL | PRISM, 5 - i, middle, size * (1.9F - i * 0.25F), 0.3 + i * 0.6, i * 2.1 - age * 0.03, color, 0.7F * seen);
            }
            if (rank == 3 && !own) for (int i = 0; i < 30; i++) { // plates fly in from all sides and close the shell
                float t = grow(i * 0.15F, 9);
                Vec3 dir = ball(i, 30), p = middle.add(dir.scale(1.66 + 5 * (1 - t))), x = side(dir);
                a.plane(SIGIL, 1, 0, seed + i, p, x.scale(0.42), x.cross(dir).normalize().scale(0.42), i % 2 == 0 ? color : second, t);
            }
            if (rank == 4) for (int i = 0; i < 12; i++) { // swords fall around the caster and stand guard
                float t = Mth.clamp((age - i * 0.7F) / 6, 0, 1), leave = Mth.clamp((age - life + 14) / 12, 0, 1);
                double turn = i * Mth.TWO_PI / 12 + (age > 12 ? (age - 12) * 0.035 : 0);
                Vec3 p = at.add(Math.cos(turn) * 2.7, 2.5 + 10 * (1 - t * t) + 12 * leave * leave, Math.sin(turn) * 2.7);
                a.upright(SWORD, 0, seed + i, p, new Vec3(0, -1, 0), 2.7F, 0.62F, i % 3 == 0 ? color : GOLD, own ? 0.6F : 1);
                if (t >= 1 && age - i * 0.7F < 14) a.flat(WAVE, 0, grow(6 + i * 0.7F, 8), seed + i, at.add(Math.cos(turn) * 2.7, 0.12, Math.sin(turn) * 2.7), 1.3F, 0, GOLD, 1 - (age - 6 - i * 0.7F) / 8);
            }
            if (rank == SUPREME) { // a sun over the caster, and its planets
                Vec3 sun = at.add(0, 3.6, 0);
                a.board(ORB | PRISM, SUN, seed, sun, 1.5F * open, 0, 0xFFE0A0, own ? 0.6F : 1);
                int[] tint = {0xFF9A6A, 0x8FD0FF, 0xC48BFF, 0x7CFFB0, 0xFFD27A, 0xFF8FC8, 0x9FA8FF};
                for (int i = 0; i < 7; i++) {
                    double r = (1.5 + i * 0.62) * grow(2 + i, 10), turn = i * 1.9 + age * (0.16 - i * 0.016), lean = 0.12 + i * 0.05;
                    Vec3 p = sun.add(Math.cos(turn) * r, Math.sin(turn) * r * lean, Math.sin(turn) * r);
                    Vec3[] path = new Vec3[12];
                    for (int k = 0; k < 12; k++) path[k] = sun.add(Math.cos(turn - k * 0.13) * r, Math.sin(turn - k * 0.13) * r * lean, Math.sin(turn - k * 0.13) * r);
                    a.path(STREAM, seed + i, path, 0.12F, 0.02F, tint[i], own ? 0.4F : 0.9F);
                    a.board(ORB, i % 3 == 0 ? SUN : i % 3 == 1 ? COSMOS : MOON, seed + i, p, (0.24F + i % 4 * 0.09F) * (i % 3 == 0 ? 1.7F : 1), 0, tint[i], 1);
                    if (i == 4) tilted(SIGIL, 0, p, 0.75F, 0.5, 0.4, tint[i], 1); // one has a ring
                }
            }
            int moons = rank < 1 || rank == SUPREME ? 0 : 1 + rank;
            for (int i = 0; i < moons; i++) {
                double t = Mth.TWO_PI * i / moons + age * 0.07;
                Vec3 p = middle.add(Math.cos(t) * size * (rank == SUPREME ? 1.75 : 1.35), Math.sin(age * 0.09 + i * 1.7) * 0.5, Math.sin(t) * size * (rank == SUPREME ? 1.75 : 1.35));
                a.glow(p, 0.62F, rank == 4 ? GOLD : color, 0.6F * seen);
                a.board(ORB, rank == SUPREME && i % 2 == 0 ? COSMOS : MOON, seed + i, p, (0.2F + rank * 0.025F) * open, 0, rank == 4 ? GOLD : color, own ? 0.7F : 1);
            }
        }

        // ------------------------------------------------------------ Glacial Lance
        private void lance() {
            Vec3 hand = show.from().add(0, 1.3, 0);
            float seen = own ? 0.45F : 1;
            int prism = rank == SUPREME ? PRISM : 0;
            for (Vec3 end : show.marks()) {
                Vec3 dir = end.subtract(hand).normalize(), begin = hand.add(dir.scale(own ? 1.8 : 0.8)), side = side(dir), up = side.cross(dir).normalize();
                double length = begin.distanceTo(end);
                if (rank == 4) bow(begin, dir, side, up);
                float shot = grow(rank == 4 ? 5 : 0, rank == SUPREME ? 9 : 4);
                Vec3 head = begin.lerp(end, shot);
                if (rank == SUPREME) dragon(begin, end, dir, side, up, false);
                if (rank == 3) for (int i = 0; i < 48; i++) { // a drill of ice that turns
                    double d = i / 48.0 * length * shot, t = i * 0.55 + i % 3 * 2.094 - age * 0.55, r = 0.95 * (1 - 0.75 * d / length) + 0.12;
                    Vec3 out = side.scale(Math.cos(t)).add(up.scale(Math.sin(t)));
                    a.crystal(0, seed + i, begin.add(dir.scale(d)).add(out.scale(r)), dir.add(out.scale(0.25)).normalize(), 1.1F, 0.14F, i % 3 == 0 ? second : color, 1);
                }
                if (rank != SUPREME) a.strip(BEAM | prism, seed, begin, head, 0.42F + rank * 0.13F, color, seen);
                if (rank == 3 || rank == 4) a.strip(STREAM, seed + 9, begin, head, 0.7F + rank * 0.1F, second, 0.4F * seen);
                if (rank == 4) a.strip(BEAM, seed + 3, begin, head, 0.24F, GOLD, seen);
                a.gate(SIGIL | prism, rank == 0 ? 0 : rank == 4 ? 4 : FROST, seed, begin, dir, (0.45F + rank * 0.17F) * grow(0, 4), rank == 4 ? GOLD : color, seen);
                a.glow(end, 0.9F + rank * 0.35F, color, 0.9F);
                // crystals break out of the beam behind its head
                if (rank > 0 && rank != 3 && rank != SUPREME) {
                    double step = 1.5 - rank * 0.17;
                    int n = 0;
                    for (double d = own ? 3 : 1; d < length; d += step, n++) {
                        float grown = grow(1 + (float) d * 0.22F, 3);
                        if (grown <= 0) break;
                        double t = n * 2.4 + seed;
                        Vec3 out = side.scale(Math.cos(t)).add(up.scale(Math.sin(t))).add(dir.scale(0.8)).normalize();
                        a.crystal(rank == SUPREME && n % 2 == 0 ? PRISM : 0, seed + n, begin.add(dir.scale(d)), out, (0.55F + rank * 0.14F + n % 3 * 0.15F) * grown, 0.11F + rank * 0.016F, rank == 4 && n % 3 == 0 ? GOLD : n % 2 == 0 ? color : second, own ? 0.7F : 1);
                    }
                }
                if (rank >= 2) for (int i = 0; i < 10 + rank * 5; i++) { // snow winds around it
                    double d = i / (10.0 + rank * 5) * length * shot, t = i * 0.7 + age * 0.3, r = 0.5 + rank * 0.07;
                    a.board(FLAKE | prism, 0, 0, begin.add(dir.scale(d)).add(side.scale(Math.cos(t) * r)).add(up.scale(Math.sin(t) * r)), 0.13F + i % 3 * 0.04F, age * 0.1F + i, color, 0.9F * seen);
                }
                if (rank >= 4) for (int i = 1; i * 6 < length; i++) a.gate(SIGIL | prism, rank == 4 ? 2 : FROST, seed + i, begin.add(dir.scale(i * 6)), dir, (rank == 4 ? 0.7F : 0.9F) * grow(i, 5), rank == 4 ? GOLD : color, 0.7F * seen);
                // where it ends
                float burst = grow(3, 5);
                if (rank >= 2) a.gate(SIGIL | prism, FROST, seed, end.subtract(dir.scale(0.1)), dir, (0.8F + rank * 0.35F) * burst, color, 1);
                if (rank >= 3) for (int i = 0; i < 5 + rank * 2; i++) {
                    Vec3 out = ball(i, 5 + rank * 2).subtract(dir.scale(0.55)).normalize();
                    a.crystal(rank == SUPREME && i % 2 == 0 ? PRISM : 0, seed + i * 3, end, out, (0.9F + rank * 0.26F + i % 3 * 0.3F) * burst, 0.18F + rank * 0.03F, i % 3 == 0 ? second : color, 1);
                }
                if (rank == SUPREME) a.board(RAYS | PRISM, 0, seed, end, 4.2F * burst, 0, color, 0.8F);
            }
        }

        /** A bow of light as tall as a house: drawn for a moment, then the arrow is gone. */
        private void bow(Vec3 hand, Vec3 dir, Vec3 side, Vec3 up) {
            float pull = age < 5 ? ease(age / 5) : 0, open = grow(0, 4), quiver = age > 5 ? Mth.sin(age * 2.2F) * 0.14F * Math.max(0, 1 - (age - 5) / 10) : 0;
            Vec3 grip = hand.add(dir.scale(0.9));
            Vec3[] wood = new Vec3[21];
            for (int i = 0; i <= 20; i++) {
                double t = (i - 10) / 10.0;
                wood[i] = grip.add(up.scale(t * 4.4 * open)).subtract(dir.scale(t * t * (1.9 + pull * 0.8))).add(dir.scale(Math.abs(t) > 0.85 ? (Math.abs(t) - 0.85) * 4.5 : 0));
            }
            a.path(BEAM, seed, wood, 0.6F, 0.6F, GOLD, own ? 0.5F : 1);
            a.path(STREAM, seed + 3, wood, 0.55F, 0.3F, color, own ? 0.3F : 0.7F);
            Vec3 knot = grip.subtract(dir.scale(1.4 + pull * 1.7 + quiver));
            a.strip(BEAM, seed, wood[0], knot, 0.09F, 0xFFFFFF, own ? 0.4F : 1);
            a.strip(BEAM, seed, wood[20], knot, 0.09F, 0xFFFFFF, own ? 0.4F : 1);
            for (int s = -1; s <= 1; s += 2) a.gate(SIGIL, 4, seed, grip.add(up.scale(s * 1.5)), dir, 0.7F * open, GOLD, own ? 0.4F : 1);
            Vec3 arrow = age < 5 ? knot : knot.add(dir.scale((age - 5) * 5.5));
            if (age < 11) {
                a.upright(SWORD, 0, seed, arrow, dir, 3.6F, 0.55F, 0xCFF2FF, 1);
                a.crystal(0, seed, arrow.add(dir.scale(2.4)), dir, 1.9F, 0.34F, color, 1);
                a.strip(STREAM, seed, arrow.add(dir.scale(2)), arrow.subtract(dir.scale(3)), 0.6F, color, age < 5 ? 0.4F : 1);
            }
        }

        /** A long dragon that winds from here to there: of ice, or of lightning. */
        private void dragon(Vec3 from, Vec3 to, Vec3 dir, Vec3 side, Vec3 up, boolean storm) {
            double length = from.distanceTo(to), front = age * 0.95, body = 13;
            Vec3[] spine = new Vec3[26];
            for (int k = 0; k < spine.length; k++) {
                double d = Mth.clamp(front - k * body / 25, -1, length + 5), wild = Math.min(1, Math.max(0, d) / 3);
                spine[k] = from.add(dir.scale(d)).add(side.scale(Math.sin(d * 0.5 + age * 0.05) * 1.7 * wild)).add(up.scale((Math.cos(d * 0.42) * 1.1 + 1.6) * wild)).add(0, d > length ? (d - length) * 1.2 : 0, 0);
            }
            scales(spine, storm, 1.45F);
        }

        private void scales(Vec3[] spine, boolean storm, float big) {
            int main = storm ? color : 0x58B4F0;
            a.path(storm ? BOLT : STREAM | PRISM, seed, spine, 1.0F * big, 0.2F * big, color, 1);
            a.path(BEAM | PRISM, seed + 5, spine, 0.75F * big, 0.08F * big, storm ? color : 0x3FA0E8, 0.95F);
            if (storm) a.path(BOLT | PRISM, seed + 9, spine, 1.7F * big, 0.5F * big, second, 1);
            for (int k = 1; k < spine.length - 1; k++) { // the crest
                Vec3 way = spine[k - 1].subtract(spine[k + 1]);
                if (way.lengthSqr() < 1.0E-4) continue;
                way = way.normalize();
                Vec3 s = side(way), top = s.cross(way).normalize();
                float l = (0.95F - k * 0.028F) * big;
                if (k % 2 == 1) a.crystal(0, seed + k, spine[k], top.subtract(way.scale(0.9)).normalize(), l, 0.13F * big, main, 1);
                if (k % 2 == 0) for (int i = -1; i <= 1; i += 2) a.crystal(0, seed + k, spine[k], s.scale(i).subtract(way.scale(0.9)).subtract(top.scale(0.3)).normalize(), l * 0.75F, 0.12F * big, k % 4 == 0 ? second : main, 1);
            }
            Vec3 head = spine[0], way = head.subtract(spine[2]);
            if (way.lengthSqr() < 1.0E-4) return;
            way = way.normalize();
            Vec3 s = side(way), top = s.cross(way).normalize();
            float jaw = 0.22F + 0.2F * Math.abs(Mth.sin(age * 0.35F));
            a.crystal(PRISM, seed, head.subtract(way.scale(0.5 * big)), way.add(top.scale(jaw)).normalize(), 1.9F * big, 0.42F * big, main, 1);
            a.crystal(PRISM, seed + 3, head.subtract(way.scale(0.4 * big)), way.subtract(top.scale(jaw)).normalize(), 1.45F * big, 0.3F * big, main, 1);
            for (int i = -1; i <= 1; i += 2) {
                a.crystal(0, seed + 4, head.add(s.scale(0.25 * i * big)), top.scale(0.75).subtract(way).add(s.scale(0.45 * i)).normalize(), 1.7F * big, 0.17F * big, second, 1);
                a.spark(head.add(way.scale(0.35 * big)).add(top.scale(0.32 * big)).add(s.scale(0.27 * i * big)), 0.75F * big, i + 2, 0xFFFFFF, 1);
                Vec3[] whisker = new Vec3[8];
                for (int k = 0; k < 8; k++) whisker[k] = head.add(way.scale(0.9 * big)).add(s.scale(i * (0.3 + k * 0.13) * big)).subtract(way.scale(k * 0.36 * big)).add(top.scale(Math.sin(age * 0.3 + k * 0.7) * 0.22 * big));
                a.path(STREAM | PRISM, seed + i + 2, whisker, 0.13F * big, 0.03F, color, 1);
                Vec3 wing = spine[6].add(s.scale(0.2 * i)); // small wings that beat
                double flap = 0.45 + Math.sin(age * 0.5) * 0.6;
                for (int f = 0; f < 6; f++) {
                    Vec3 out = s.scale(i * Math.cos(flap - f * 0.1)).add(top.scale(Math.sin(flap - f * 0.1))).subtract(way.scale(0.15 + f * 0.3)).normalize();
                    a.blade(FEATHER | PRISM, 0, seed + f, wing.subtract(way.scale(f * 0.12)), out, out.cross(way).normalize(), (2.6F - f * 0.25F) * big, 0.3F * big, f % 2 == 0 ? main : color, 0.95F);
                }
            }
            a.glow(head, 1.6F * big, color, 0.3F);
        }

        // ------------------------------------------------------------ Frost Nova
        private void nova() {
            float reach = rank >= 3 ? 10 : 7, run = grow(0, 12), part = Mth.clamp(age / 18, 0, 1);
            Vec3 foot = show.from().add(0, 0.09, 0);
            int prism = rank == SUPREME ? PRISM : 0;
            a.flat(WAVE | prism, 0, run, seed, foot, reach, 0, color, 1 - part * 0.7F);
            if (rank >= 2) a.flat(SIGIL | prism, FROST, 0, seed, foot.add(0, 0.04, 0), reach * 0.94F * run, 0, color, 0.65F);
            if (rank >= 3) for (int i = 0; i < 10; i++) { // mist creeps after the wave
                double t = i * 0.628 + seed;
                a.board(SMOKE, 0, seed + i * 7, foot.add(Math.cos(t) * reach * 0.6 * run, 0.5, Math.sin(t) * reach * 0.6 * run), 1.9F * run, 0, 0xCFE6FF, 0.35F);
            }
            int rings = rank == 0 ? 1 : 1 + rank / 2;
            for (int ring = 1; ring <= rings; ring++) {
                float far = reach * ring / (rings + 0.3F), grown = grow(12 * far / reach * 0.55F, 4);
                if (grown <= 0) continue;
                int count = (int) (far * (0.9F + rank * 0.17F)) + 5;
                for (int i = 0; i < count; i++) {
                    double t = Mth.TWO_PI * i / count + ring * 0.5;
                    Vec3 out = new Vec3(Math.cos(t), 0, Math.sin(t));
                    float wild = 0.65F + 0.7F * Math.floorMod(i * 7 + ring * 3 + seed, 5) / 4;
                    a.crystal(rank == SUPREME && i % 2 == 0 ? PRISM : 0, seed + i * 3, foot.add(out.scale(far)), out.scale(0.3).add(0, 1, 0).normalize(), (0.8F + rank * 0.3F) * wild * grown, 0.15F + rank * 0.035F, rank == 4 && i % 4 == 0 ? GOLD : rank >= 3 && i % 3 == 0 ? second : color, 1);
                }
            }
            if (rank == 3) for (int i = 0; i < 26; i++) { // icicles fall out of the air and shatter
                double t = i * 2.4 + seed, r = reach * Math.sqrt((i + 0.5) / 26);
                float fall = (age - 2 - i * 0.55F) / 6;
                Vec3 ground = foot.add(Math.cos(t) * r, 0, Math.sin(t) * r);
                if (fall >= 0 && fall < 1) {
                    a.crystal(0, seed + i, ground.add(0, 9 * (1 - fall * fall) + 1.5, 0), new Vec3(0, -1, 0), 1.6F, 0.24F, i % 3 == 0 ? second : color, 1);
                    a.strip(STREAM, i, ground.add(0, 9 * (1 - fall * fall) + 1, 0), ground.add(0, 9 * (1 - fall * fall) + 4, 0), 0.3F, color, 0.8F);
                } else if (fall >= 1 && fall < 3) for (int k = 0; k < 5; k++) {
                    double u = k * 1.257;
                    a.crystal(0, k, ground.add(Math.cos(u) * (fall - 1) * 1.1, Math.sin((fall - 1) * 1.57) * 0.9, Math.sin(u) * (fall - 1) * 1.1), new Vec3(Math.cos(u), 1, Math.sin(u)).normalize(), 0.4F, 0.08F, color, 1.5F - fall * 0.5F);
                }
            }
            if (rank == 4) { // a sword of ice as tall as a tower falls beside the caster
                Vec3 flat = look.multiply(1, 0, 1), way = flat.lengthSqr() < 0.001 ? new Vec3(0, 0, 1) : flat.normalize(), spot = foot.add(way.scale(4));
                float fall = Mth.clamp(age / 6, 0, 1), high = 20 * (1 - fall * fall);
                a.upright(SWORD, 0, seed, spot.add(0, high + 11, 0), new Vec3(0, -1, 0), 12.5F, 2.9F, 0xBFEFFF, 1);
                a.flat(SIGIL, 4, 0, seed, spot.add(0, high + 8.5, 0), 2.6F * grow(0, 5), 0, GOLD, 1);
                if (fall < 1) a.strip(STREAM, seed, spot.add(0, high + 2, 0), spot.add(0, high + 22, 0), 2, color, 1);
                else {
                    a.flat(CRACK, 0, grow(6, 5), seed, spot, 6, 0, color, 1);
                    for (int i = 0; i < 14; i++) {
                        double t = i * 0.449;
                        Vec3 out = new Vec3(Math.cos(t), 0, Math.sin(t));
                        a.crystal(0, seed + i, spot.add(out.scale(1.2 + i % 2 * 0.7)), out.add(0, 1.1, 0).normalize(), (3.4F - i % 2) * grow(6, 4), 0.4F, i % 3 == 0 ? GOLD : i % 3 == 1 ? color : second, 1);
                    }
                }
            }
            if (rank == SUPREME) for (int i = 0; i < 36; i++) { // a cathedral of ice grows around the caster
                boolean tall = i % 3 == 0;
                double t = i * Mth.TWO_PI / 36, r = tall ? 8.3 : 9.4 + i % 2 * 0.7;
                float up = grow(5 + i % 12 * 0.8F, 8);
                Vec3 out = new Vec3(Math.cos(t), 0, Math.sin(t));
                a.crystal(PRISM, seed + i, foot.add(out.scale(r)), new Vec3(-out.x * 0.14, 1, -out.z * 0.14).normalize(), (tall ? 9.5F : 5.2F) * up, tall ? 0.85F : 0.55F, tall ? color : second, 1);
                if (tall) { // arches up to the middle
                    Vec3[] arch = new Vec3[12];
                    for (int k = 0; k < 12; k++) arch[k] = foot.add(out.scale(r * (1 - k / 11.0))).add(0, 7.5 * up + Math.sin(k / 11.0 * 1.57) * 4 * up, 0);
                    a.path(BEAM | PRISM, seed + i, arch, 0.3F, 0.2F, color, 0.8F);
                }
            }
            if (rank >= 4 && !own) for (int layer = 0; layer < rank - 2; layer++) for (int i = 0; i < 8; i++) { // a flower of ice around the caster
                double t = Mth.TWO_PI * i / 8 + layer * 0.39;
                Vec3 out = new Vec3(Math.cos(t), 0, Math.sin(t));
                a.crystal(prism, seed + i, foot.add(out.scale(1.5 + layer * 0.5)), out.scale(0.6 + layer * 0.5).add(0, 1, 0).normalize(), (2.6F - layer * 0.4F) * grow(3 + layer * 2, 6), 0.32F, layer == 0 ? color : rank == 4 ? GOLD : second, 0.95F);
            }
            int snow = rank * rank * 3;
            for (int i = 0; i < snow; i++) {
                double t = i * 2.4, r = reach * Math.sqrt((i + 0.5) / snow), y = 5.5 - (age * (0.05 + i % 4 * 0.012) + i * 0.83) % 5.5;
                a.board(FLAKE | (i % 2 == 0 ? prism : 0), 0, 0, foot.add(Math.cos(t + age * 0.008) * r, y, Math.sin(t + age * 0.008) * r), 0.11F + i % 4 * 0.04F, age * 0.05F + i, color, 0.85F);
            }
            if (rank == SUPREME) { // the sky answers with the same sign
                a.flat(SIGIL | PRISM, FROST, 0, seed, foot.add(0, 11.6, 0), 7 * grow(2, 12), 0, color, 0.6F);
                a.board(ORB | PRISM, SUN, seed, foot.add(0, 11.8, 0), 2.6F * grow(12, 10), 0, color, 1);
                a.tube(AURORA | PRISM, 16, seed, foot, reach * run, reach * run * 1.1F, 6.5F * grow(3, 10), color, own ? 0.3F : 0.8F);
            }
        }

        // ------------------------------------------------------------ Chain Lightning
        private void lightning() {
            Vec3 last = show.from().add(0, 1.3, 0).add(look.scale(own ? 1.6 : 0.6));
            int prism = rank == SUPREME ? PRISM : 0, n = 0;
            float strong = age < 14 + rank * 3 ? 1 : 0.35F;
            a.gate(SIGIL | prism, rank, seed, last, look, (0.35F + rank * 0.15F) * grow(0, 3), rank == 4 ? GOLD : color, own ? 0.35F : 1);
            for (Vec3 mark : show.marks()) {
                Vec3 below = mark.subtract(0, 0.85, 0);
                for (int i = 0; i <= Math.min(3, rank); i++) a.strip(BOLT | prism, seed + n * 11 + i * 23, last, mark, 0.6F + rank * 0.12F + i * 0.15F, i % 2 == 0 ? color : second, strong * (i == 0 ? 1 : 0.8F));
                a.glow(mark, 1.2F + rank * 0.3F, color, 0.8F * strong);
                a.spark(mark, 0.9F + rank * 0.25F, n, WHITE, strong);
                if (rank >= 2) a.flat(SIGIL | prism, rank, 0, seed + n, below, (0.7F + rank * 0.28F) * grow(n, 4), 0, rank == 4 ? GOLD : color, 1);
                if (rank >= 3) { // a ball of lightning around everybody it hits
                    a.board(ORB | prism, PLASMA, seed + n, mark, 1.15F * grow(n, 4), 0, second, 0.55F * strong);
                    for (int i = 0; i < rank; i++) a.strip(BOLT | prism, seed + i * 7 + n, mark, mark.add(ball(i * 3 + n, 17).scale(1.7)), 0.4F, color, strong);
                }
                if (rank == 3) { // a spear of lightning
                    float fly = Mth.clamp((age - n) / 4, 0, 1);
                    Vec3 way = mark.subtract(last).normalize(), tip = last.lerp(mark, fly);
                    a.upright(SWORD, 0, seed + n, tip.subtract(way.scale(3)), way, 3.4F, 0.6F, 0xFFF2B0, age - n < 9 ? 1 : 0);
                    for (int i = 0; i < 9 && fly >= 1; i++) a.strip(BOLT, seed + i * 7 + n, mark, mark.add(ball(i, 9).scale(3.2)), 0.7F, i % 2 == 0 ? color : second, 1 - (age - n) / 24);
                }
                if (rank == 4) { // a golden sword out of the clouds
                    float fall = Mth.clamp((age - 2 - n * 1.5F) / 5, 0, 1);
                    a.upright(SWORD, 0, seed + n, below.add(0, 14 * (1 - fall * fall) + 6.4, 0), new Vec3(0, -1, 0), 7, 1.6F, GOLD, 1);
                    if (fall >= 1) a.flat(CRACK, 0, grow(7 + n * 1.5F, 5), seed + n, below.add(0, 0.06, 0), 2.6F, 0, color, 1);
                }
                if (rank >= 4) { // the sky answers
                    Vec3 cloud = mark.add(Math.sin(n * 2.1) * 2.5, 15, Math.cos(n * 1.7) * 2.5);
                    for (int i = 0; i < rank - 2; i++) a.strip(BOLT | prism, seed + n * 5 + i * 31, cloud, below, 1.5F + i * 0.5F, rank == 4 ? GOLD : i == 0 ? color : second, strong);
                    a.strip(BEAM | prism, seed, cloud, below, 0.8F, rank == 4 ? GOLD : color, 0.35F * strong);
                    float part = Mth.clamp((age - n) / 12, 0, 1);
                    a.flat(WAVE | prism, 0, ease(part), seed + n, below.add(0, 0.05, 0), 4.2F, 0, color, 1 - part);
                }
                last = mark;
                n++;
            }
            if (rank < 4 || show.marks().isEmpty()) return;
            Vec3 storm = show.from().add(show.marks().get(0)).scale(0.5).add(0, 14, 0); // clouds that turn around a sign
            float open = grow(0, 10), wide = rank == 4 ? 6 : 10;
            for (int i = 0; i < 12; i++) {
                double t = i * 0.524 + age * 0.03;
                a.board(SMOKE, 0, seed + i * 5, storm.add(Math.cos(t) * wide * 0.7 * open, Math.sin(i * 1.3) * 0.6, Math.sin(t) * wide * 0.7 * open), wide * 0.45F, 0, 0x2A2F55, 0.6F);
            }
            a.flat(SIGIL | prism, rank, 0, seed, storm, wide * open, 0, rank == 4 ? GOLD : color, 1);
            if (rank != SUPREME) return;
            a.flat(GALAXY, 0, 0, seed, storm.add(0, 0.6, 0), wide * 1.25F * open, 0, second, 0.95F);
            // a dragon of lightning comes down, hunts through everybody and climbs back
            List<Vec3> way = new ArrayList<>();
            for (int i = 0; i < 6; i++) way.add(storm.add(Math.cos(i * 1.1) * (6 - i * 0.6), -i * 1.7, Math.sin(i * 1.1) * (6 - i * 0.6)));
            for (Vec3 mark : show.marks()) way.add(mark.add(0, 0.7, 0));
            for (int i = 0; i < 5; i++) way.add(way.get(way.size() - 1).add(Math.cos(i) * 2.5, 2.8, Math.sin(i) * 2.5));
            Vec3[] spine = new Vec3[30];
            double front = Math.min(way.size() - 1.01, age * 0.45); // must be up again before the show ends
            for (int k = 0; k < spine.length; k++) spine[k] = along(way, Math.max(0, front - k * 0.12));
            scales(spine, true, 1.5F);
        }

        /** A smooth way through all the places. */
        private static Vec3 along(List<Vec3> way, double t) {
            int i = Mth.clamp((int) t, 0, way.size() - 2);
            double u = t - i, u2 = u * u, u3 = u2 * u;
            Vec3 p0 = way.get(Math.max(0, i - 1)), p1 = way.get(i), p2 = way.get(i + 1), p3 = way.get(Math.min(way.size() - 1, i + 2));
            return p1.scale(2).add(p2.subtract(p0).scale(u)).add(p0.scale(2).subtract(p1.scale(5)).add(p2.scale(4)).subtract(p3).scale(u2)).add(p1.scale(3).subtract(p0).subtract(p2.scale(3)).add(p3).scale(u3)).scale(0.5);
        }

        // ------------------------------------------------------------ Gale Leap
        private void gale() {
            Vec3 foot = show.from().add(0, 0.05, 0);
            float open = grow(0, 6);
            int prism = rank == SUPREME ? PRISM : 0;
            for (int i = 0; i < 1 + (rank + 1) / 2; i++) a.tube(WIND | prism, i * 4, seed + i * 9, foot, (0.5F + i * 0.45F) * open, (1.1F + rank * 0.22F + i * 0.8F) * open, (1.8F + rank * 0.55F - i * 0.4F) * grow(0, 8), i % 2 == 0 ? color : second, own ? 0.4F : 0.9F);
            ring(foot.add(0, 0.05, 0), 2 + rank * 0.9F, 9, color);
            for (int i = 0; i < 4 + rank; i++) {
                double t = i * 6.283 / (4 + rank);
                a.board(SMOKE, 0, seed + i * 9, foot.add(Math.cos(t) * (0.6 + rank * 0.3) * open, 0.25, Math.sin(t) * (0.6 + rank * 0.3) * open), 0.75F, 0, 0xE6F2FF, 0.4F * (1 - age / life));
            }
            if (rank >= 3) for (int i = 0; i < rank * 5; i++) { // feathers that sail down
                double t = i * 2.4 + age * 0.03, r = 0.8 + i % 5 * 0.45, y = 3.6 - (age * 0.05 + i * 0.41) % 3.4;
                Vec3 dir = new Vec3(Math.cos(t * 1.7), 0.35 * Math.sin(age * 0.12 + i), Math.sin(t * 1.7)).normalize();
                a.blade(FEATHER | prism, 0, i, foot.lerp(at, i % 4 / 4.0).add(Math.cos(t) * r, y, Math.sin(t) * r), dir, new Vec3(-dir.z, 0.2, dir.x).normalize(), 0.55F, 0.11F, rank == 4 && i % 2 == 0 ? GOLD : color, 0.9F);
            }
            if (rank < 2 || own) return;
            Vec3 flat = look.multiply(1, 0, 1), way = flat.lengthSqr() < 0.001 ? new Vec3(0, 0, 1) : flat.normalize(), back = at.add(0, 1.3, 0).subtract(way.scale(0.32));
            switch (rank) {
                case 2 -> wings(back, way, 5, 1.5F, 0.15, 0, color, 0);
                case 3 -> wings(back, way, 8, 2.3F, 0.1, 0, color, second);
                case 4 -> phoenix(back, way);
                default -> { // six wings and a halo, rings where the air broke, and storms that follow
                    for (int i = 0; i < 5; i++) {
                        float t = Mth.clamp((age - i * 2) / 12, 0, 1);
                        if (t <= 0 || t >= 1) continue;
                        Vec3 p = show.from().add(0, 1.2 + i * 0.7, 0).add(look.scale(i * 2.6)), s = side(look);
                        a.plane(WAVE | PRISM, 0, ease(t), seed + i, p, s.scale(4.5), s.cross(look).normalize().scale(4.5), color, 1 - t);
                    }
                    for (int i = 0; i < 4; i++) {
                        double t = i * 1.571 + age * 0.09, r = 2.5 + age * 0.09;
                        Vec3 p = foot.add(Math.cos(t) * r, 0, Math.sin(t) * r);
                        for (int k = 0; k < 4; k++) a.tube(WIND | PRISM, k * 4, seed + i * 5 + k, p.add(Math.sin(age * 0.2 + k) * 0.15 * k, k * 1.5 * open, Math.cos(age * 0.2 + k) * 0.15 * k), 0.25F + k * 0.3F, 0.6F + k * 0.32F, 2 * open, i % 2 == 0 ? color : second, 0.9F);
                    }
                    wings(back, way, 11, 4.2F, 0.35, PRISM, color, second);
                    wings(back.subtract(0, 0.15, 0), way, 9, 3.4F, -0.45, PRISM, second, color);
                    wings(back.subtract(0, 0.35, 0), way, 7, 2.5F, -1.1, PRISM, color, GOLD);
                    a.gate(SIGIL | PRISM, 5, seed, at.add(0, 2.25, 0).subtract(way.scale(0.45)), way, 1.05F * open, color, 1);
                    a.gate(RAYS | PRISM, 0, seed, back.subtract(way.scale(0.4)), way, 5 * open, color, 0.6F);
                }
            }
        }

        /** A golden bird as large as a house that carries the caster. */
        private void phoenix(Vec3 back, Vec3 way) {
            wings(back, way, 13, 5.2F, 0.12 + Math.sin(age * 0.3) * 0.25, 0, GOLD, 0xFF9A3A);
            Vec3 side = side(way);
            for (int i = -3; i <= 3; i++) { // the tail
                Vec3[] path = new Vec3[14];
                for (int k = 0; k < 14; k++) {
                    double p = k / 13.0;
                    path[k] = back.subtract(way.scale(p * 5.5)).add(side.scale(i * p * 0.75)).add(0, -p * 1.5 + Math.sin(age * 0.25 - p * 5 + i) * 0.35 * p, 0);
                }
                a.path(STREAM, seed + i + 4, path, 0.4F, 0.12F, i % 2 == 0 ? GOLD : 0xFF8A2A, 1);
                a.upright(FEATHER, 0, seed + i + 4, path[9], path[13].subtract(path[9]).normalize(), 1.7F, 0.32F, i % 2 == 0 ? GOLD : 0xFFE0A0, 1);
            }
            Vec3[] neck = new Vec3[9];
            for (int k = 0; k < 9; k++) neck[k] = back.add(way.scale(0.2 + k * 0.2)).add(0, 0.8 + Math.sin(k * 0.3) * 1.3, 0);
            a.path(BEAM, seed, neck, 0.75F, 0.4F, GOLD, 1);
            Vec3 head = neck[8];
            a.board(ORB, SUN, seed, head, 0.8F, 0, GOLD, 1);
            a.crystal(0, seed, head.add(way.scale(0.15)), way.subtract(0, 0.25, 0).normalize(), 0.8F, 0.17F, 0xFFE9B0, 1);
            for (int i = -1; i <= 1; i++) a.blade(FEATHER, 0, seed + i + 1, head, new Vec3(0, 1, 0).subtract(way.scale(0.9)).add(side.scale(i * 0.4)).normalize(), side, 0.95F, 0.14F, 0xFF9A3A, 1);
            for (int i = 0; i < 14; i++) a.upright(FIRE, 0, seed + i * 5, back.add(side.scale((i - 6.5) * 0.62)).add(0, 0.2 + Math.abs(i - 6.5) * 0.12, 0).subtract(way.scale(0.35)), new Vec3(0, 1, 0).subtract(way.scale(0.8)).normalize(), 1.4F, 0.45F, 0xFF9A3A, 0.7F);
        }

        /** Two rows of feathers on each side; the long ones on top. */
        private void wings(Vec3 back, Vec3 way, int feathers, float length, double lift, int prism, int c, int tips) {
            Vec3 side = side(way);
            float beat = Mth.sin(age * 0.3F) * 0.16F, open = grow(0, 7);
            for (int s = -1; s <= 1; s += 2) for (int row = 0; row < 2; row++) for (int i = 0; i < feathers; i++) {
                double part = i / (double) (feathers - 1), t = (0.95 - part * 1.55) * open + lift + beat * (1 - part * 0.5);
                Vec3 out = side.scale(s * Math.cos(t)).add(0, Math.sin(t), 0).subtract(way.scale(0.28 + row * 0.1)).normalize();
                float l = length * (1 - 0.45F * (float) (part * part)) * (row == 0 ? 1 : 0.55F) * (0.4F + 0.6F * open);
                Vec3 root = back.add(side.scale(s * (0.14 + part * 0.12))).subtract(0, part * 0.35, 0).subtract(way.scale(row * 0.03));
                a.blade(FEATHER | prism, 0, seed + i, root, out, out.cross(way).normalize(), l, l * 0.115F + 0.05F, tips != 0 && (i + row) % 2 == 1 ? tips : c, row == 0 ? 0.9F : 0.75F);
            }
        }

        // ------------------------------------------------------------ Spore Burst
        private void spores() {
            if (show.marks().isEmpty()) return;
            Vec3 foot = show.marks().get(0).add(0, 0.1, 0);
            float wide = rank >= 3 ? 7 : 4.5F, open = grow(0, 9);
            int prism = rank == SUPREME ? PRISM : 0;
            ring(foot, wide, 14, color);
            for (int i = 0; i < 9 + rank; i++) { // the cloud
                double t = i * 2.4 + age * 0.006, r = wide * 0.75 * Math.sqrt((i + 0.4) / (9.0 + rank)) * open;
                a.board(SMOKE, 0, seed + i * 7, foot.add(Math.cos(t) * r, 1.1 + i % 3 * 0.45, Math.sin(t) * r), wide * 0.36F * open, 0, i % 3 == 2 && rank >= 3 ? second : color, 0.42F);
            }
            motes(foot, wide * 0.8F, 14 + rank * 12, 3 + rank * 0.4F, color, 0.13F);
            switch (rank) {
                case 1 -> flower(foot, 6, 1.5F, 0.6F, 0, color, 0);
                case 2 -> {
                    a.flat(POOL, 0, 0, seed, foot, wide * 0.7F * open, 0, color, 0.8F);
                    flower(foot, 8, 2.1F, 0.75F, 0, second, 0);
                    flower(foot, 6, 1.5F, 0.35F, 0.3, color, 0);
                }
                case 3 -> {
                    a.flat(SIGIL, 3, 0, seed, foot, wide * 0.8F * open, 0, color, 0.9F);
                    for (int i = 0; i < 3; i++) flower(foot, 9 - i * 2, 3.1F - i * 0.6F, 0.95F - i * 0.3F, i * 0.3, i == 1 ? second : color, 0);
                    a.glow(foot.add(0, 1, 0), 1.6F * open, 0xF6FFB0, 0.8F);
                    thorns(foot, 14, wide * 0.72F, 4.2F, color, second);
                }
                case 4 -> {
                    a.flat(SIGIL, 4, 0, seed, foot, wide * 0.9F * open, 0, GOLD, 0.95F);
                    for (int i = 0; i < 4; i++) bud(foot, 11 - i * 2, 5.4F - i * 0.8F, 1.08F - i * 0.27F, i * 0.3, i % 2 == 0 ? GOLD : second, 0, 10);
                    thorns(foot, 18, wide * 0.85F, 5, 0xB8E04A, GOLD);
                    if (age > 11) {
                        fountain(foot.add(0, 1.2, 0), 60, 7, GOLD, 0);
                        a.board(RAYS, 0, seed, foot.add(0, 1.8, 0), 6 * grow(11, 6), 0, GOLD, 0.9F);
                        ring2(foot, wide * 1.3F, 11, 12, GOLD);
                    }
                }
                case 5 -> {
                    a.flat(GALAXY, 0, 0, seed, foot, wide * 1.15F * open, 0, color, 0.9F);
                    a.flat(SIGIL | PRISM, 5, 0, seed, foot.add(0, 0.06, 0), wide * open, 0, color, 1);
                    for (int i = 0; i < 6; i++) flower(foot, 13 - i, 5.4F - i * 0.75F, 1.12F - i * 0.2F, i * 0.27 + age * 0.004, i % 2 == 0 ? second : color, PRISM);
                    tree(foot, 1.5F);
                    thorns(foot, 20, wide * 0.95F, 5, color, second);
                    a.tube(AURORA | PRISM, 14, seed, foot, wide * open, wide * 1.2F * open, 5.5F * grow(3, 10), color, 0.7F);
                    fountain(foot.add(0, 2.4, 0), 50, 7, second, PRISM);
                    butterflies(foot.add(0, 2.2, 0), 14, wide * 0.7F);
                }
                default -> {}
            }
        }

        // ------------------------------------------------------------ Life Bloom
        private void bloom() {
            Vec3 foot = at.add(0, 0.1, 0);
            float seen = own ? 0.6F : 1;
            a.flat(GLOW, 0, 0, 0, foot, (2 + rank * 0.6F) * grow(0, 8), 0, color, 0.7F);
            float keep = a.fade;
            a.fade *= seen;
            switch (rank) {
                case 0 -> flower(foot, 5, 0.9F, 0.9F, 0, color, 0);
                case 1 -> {
                    flower(foot, 7, 1.4F, 0.95F, 0, color, 0);
                    flower(foot, 5, 1.0F, 0.6F, 0.4, WHITE, 0);
                }
                case 2 -> {
                    for (int i = 0; i < 2; i++) flower(foot, 9 - i * 2, 2.0F - i * 0.5F, 1.05F - i * 0.35F, i * 0.35, i == 0 ? color : 0xFFD9F0, 0);
                    fall(foot, 14, 2.2F, 3, 0);
                }
                case 3 -> {
                    for (int i = 0; i < 3; i++) bud(foot, 11 - i * 2, 3.7F - i * 0.6F, 1.12F - i * 0.27F, i * 0.33, i == 1 ? second : color, 0, 8);
                    if (age > 9) ring2(foot, 7, 9, 12, color);
                    vines(foot, 4, 2.4F, 2.8F);
                    fall(foot, 26, 3, 4, 0);
                }
                case 4 -> { // a golden lotus
                    for (int i = 0; i < 4; i++) bud(foot, 13 - i * 2, 4.3F - i * 0.65F, 1.18F - i * 0.24F, i * 0.31, i % 2 == 0 ? GOLD : color, 0, 7);
                    if (!own) { // a wheel of petals opens behind the caster
                        Vec3 flat = look.multiply(1, 0, 1), way = flat.lengthSqr() < 0.001 ? new Vec3(0, 0, 1) : flat.normalize(), side = side(way), hub = at.add(0, 1.7, 0).subtract(way.scale(0.7));
                        for (int wheel = 0; wheel < 3; wheel++) for (int i = 0; i < 18; i++) {
                            float t = grow(4 + i * 0.35F + wheel * 2, 5);
                            double turn = i * Mth.TWO_PI / 18 + (wheel % 2 == 0 ? 1 : -1) * age * 0.015;
                            Vec3 out = side.scale(Math.cos(turn)).add(0, Math.sin(turn), 0);
                            a.blade(PETAL, 0, seed + i, hub.add(out.scale(0.7 + wheel * 0.75)).subtract(way.scale(wheel * 0.12)), out, out.cross(way).normalize(), 1.15F * t, 0.24F, (i + wheel) % 2 == 0 ? GOLD : color, 0.95F * t);
                        }
                        a.gate(SIGIL, 4, seed, hub.subtract(way.scale(0.4)), way, 3.3F * grow(1, 5), GOLD, 0.9F);
                    }
                    vines(foot, 6, 3, 3.6F);
                    fall(foot, 36, 3.6F, 4.6F, 0);
                    if (!own) a.board(RAYS, 0, seed, at.add(0, 1.3, 0), 3.6F * grow(0, 9), 0, GOLD, 0.55F);
                }
                default -> { // a tree of light grows out of a lotus as wide as a house
                    for (int i = 0; i < 6; i++) flower(foot, 15 - i, 5.2F - i * 0.72F, 1.24F - i * 0.17F, i * 0.29 - age * 0.004, i % 2 == 0 ? color : second, PRISM);
                    fall(foot, 70, 5.4F, 7.5F, PRISM);
                    if (!own) {
                        tree(foot, 1.15F);
                        butterflies(foot.add(0, 2.4, 0), 12, 4);
                    }
                }
            }
            a.fade = keep;
        }

        private void tree(Vec3 foot, float big) {
            float up = grow(2, 14);
            Vec3 top = foot.add(0, 6.2 * up * big, 0);
            for (int i = 0; i < 6; i++) { // the trunk: strands that wind around each other
                Vec3[] path = new Vec3[14];
                for (int k = 0; k < 14; k++) {
                    double p = k / 13.0, t = i * 1.047 + p * 3.2, r = (0.75 - 0.5 * Math.sin(p * Math.PI)) * big;
                    path[k] = foot.add(Math.cos(t) * r, p * 4.6 * up * big, Math.sin(t) * r);
                }
                a.path(BEAM | PRISM, seed + i, path, 0.5F * big, 0.34F * big, i % 2 == 0 ? color : 0xFFE9B0, 0.7F);
            }
            for (int i = 0; i < 11; i++) { // branches that bend outwards
                double t = i * 0.571 + 0.2, far = 3.1 + i % 3 * 0.7;
                Vec3 out = new Vec3(Math.cos(t), 0, Math.sin(t));
                Vec3[] path = new Vec3[9];
                for (int k = 0; k < 9; k++) {
                    double p = k / 8.0;
                    path[k] = foot.add(out.scale((0.25 + far * p * p) * big)).add(0, (4.2 * up + 2.4 * up * Math.sin(p * 1.57) + Math.sin(age * 0.06 + i) * 0.12 * p) * big, 0);
                }
                a.path(BEAM | PRISM, seed + i, path, 0.36F * big, 0.1F * big, i % 2 == 0 ? color : GOLD, 0.8F);
                for (int k = 0; k < 4; k++) {
                    Vec3 leaf = path[8 - k].add(ball(i * 4 + k, 44).scale(0.8 * big));
                    a.board(SMOKE | PRISM, 0, seed + i * 5 + k, leaf, 1.5F * up * big, 0, k % 2 == 0 ? color : second, 0.34F);
                    a.spark(leaf, 0.6F * up * big, i + k, i % 2 == 0 ? WHITE : GOLD, 0.9F);
                }
            }
            a.glow(top, 4 * up * big, color, 0.5F);
        }

        /** Vines that break out of the ground around the middle and close above it. */
        private void thorns(Vec3 foot, int count, float radius, float high, int c, int buds) {
            for (int i = 0; i < count; i++) {
                float up = grow(i * 0.5F, 9);
                double t = i * Mth.TWO_PI / count;
                Vec3 out = new Vec3(Math.cos(t), 0, Math.sin(t)), s = new Vec3(-out.z, 0, out.x);
                Vec3[] path = new Vec3[12];
                for (int k = 0; k < 12; k++) {
                    double p = k / 11.0 * up;
                    path[k] = foot.add(out.scale(radius * (1 - 0.75 * p * p))).add(0, Math.sin(p * 1.9) * high * (0.75 + i % 3 * 0.15), 0).add(s.scale(Math.sin(p * 7 + i + age * 0.08) * 0.3));
                }
                a.path(BEAM, seed + i, path, 0.34F, 0.08F, c, 1);
                for (int k = 2; k < 11; k += 2) a.crystal(0, k, path[k], out.scale(k % 4 == 0 ? 1 : -1).add(0, 0.6, 0).normalize(), 0.42F * up, 0.08F, buds, 1);
                a.spark(path[11], 0.55F, i, buds, up);
            }
        }

        /** A flower that stays closed at first and then springs open. */
        private void bud(Vec3 foot, int count, float length, float lying, double turn, int c, int prism, float wait) {
            float grown = grow(0, wait), open = grow(wait, 6), lean = Mth.lerp(open, 0.12F, lying * 1.2F) + 0.03F * Mth.sin(age * 0.12F);
            for (int i = 0; i < count; i++) {
                double t = Mth.TWO_PI * i / count + turn + (1 - open) * 0.6;
                Vec3 out = new Vec3(Math.cos(t), 0, Math.sin(t)), dir = out.scale(Math.sin(lean)).add(0, Math.cos(lean), 0);
                a.blade(PETAL | prism, 0, seed + i, foot.add(out.scale(0.75 - 0.45 * open)), dir, new Vec3(-out.z, 0, out.x), length * grown, length * 0.24F, c, 0.95F);
            }
        }

        /** A ring that starts later. */
        private void ring2(Vec3 foot, float reach, float from, float ticks, int c) {
            float part = (age - from) / ticks;
            if (part > 0 && part < 1) a.flat(WAVE, 0, ease(part), seed, foot.add(0, 0.03, 0), reach, 0, c, 1 - part);
        }

        /** Light that streams into the caster before the spell breaks loose. */
        private void charge(Vec3 foot, int count, float far, int c) {
            float in = age / 7;
            if (in > 1.8F) return;
            Vec3 heart = foot.add(0, 1.1, 0);
            for (int i = 0; i < count && in < 1; i++) {
                Vec3 dir = ball(i, count);
                Vec3[] path = new Vec3[7];
                for (int k = 0; k < 7; k++) {
                    double r = far * (1 - in) * (0.25 + k / 6.0), t = (1 - in) * 2 + k * 0.16;
                    path[k] = heart.add((dir.x * Math.cos(t) - dir.z * Math.sin(t)) * r, Math.abs(dir.y) * r * 0.8, (dir.x * Math.sin(t) + dir.z * Math.cos(t)) * r);
                }
                a.path(STREAM, i * 7, path, 0.2F, 0.05F, i % 3 == 0 ? WHITE : c, own ? 0.4F : 1);
            }
            if (in > 0.7F && !own) a.spark(heart, 3.4F * Mth.sin(Mth.clamp((in - 0.7F) / 1.1F, 0, 1) * Mth.PI), seed, c, 1);
        }
        private void vines(Vec3 foot, int count, float radius, float high) {
            for (int i = 0; i < count; i++) {
                Vec3[] path = new Vec3[16];
                float up = grow(1, 12);
                for (int k = 0; k < 16; k++) {
                    double p = k / 15.0, t = i * Mth.TWO_PI / count + p * 4 + age * 0.02;
                    path[k] = foot.add(Math.cos(t) * radius * (1 - p * 0.35), p * high * up, Math.sin(t) * radius * (1 - p * 0.35));
                }
                a.path(BEAM, seed + i, path, 0.20F, 0.08F, i % 2 == 0 ? 0x7CFF9A : second, 0.8F);
            }
        }

        // ------------------------------------------------------------ the ceremony of a new rank
        private void rise() {
            Vec3 foot = at.add(0, 0.08, 0);
            int gold = show.rank().color, prism = rank == SUPREME ? PRISM : 0;
            float open = grow(0, 16), seen = own ? 0.3F : 1;
            if (rank == SUPREME) cosmos(foot);
            a.flat(GLOW, 0, 0, 0, foot, 7 * open, 0, gold, 0.5F);
            if (rank != SUPREME) a.flat(SIGIL, rank, 0, seed, foot.add(0, 0.12, 0), (2.4F + rank * 0.4F) * open, 0, gold, 1);
            for (int i = 0; i < 3; i++) {
                float beat = (age + i * 13) % 39 / 39;
                a.flat(WAVE | prism, 0, beat, seed + i, foot.add(0, 0.15, 0), 8 + rank, 0, i == 1 ? WHITE : gold, 1 - beat);
            }
            a.wall(prism, foot, 3 * open, 3.2F * open, (0.8F + rank * 0.15F) * open, gold, 0.9F * seen);
            for (int i = 0; i < Math.min(4, rank + 1); i++) flower(foot, 12 - i * 2, 3.4F - i * 0.6F, 1.15F - i * 0.27F, i * 0.3 + age * 0.006, i % 2 == 0 ? color : gold, prism);
            motes(foot, 3.4F, 40, 5, gold, 0.16F);
            comets(foot.add(0, 1.4, 0), 2.9F * open, 3 + rank, seen);
            if (own) return;
            a.strip(BEAM | prism, seed, foot, foot.add(0, 45 * grow(0, 12), 0), 1.5F, gold, 0.75F);
            for (int i = 0; i < Math.min(2, rank); i++) a.flat(SIGIL | prism, i + 1, 0, seed + i, foot.add(0, 1.0 + i * 0.95 * open, 0), (2.3F - i * 0.25F) * open, 0, i % 2 == 0 ? color : gold, 0.85F);
            Vec3 above = at.add(0, 3.4 + rank * 0.4 + Mth.sin(age * 0.1F) * 0.12, 0);
            a.board(RAYS | prism, 0, seed, above, 3 * open, 0, gold, 0.9F);
            a.board(SIGIL | prism, rank, seed, above, 1.15F * open, 0, gold, 1);
            a.spark(above, 1.5F * open, seed, WHITE, 1);
        }

        // ------------------------------------------------------------ parts
        private void ring(Vec3 foot, float reach, float ticks, int c) {
            float part = age / ticks;
            if (part < 1) a.flat(WAVE, 0, ease(part), seed, foot.add(0, 0.02, 0), reach, 0, c, 1 - part * part);
        }

        /** Small lights that rise around the middle. */
        private void motes(Vec3 foot, float radius, int count, float high, int c, float size) {
            for (int i = 0; i < count; i++) {
                float up = (age * (0.04F + i % 5 * 0.011F) + i * 0.61F) % high;
                double t = i * 2.4 + up * 0.7 + seed, r = radius * Math.sqrt((i + 0.5) / count) * (1 + 0.1 * Math.sin(age * 0.1 + i));
                Vec3 p = foot.add(Math.cos(t) * r, up, Math.sin(t) * r);
                float s = 1 - up / high;
                if (i % 3 == 0) a.board(SPARK | (rank == SUPREME ? PRISM : 0), 0, i, p, size * 2.6F, 0, c, s);
                else a.board(GLOW | (rank == SUPREME ? PRISM : 0), 0, i, p, size, 0, i % 4 == 0 ? WHITE : c, s);
            }
        }

        private void sparks(Vec3 middle, float reach, int count, int c) {
            for (int i = 0; i < count; i++) {
                Vec3 dir = ball(i, count), p = middle.add(dir.scale(reach * (0.6 + i % 4 * 0.2) * grow(0, 12))).subtract(0, age * age * 0.0025, 0);
                a.spark(p, 0.24F + i % 3 * 0.09F, i, i % 3 == 0 ? WHITE : c, 1);
            }
        }

        private void comets(Vec3 middle, float radius, int count, float strength) {
            for (int i = 0; i < count; i++) {
                Vec3[] path = new Vec3[10];
                double tilt = i * 1.05;
                for (int k = 0; k < 10; k++) {
                    double t = Mth.TWO_PI * i / count + age * 0.11 - k * 0.11, x = Math.cos(t) * radius, z = Math.sin(t) * radius;
                    path[k] = middle.add(x, Math.sin(t + tilt) * radius * 0.28, z);
                }
                a.path(STREAM | PRISM, i * 7, path, 0.22F, 0.03F, i % 2 == 0 ? color : second, strength);
                a.spark(path[0], 0.6F, i, WHITE, strength);
            }
        }

        private void fountain(Vec3 from, int count, float high, int c, int prism) {
            for (int i = 0; i < count; i++) {
                float t = (age * 0.03F + i * 0.618F) % 1;
                double turn = i * 2.4, r = t * (1.4 + i % 4 * 0.5);
                a.board((i % 2 == 0 ? SPARK : GLOW) | prism, 0, i, from.add(Math.cos(turn) * r, high * 1.6 * t * (1 - t) + t * 0.4, Math.sin(turn) * r), i % 2 == 0 ? 0.34F : 0.13F, 0, c, 1 - t);
            }
        }

        private void fall(Vec3 foot, int count, float radius, float high, int prism) {
            for (int i = 0; i < count; i++) {
                double t = i * 2.4 + seed, r = radius * Math.sqrt((i + 0.5) / count), y = high - (age * (0.035 + i % 4 * 0.008) + i * 0.71) % high, sway = Math.sin(age * 0.09 + i) * 0.3;
                Vec3 dir = new Vec3(Math.sin(age * 0.07 + i * 2), 0.5 * Math.cos(age * 0.08 + i), Math.cos(age * 0.06 + i * 3)).normalize();
                a.blade(PETAL | prism, 0, i, foot.add(Math.cos(t) * r + sway, y, Math.sin(t) * r), dir, side(dir), 0.26F, 0.09F, i % 3 == 0 ? second : color, 0.9F);
            }
        }

        private void butterflies(Vec3 middle, int count, float radius) {
            for (int i = 0; i < count; i++) {
                double t = i * 2.4 + age * (0.02 + i % 3 * 0.008), r = radius * (0.5 + i % 5 * 0.14);
                Vec3 p = middle.add(Math.cos(t) * r, Math.sin(age * 0.08 + i * 1.3) * 0.9 + i % 4 * 0.5, Math.sin(t) * r), way = new Vec3(-Math.sin(t), 0.15, Math.cos(t)).normalize(), side = side(way);
                double flap = 0.25 + Math.abs(Math.sin(age * 0.45 + i)) * 1.05;
                for (int s = -1; s <= 1; s += 2) for (int k = 0; k < 2; k++) {
                    Vec3 out = side.scale(s * Math.cos(flap)).add(0, Math.sin(flap), 0).add(way.scale(k == 0 ? 0.55 : -0.6)).normalize();
                    a.blade(PETAL | PRISM, 0, i + k, p, out, way.cross(out).cross(out).normalize(), k == 0 ? 0.5F : 0.36F, 0.17F, i % 2 == 0 ? color : second, 1);
                }
            }
        }

        /** @param lying 0 upright, 1.25 flat on the ground */
        private void flower(Vec3 foot, int count, float length, float lying, double turn, int c, int prism) {
            float open = grow(1, 12), lean = lying * 1.2F * open + 0.03F * Mth.sin(age * 0.12F);
            for (int i = 0; i < count; i++) {
                double t = Mth.TWO_PI * i / count + turn;
                Vec3 out = new Vec3(Math.cos(t), 0, Math.sin(t)), dir = out.scale(Math.sin(lean)).add(0, Math.cos(lean), 0);
                a.blade(PETAL | prism, 0, seed + i, foot.add(out.scale(0.22)), dir, new Vec3(-out.z, 0, out.x), length * (0.3F + 0.7F * open), length * 0.25F, c, 0.9F);
            }
        }

        /** A ring around the caster that leans to one side. */
        private void tilted(int style, int variant, Vec3 p, float size, double lean, double turn, int c, float strength) {
            Vec3 x = new Vec3(Math.cos(turn), 0, Math.sin(turn)), z = new Vec3(-Math.sin(turn) * Math.cos(lean), Math.sin(lean), Math.cos(turn) * Math.cos(lean));
            a.plane(style, variant, 0, seed, p, x.scale(size), z.scale(size), c, strength);
        }

        /** Directions spread evenly over a ball. */
        private static Vec3 ball(int i, int count) {
            double y = 1 - 2 * (i % count + 0.5) / count, r = Math.sqrt(1 - y * y), t = i * 2.39996;
            return new Vec3(Math.cos(t) * r, y, Math.sin(t) * r);
        }
    }

    private SpellFx() {}
}