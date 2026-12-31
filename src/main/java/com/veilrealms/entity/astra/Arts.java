package com.veilrealms.entity.astra;

import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.MagicCircle.Kind;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModParticles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The skills of Astra, one class each. */
final class Arts {
    private static final int GOLD = 0xFFE0A0, VIOLET = 0xB48CFF, BLUE = 0x9FC8FF, WHITE = 0xFFFFFF;

    /** One of hers. */
    abstract static class Art extends Act {
        final Astra a;

        Art(Astra a) {
            this.a = a;
        }
    }

    /** While it goes on she begins nothing else. */
    abstract static class Great extends Art {
        Great(Astra a) {
            super(a);
        }

        /** Whether she cannot be hurt meanwhile. */
        boolean untouchable() {
            return false;
        }

        @Override
        final void stop(ServerLevel level) {
            end(level);
            a.ended(this);
        }

        void end(ServerLevel level) {}
    }

    // ================================================================ normal skills
    /** 1. Marks a place, gathers starlight there, and lets it burst. */
    static final class Annihilation extends Art {
        private final LivingEntity target;
        private final boolean strong;

        Annihilation(Astra a, LivingEntity target, boolean strong) {
            super(a);
            this.target = target;
            this.strong = strong;
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) {
                a.playSound(SoundEvents.BEACON_POWER_SELECT, 3, 0.6F);
                a.sign(level, Kind.ANNIHILATION, a.land(level, target.position()), strong ? 5.5 : 4.5, 36, 13);
            }
            if (strong && age == 14) for (LivingEntity e : a.enemies(level)) a.sign(level, Kind.ANNIHILATION, a.land(level, e.position().add(e.getKnownMovement().multiply(20, 0, 20))), 4, 34, 11);
            return age < 14;
        }
    }

    /** 2. Heavier ground that pulls everybody in, and closes in the end if she is strong. */
    static final class Collapse extends Art {
        private final Vec3 at;
        private final boolean strong;

        Collapse(Astra a, LivingEntity target, boolean strong) {
            super(a);
            this.at = target.position();
            this.strong = strong;
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) {
                a.playSound(SoundEvents.PORTAL_TRIGGER, 1.6F, 0.5F);
                a.sign(level, Kind.GRAVITY, a.land(level, at), strong ? 8 : 6, 22, 1.1F);
            }
            if (strong && age == 96) a.sign(level, Kind.ANNIHILATION, a.land(level, at), 4.2, 34, 12);
            return strong && age < 96;
        }
    }

    /** 3. Stars rain down, some of them where the players are. */
    static final class Starfall extends Art {
        private final int count;

        Starfall(Astra a, int count) {
            super(a);
            this.count = count;
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) a.playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 3, 0.7F);
            if (age % 2 == 0) rain(level, a, a.random(), age % 6 == 0);
            return age < count * 2;
        }
    }

    /** One falling star. */
    private static void rain(ServerLevel level, Astra a, net.minecraft.util.RandomSource random, boolean aimed) {
        List<LivingEntity> all = a.enemies(level);
        Vec3 at = aimed && !all.isEmpty() ? all.get(random.nextInt(all.size())).position().add(random.nextGaussian() * 1.4, 0, random.nextGaussian() * 1.4) : a.anywhere(level, 0, a.field() - 1);
        a.sign(level, Kind.STARFALL, a.land(level, at), 2.3, 24, 6);
    }

    /** 4. Chains out of the ground hold whoever does not step aside. Three blows break one. */
    static final class Chains extends Art {
        private static final int WARNING = 20, HOLDS = 110;
        private static final double LEASH = 3.4;
        private final Map<LivingEntity, Vec3> marks = new LinkedHashMap<>();
        private final Map<AstralObject, LivingEntity> chains = new HashMap<>();

        Chains(Astra a) {
            super(a);
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) for (LivingEntity e : a.enemies(level)) {
                Vec3 at = a.land(level, e.position());
                marks.put(e, at);
                a.mark(level, Kind.SEAL, at, 2.2, WARNING, WARNING + 6, GOLD);
                a.playSound(SoundEvents.CHAIN_PLACE, 3, 0.5F);
            }
            if (age == WARNING) for (var m : marks.entrySet()) if (m.getKey().isAlive() && Celestial.across(m.getKey().position(), m.getValue()) < 2.4) bind(level, m.getKey(), m.getValue());
            for (var c : List.copyOf(chains.entrySet())) {
                LivingEntity e = c.getValue();
                if (!e.isAlive() || age > WARNING + HOLDS || !a.owns(c.getKey())) {
                    release(c.getKey());
                    continue;
                }
                double far = Celestial.across(e.position(), c.getKey().position());
                if (far > LEASH) {
                    Vec3 in = Celestial.way(e.position(), c.getKey().position()).scale(Math.min(0.8, 0.2 + (far - LEASH) * 0.3));
                    Celestial.shove(e, new Vec3(in.x, Math.min(0, e.getDeltaMovement().y), in.z));
                }
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 0, false, false));
            }
            return age <= WARNING || !chains.isEmpty();
        }

        private void bind(ServerLevel level, LivingEntity e, Vec3 at) {
            int[] blows = {0};
            AstralObject[] self = {null};
            self[0] = AstralObject.place(level, a, AstralObject.Kind.CHAIN, 0, at).linkedTo(e).whenTouched(p -> {
                self[0].state(++blows[0]);
                self[0].playSound(SoundEvents.CHAIN_BREAK, 2, 0.8F + blows[0] * 0.2F);
                if (blows[0] >= 3) release(self[0]);
            });
            chains.put(self[0], e);
            a.strike(e, 4);
            e.playSound(SoundEvents.ANVIL_LAND, 1, 1.4F);
        }

        private void release(AstralObject chain) {
            chains.remove(chain);
            a.disown(chain);
        }

        @Override
        void stop(ServerLevel level) {
            for (AstralObject c : List.copyOf(chains.keySet())) release(c);
        }
    }

    /** 5. Through a rift behind her victim, or stars out of rifts all around it. */
    static final class Rift extends Art {
        private static final int OPENS = 16, AIMS = 14;
        private static final double REACH = 6;
        private final LivingEntity target;
        private final boolean barrage;
        private final List<Vec3> rifts = new ArrayList<>();
        private Vec3 way = new Vec3(0, 0, 1);

        Rift(Astra a, LivingEntity target, boolean barrage) {
            super(a);
            this.target = target;
            this.barrage = barrage;
        }

        @Override
        boolean tick(ServerLevel level) {
            if (!target.isAlive()) return false;
            if (barrage) return barrage(level);
            if (age == 0) {
                Vec3 behind = target.position().subtract(Vec3.directionFromRotation(0, target.getYRot()).scale(3.4));
                Vec3 there = a.land(level, behind);
                rifts.add(there);
                a.mark(level, Kind.GATE, a.position().add(0, 1.7, 0), 1.7, 0, OPENS + 8, VIOLET);
                a.mark(level, Kind.GATE, there.add(0, 1.9, 0), 1.7, 0, OPENS + 14, VIOLET);
                a.playSound(SoundEvents.PORTAL_TRIGGER, 1.4F, 1.4F);
            }
            if (age == OPENS) {
                a.appear(level, rifts.get(0).add(0, 0.2, 0));
                way = Celestial.way(a.position(), target.position());
                a.sign(level, Kind.FAN, a.land(level, a.position()), REACH, AIMS, 0).lasting(AIMS + 5).facing(way).tint(VIOLET);
            }
            if (age > OPENS && age <= OPENS + AIMS) {
                a.setDeltaMovement(Vec3.ZERO);
                a.face(a.position().add(way));
            }
            if (age == OPENS + AIMS) {
                a.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.5F);
                for (LivingEntity e : a.enemies(level)) if (Celestial.inFan(e.position(), a.position(), way, REACH, 80) && Math.abs(e.getY() - a.getY()) < 4) {
                    a.slash(e, 12);
                    Celestial.shove(e, way.scale(0.9).add(0, 0.4, 0));
                }
            }
            return age < OPENS + AIMS + 6;
        }

        private boolean barrage(ServerLevel level) {
            if (age == 0) {
                a.playSound(SoundEvents.PORTAL_TRIGGER, 1.4F, 1.4F);
                double turn = a.random().nextDouble() * Math.PI;
                for (int i = 0; i < 6; i++) {
                    Vec3 at = Celestial.around(target.position(), turn + i * Math.PI / 3, 9).add(0, 2.5 + i % 2 * 2.5, 0);
                    rifts.add(at);
                    a.mark(level, Kind.GATE, at, 1.3, 0, 84, i % 2 == 0 ? VIOLET : BLUE);
                }
            }
            if (age >= OPENS && age % 3 == 0) {
                Vec3 at = rifts.get(age / 3 % 6);
                a.shoot(level, SkyMissile.Kind.STAR, 5, at, Celestial.chest(target).subtract(at), 0.95F);
                if (age % 6 == 0) a.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 2, 1.6F);
            }
            return age < 74;
        }
    }

    /** 6. Everything around her is blown away. */
    static final class Nova extends Art {
        private static final int CHARGE = 26;
        private static final double REACH = 8.5;

        Nova(Astra a) {
            super(a);
        }

        @Override
        boolean tick(ServerLevel level) {
            a.setDeltaMovement(Vec3.ZERO);
            if (age == 0) {
                a.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3, 1.1F);
                a.sign(level, Kind.NOVA, a.land(level, a.position()), REACH, CHARGE, 0);
            }
            if (age < CHARGE) return true;
            Vec3 at = a.position();
            a.mark(level, Kind.WAVE, a.land(level, at), 14, 0, 14, BLUE);
            for (LivingEntity e : a.enemies(level, at, REACH)) {
                if (Math.abs(e.getY() - at.y) > 7) continue;
                a.strike(e, 10);
                Celestial.shove(e, Celestial.way(at, e.position()).scale(1.5).add(0, 0.55, 0));
            }
            return false;
        }
    }

    /** 7. Afterimages around the victim run through it, all at the same moment. */
    static final class Echo extends Art {
        private static final int AIMS = 24, RUNS = 6;
        private static final double LENGTH = 18;
        private final LivingEntity target;
        private final int count;
        private final List<AstralEcho> echoes = new ArrayList<>();
        private final List<Vec3> from = new ArrayList<>(), ways = new ArrayList<>();
        private final Set<LivingEntity> hit = new HashSet<>();

        Echo(Astra a, LivingEntity target, int count) {
            super(a);
            this.target = target;
            this.count = count;
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) {
                double turn = a.random().nextDouble() * Math.PI;
                for (int i = 0; i < count; i++) {
                    Vec3 at = Celestial.around(target.position(), turn + i * 2 * Math.PI / count, 8.5);
                    at = a.land(level, at);
                    Vec3 way = Celestial.way(at, target.position());
                    AstralEcho echo = AstralEcho.appear(level, a, at.add(0, 0.3, 0), false);
                    echo.face(target.position());
                    echoes.add(echo);
                    from.add(at);
                    ways.add(way);
                    a.sign(level, Kind.LINE, at, LENGTH, AIMS, 0).lasting(AIMS + 6).facing(way).tint(VIOLET);
                }
                a.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 3, 0.8F);
            }
            if (age < AIMS) return true;
            if (age == AIMS) a.playSound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 2, 1.2F);
            double run = LENGTH * (age - AIMS + 1) / RUNS;
            for (int i = 0; i < count; i++) {
                Vec3 at = from.get(i).add(ways.get(i).scale(run));
                echoes.get(i).setPos(at.x, at.y + 0.3, at.z);
                for (LivingEntity e : a.enemies(level)) {
                    if (Math.abs(e.getY() - at.y) < 3 && Celestial.onLine(e.position(), from.get(i), ways.get(i), run, 1.8) && hit.add(e)) a.slash(e, 11);
                }
            }
            return age < AIMS + RUNS - 1;
        }

        @Override
        void stop(ServerLevel level) {
            for (AstralEcho e : echoes) {
                a.disown(e);
                e.vanish(level);
            }
        }
    }

    /** 8. Pieces of the ground shoot up or are gone. After a while they are as before. */
    static final class Shift extends Art {
        private static final int WARNING = 26, LASTS = 220, DEPTH = 5;
        private static final double SIZE = 2.7;
        private final int count;
        private final List<Vec3> places = new ArrayList<>();
        private final Map<BlockPos, BlockState> was = new LinkedHashMap<>();

        Shift(Astra a, int count) {
            super(a);
            this.count = count;
        }

        private boolean isPit(int i) {
            return i % 2 == 1;
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) {
                a.playSound(SoundEvents.DEEPSLATE_BREAK, 4, 0.4F);
                List<LivingEntity> all = a.enemies(level);
                for (int i = 0; i < count; i++) {
                    Vec3 at = i < all.size() * 2 && i < 4 ? a.land(level, all.get(i % all.size()).position().add(i / all.size() * 4, 0, 0)) : a.anywhere(level, 3, Math.min(a.field(), 21));
                    if (places.stream().anyMatch(p -> Celestial.across(p, at) < 2 * SIZE + 0.5)) continue;
                    places.add(at);
                }
                for (int i = 0; i < places.size(); i++) a.sign(level, isPit(i) ? Kind.NOVA : Kind.BOMB, places.get(i), SIZE, WARNING, 0).lasting(WARNING + 4).tint(isPit(i) ? VIOLET : GOLD);
            }
            if (age == WARNING) for (int i = 0; i < places.size(); i++) {
                if (isPit(i)) pit(level, places.get(i));
                else spire(level, places.get(i));
            }
            if (age > WARNING && age % 8 == 0) for (int i = 1; i < places.size(); i += 2) for (LivingEntity e : a.enemies(level, places.get(i), SIZE + 0.4)) {
                if (e.getY() > places.get(i).y - 2.2) continue; // the void below the world throws them out again
                a.strike(e, 4);
                Celestial.shove(e, new Vec3(0, 1.15, 0));
            }
            return age < WARNING + LASTS;
        }

        private void put(ServerLevel level, BlockPos at, BlockState state) {
            BlockState old = level.getBlockState(at);
            if (a.reality.set(level, at, state)) was.putIfAbsent(at.immutable(), old);
        }

        private void spire(ServerLevel level, Vec3 at) {
            BlockPos foot = BlockPos.containing(at);
            Block[] stuff = {Blocks.AMETHYST_BLOCK, Blocks.PURPUR_BLOCK, Blocks.CRYING_OBSIDIAN};
            for (LivingEntity e : a.enemies(level, at, SIZE + 0.3)) {
                if (Math.abs(e.getY() - at.y) > 3) continue;
                a.strike(e, 7);
                Celestial.shove(e, Celestial.way(at, e.position()).scale(0.7).add(0, 1.0, 0));
            }
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                double r = Math.hypot(x, z);
                int high = r > SIZE ? 0 : (int) Math.round(6.5 - r * 2 + Math.floorMod(x * 7 + z * 13, 3));
                for (int y = 0; y < high; y++) put(level, foot.offset(x, y, z), stuff[Math.floorMod(x + y + z, 3)].defaultBlockState());
            }
            Reality.lift(level, new AABB(foot).inflate(4));
            level.sendParticles(ModParticles.BLAST.get(), at.x, at.y + 1, at.z, 4, 1, 0.6, 1, 0);
            a.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8F);
        }

        private void pit(ServerLevel level, Vec3 at) {
            BlockPos foot = BlockPos.containing(at);
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                if (Math.hypot(x, z) > SIZE) continue;
                for (int y = 2; y >= -DEPTH; y--) put(level, foot.offset(x, y, z), (y == -DEPTH ? Blocks.BLACK_CONCRETE : Blocks.AIR).defaultBlockState());
            }
            a.mark(level, Kind.SIGIL, at.add(0, -DEPTH + 1.1, 0), SIZE, LASTS, LASTS - 5, VIOLET);
        }

        @Override
        void stop(ServerLevel level) {
            was.forEach((p, state) -> a.reality.set(level, p, state));
            if (!places.isEmpty() && !was.isEmpty()) for (Vec3 p : places) Reality.lift(level, new AABB(BlockPos.containing(p)).inflate(4, 7, 4));
        }
    }

    // ================================================================ skills that go on beside the others
    /** What the four stars of the second phase do to whoever stands below them. */
    static final class Field extends Art {
        static final double AURA = 5.5;
        private final AstralObject[] stars = new AstralObject[4];

        Field(Astra a) {
            super(a);
        }

        @Override
        boolean tick(ServerLevel level) {
            for (int i = 0; i < 4; i++) {
                Vec3 at = Celestial.around(a.middle(), i * Math.PI / 2 + age * 0.004, 14);
                if (age == 0) stars[i] = AstralObject.place(level, a, AstralObject.Kind.FIELD, i, at);
                stars[i].setPos(at.x, at.y, at.z);
                if (age % 20 != 0) continue;
                for (LivingEntity e : a.enemies(level, at, AURA)) switch (i) {
                    case 0 -> e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 1, true, true)); // red: strength
                    case 1 -> e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2, true, true)); // blue: heavy legs
                    case 2 -> e.heal(1.5F); // golden: life
                    default -> a.strike(e, 1.6F); // violet: burns
                }
                if (i == 3 && Celestial.across(a.position(), at) < AURA) a.heal(a.getMaxHealth() * 0.001F);
            }
            return true;
        }
    }

    /** Semi-ultimate 4. Remembers this moment and brings it back five seconds later. */
    static final class Reversal extends Art {
        static final int LATER = 110;
        private record Moment(LivingEntity who, Vec3 at, float health) {}

        private final List<Moment> moments = new ArrayList<>();
        private Vec3 mine = Vec3.ZERO;
        private float health;

        Reversal(Astra a) {
            super(a);
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) {
                mine = a.position();
                health = a.getHealth();
                a.mark(level, Kind.SEAL, a.land(level, mine), 2, LATER, LATER + 4, GOLD);
                for (LivingEntity e : a.enemies(level)) {
                    moments.add(new Moment(e, e.position(), e.getHealth()));
                    a.mark(level, Kind.SEAL, a.land(level, e.position()), 1.5, LATER, LATER + 4, BLUE);
                }
                a.playSound(SoundEvents.BELL_BLOCK, 4, 0.5F);
                a.tell(level, ChatFormatting.AQUA, "astra.reversal");
            }
            if (age > 50 && age % 10 == 0) a.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 3, age % 20 == 0 ? 1 : 0.8F);
            if (age < LATER) return true;
            a.flash();
            a.appear(level, mine);
            // half of what she has lost since then, and never more than a twentieth of all
            if (a.getHealth() < health) a.heal(Math.min((health - a.getHealth()) * 0.5F, a.getMaxHealth() * 0.05F));
            for (Moment m : moments) {
                if (!m.who.isAlive() || m.who.level() != level) continue;
                m.who.teleportTo(m.at.x, m.at.y, m.at.z);
                m.who.setHealth(Math.max(1, Math.min(m.who.getMaxHealth(), m.health)));
                Celestial.shove(m.who, Vec3.ZERO);
            }
            a.playSound(SoundEvents.TOTEM_USE, 2, 1.6F);
            return false;
        }
    }

    /** Semi-ultimate 5. The arena obeys her: weight changes, everything she does is stronger and faster. */
    static final class Authority extends Art {
        static final int LASTS = 260, TURN = 65;

        Authority(Astra a) {
            super(a);
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) a.playSound(SoundEvents.ENDER_DRAGON_GROWL, 3, 1.3F);
            int law = age / TURN % 3;
            if (age % TURN == 0) a.tell(level, ChatFormatting.GOLD, "astra.law" + law);
            govern(level, a, law, age);
            return age < LASTS;
        }

        @Override
        void stop(ServerLevel level) {
            a.straighten();
        }
    }

    /** 0: heavy as lead, 1: light as a feather, 2: the ground seems to tilt. */
    static void govern(ServerLevel level, Astra a, int law, int age) {
        for (LivingEntity e : a.enemies(level)) {
            if (law == 0) a.bend(e, 2.2, 0.62);
            else if (law == 1) a.bend(e, 0.22, 1.25);
            else {
                a.bend(e, 1, 1);
                if (age % 2 == 0) {
                    double t = age / 130 * 2.1;
                    com.veilrealms.magic.Push.at(e, new Vec3(Math.cos(t) * 0.075, 0, Math.sin(t) * 0.075));
                }
            }
            if (law == 0) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 1, false, false));
        }
    }

    /** A new reality runs from the middle to the edge. */
    static final class Rebirth extends Art {
        /** The columns of the arena, by their distance from the middle. */
        private static final List<List<int[]>> RINGS = rings();
        private final Layout layout;

        Rebirth(Astra a, Layout layout) {
            super(a);
            this.layout = layout;
        }

        private static List<List<int[]>> rings() {
            List<List<int[]>> rings = new ArrayList<>();
            for (int i = 0; i <= Astra.RADIUS; i++) rings.add(new ArrayList<>());
            for (int x = -Astra.RADIUS; x <= Astra.RADIUS; x++) for (int z = -Astra.RADIUS; z <= Astra.RADIUS; z++) {
                double r = Math.hypot(x, z);
                if (r < Astra.RADIUS + 0.4) rings.get(Math.min(Astra.RADIUS, (int) r)).add(new int[] {x, z});
            }
            return rings;
        }

        @Override
        boolean tick(ServerLevel level) {
            BlockPos home = BlockPos.containing(a.middle());
            if (age == 0) a.mark(level, Kind.WAVE, a.middle(), Astra.RADIUS + 1, 0, RINGS.size(), WHITE);
            for (int[] c : RINGS.get(age)) for (int y = -2; y < Layout.TOP; y++) {
                BlockPos p = home.offset(c[0], y, c[1]);
                BlockState state = layout.at(c[0], y, c[1]);
                if (y == -2 && level.getBlockState(p).isFaceSturdy(level, p, net.minecraft.core.Direction.UP)) continue;
                a.reality.set(level, p, state);
            }
            if (age % 3 == 0) {
                a.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 3, 0.5F + age * 0.03F);
                Reality.lift(level, new AABB(home).inflate(age + 2, 4, age + 2));
            }
            return age + 1 < RINGS.size();
        }

        @Override
        void stop(ServerLevel level) {
            Reality.lift(level, new AABB(BlockPos.containing(a.middle())).inflate(Astra.RADIUS + 1, 5, Astra.RADIUS + 1));
        }
    }

    // ================================================================ great skills
    /** Phase 3: Astra and her fakes. Only her halo turns the right way. */
    static final class FalseReality extends Great {
        static final int LASTS = 320;
        private final List<AstralEcho> fakes = new ArrayList<>();
        private boolean found;

        FalseReality(Astra a) {
            super(a);
        }

        @Override
        boolean tick(ServerLevel level) {
            int count = 5 + Math.min(2, a.party() / 2);
            if (age == 0) {
                a.tell(level, ChatFormatting.LIGHT_PURPLE, "astra.false");
                a.playSound(SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 4, 0.6F);
                a.flash();
                int real = a.random().nextInt(count);
                double turn = a.random().nextDouble() * Math.PI;
                for (int i = 0; i < count; i++) {
                    Vec3 at = place(level, turn, i, count);
                    if (i == real) a.appear(level, at);
                    else {
                        AstralEcho[] self = {null};
                        self[0] = AstralEcho.appear(level, a, at, true).whenStruck(p -> wrong(level, self[0], p));
                        fakes.add(self[0]);
                    }
                }
            }
            if (found) return false;
            a.hover(new Vec3(a.getX(), a.middle().y + 0.5, a.getZ()), 0.1);
            a.face(a.middle());
            for (AstralEcho f : fakes) f.face(a.middle());
            // all of them shoot, one after the other
            if (age > 30 && age % 12 == 0) {
                List<LivingEntity> all = a.enemies(level);
                int i = age / 12 % (fakes.size() + 1);
                Vec3 from = (i == fakes.size() ? a.position() : fakes.get(i).position()).add(0, 2, 0);
                if (!all.isEmpty()) a.shoot(level, SkyMissile.Kind.STAR, 4, from, Celestial.chest(all.get(age / 12 % all.size())).subtract(from), 0.8F);
            }
            if (age < LASTS) return true;
            // nobody has found her
            for (AstralEcho f : fakes) a.sign(level, Kind.ANNIHILATION, a.land(level, f.position()), 5, 20, 11);
            for (LivingEntity e : a.enemies(level)) a.sign(level, Kind.ANNIHILATION, a.land(level, e.position()), 4, 26, 11);
            return false;
        }

        private Vec3 place(ServerLevel level, double turn, int i, int count) {
            Vec3 at = Celestial.around(a.middle(), turn + i * 2 * Math.PI / count, 9);
            return a.land(level, at.x, at.z).add(0, 0.5, 0);
        }

        private void wrong(ServerLevel level, AstralEcho fake, LivingEntity who) {
            if (!fakes.remove(fake)) return;
            a.disown(fake);
            fake.vanish(level);
            level.sendParticles(ModParticles.BLAST.get(), fake.getX(), fake.getY() + 1.4, fake.getZ(), 4, 0.5, 0.6, 0.5, 0);
            a.playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 1.3F);
            List<LivingEntity> hurt = who != null ? List.of(who) : a.enemies(level, fake.position(), 5);
            for (LivingEntity e : hurt) {
                a.strike(e, 7);
                e.addEffect(new MobEffectInstance(ModEffects.DIZZY, 70));
            }
        }

        void found(ServerLevel level) {
            if (found || age < 5) return;
            found = true;
            a.weaken(Astra.FOUND, 2);
            a.tell(level, ChatFormatting.GREEN, "astra.found");
        }

        @Override
        void end(ServerLevel level) {
            for (AstralEcho f : fakes) {
                a.disown(f);
                f.vanish(level);
            }
        }
    }

    /** Semi-ultimate 1. A circle is drawn in the sky; then light pours out of it, and at last all of it at once in the middle. */
    static final class Judgment extends Great {
        static final int DRAWN = 60, POURS = 150, LAST = 200;
        private static final double HEART = 13;

        Judgment(Astra a) {
            super(a);
        }

        @Override
        boolean tick(ServerLevel level) {
            Vec3 middle = a.middle();
            a.hover(middle.add(0, 7, 0));
            if (age == 0) {
                a.playSound(SoundEvents.BEACON_ACTIVATE, 5, 0.4F);
                a.mark(level, Kind.SEAL, middle.add(0, 17, 0), 22, DRAWN, LAST + 10, GOLD);
            }
            if (age < DRAWN) return true;
            if (age == DRAWN) a.playSound(SoundEvents.END_PORTAL_SPAWN, 4, 1.4F);
            if (age < POURS) {
                rain(level, a, a.random(), age % 5 == 0);
                if (age % 18 == 0) a.sign(level, Kind.ANNIHILATION, a.anywhere(level, 6, a.field() - 3), 6, 30, 13);
            }
            if (age == POURS) {
                a.tell(level, ChatFormatting.RED, "astra.judgment");
                a.sign(level, Kind.VERDICT, a.land(level, middle.x, middle.z), HEART, LAST - POURS, 21);
            }
            return age < LAST + 10;
        }
    }

    /** Semi-ultimate 2. Night falls. Only the three lights are safe from the wave that follows. */
    static final class Eclipse extends Great {
        static final int CHARGE = 120, RUNS = 30;
        static final double HAVEN = 2.8;
        private final List<Vec3> havens = new ArrayList<>();
        private final Set<LivingEntity> hit = new HashSet<>();

        Eclipse(Astra a) {
            super(a);
        }

        @Override
        boolean tick(ServerLevel level) {
            Vec3 middle = a.middle();
            a.hover(middle.add(0, 9, 0));
            if (age == 0) {
                a.scene(Astra.Scene.ECLIPSE);
                a.playSound(SoundEvents.WARDEN_EMERGE, 4, 0.6F);
                a.tell(level, ChatFormatting.LIGHT_PURPLE, "astra.eclipse");
                double turn = a.random().nextDouble() * Math.PI;
                for (int i = 0; i < 3; i++) {
                    Vec3 at = Celestial.around(middle, turn + i * 2.1, 5 + a.random().nextDouble() * (a.field() - 9));
                    havens.add(a.land(level, at.x, at.z));
                }
            }
            if (age % 20 == 0 && age < CHARGE) for (LivingEntity e : a.enemies(level)) e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0, false, false));
            if (age == 35) for (Vec3 h : havens) a.mark(level, Kind.HAVEN, h, HAVEN, 0, CHARGE + RUNS - 30, 0xFFF3C8);
            if (age > 30 && age < CHARGE && age % 14 == 0) for (LivingEntity e : a.enemies(level)) a.sign(level, Kind.STARFALL, a.land(level, e.position()), 2, 26, 5).tint(VIOLET);
            if (age < CHARGE) return true;
            if (age == CHARGE) {
                a.mark(level, Kind.WAVE, a.land(level, middle.x, middle.z), Astra.RADIUS + 2, 0, RUNS, 0x7A3CFF);
                a.playSound(SoundEvents.WARDEN_SONIC_BOOM, 5, 0.4F);
            }
            double run = (Astra.RADIUS + 2.0) * (age - CHARGE + 1) / RUNS;
            for (LivingEntity e : a.enemies(level, middle, run)) {
                if (!hit.add(e) || havens.stream().anyMatch(h -> Celestial.across(h, e.position()) < HAVEN + 0.3)) continue;
                a.strike(e, 17);
                Celestial.shove(e, Celestial.way(middle, e.position()).scale(1).add(0, 0.5, 0));
            }
            return age < CHARGE + RUNS;
        }

        @Override
        void end(ServerLevel level) {
            a.sceneOfPhase();
            for (LivingEntity e : a.enemies(level)) e.removeEffect(MobEffects.DARKNESS);
        }
    }

    /** Semi-ultimate 3. A light nobody should look at; when it is gone, so is the old arena. */
    static final class Genesis extends Great {
        static final int LIGHT = 60;

        Genesis(Astra a) {
            super(a);
        }

        @Override
        boolean tick(ServerLevel level) {
            a.hover(a.middle().add(0, 5, 0));
            if (age == 0) {
                a.playSound(SoundEvents.BEACON_POWER_SELECT, 5, 0.5F);
                a.tell(level, ChatFormatting.YELLOW, "astra.genesis");
            }
            if (age == LIGHT) {
                a.flash();
                a.playSound(SoundEvents.TOTEM_USE, 4, 0.7F);
                for (LivingEntity e : a.enemies(level)) {
                    Vec3 to = a.getEyePosition().subtract(e.getEyePosition()).normalize();
                    if (e.getViewVector(1).dot(to) < 0.35) continue; // turned away in time
                    a.strike(e, 13);
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70));
                }
                a.become(Layout.GARDEN, Astra.Scene.GARDEN);
                a.fragment(level, 2);
                a.fragment(level, 0);
            }
            return age < LIGHT + 32;
        }
    }

    /** The Astral Gauge is full: arms of light turn around her. */
    static final class Overflow extends Great {
        static final int WARNING = 34, LASTS = 190;
        /** Radians a tick. */
        static final double SPEED = 0.021;
        private final Map<LivingEntity, Integer> hit = new HashMap<>();

        Overflow(Astra a) {
            super(a);
        }

        /** Also for the renderer, which draws the same arms. */
        static double turn(float age) {
            return Math.max(0, age - WARNING) * SPEED;
        }

        @Override
        boolean tick(ServerLevel level) {
            Vec3 middle = a.middle();
            a.gauge(1 - age / (float) LASTS);
            a.hover(middle.add(0, 1, 0), 0.8);
            if (age == 0) {
                a.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 4, 0.7F);
                a.tell(level, ChatFormatting.AQUA, "astra.overflow");
            }
            if (age < WARNING) return true;
            if (age % 12 == 0) a.playSound(SoundEvents.BEACON_AMBIENT, 4, 1.6F);
            int arms = arms(a);
            for (LivingEntity e : a.enemies(level)) {
                if (hit.getOrDefault(e, -100) > age - 10 || e.getY() > middle.y + 5) continue;
                for (int i = 0; i < arms; i++) {
                    double t = turn(age) + i * 2 * Math.PI / arms;
                    if (!Celestial.onLine(e.position(), middle, new Vec3(Math.cos(t), 0, Math.sin(t)), Astra.RADIUS, 0.85)) continue;
                    hit.put(e, age);
                    a.strike(e, 7);
                    break;
                }
            }
            return age < LASTS;
        }

        @Override
        void end(ServerLevel level) {
            a.gauge(0);
        }
    }

    static int arms(Astra a) {
        return a.stage() >= 5 ? 5 : 4;
    }

    /** Phase 7 begins: she stands still, and everything is white. */
    static final class Stillness extends Great {
        Stillness(Astra a) {
            super(a);
        }

        @Override
        boolean untouchable() {
            return true;
        }

        @Override
        boolean tick(ServerLevel level) {
            if (age == 0) {
                a.hideBar();
                a.setDeltaMovement(Vec3.ZERO);
            }
            a.hover(a.middle().add(0, 1.5, 0), 0.6);
            return age < 80;
        }
    }

    /** True ultimate 1: the end of existence. Everything rises, the sky breaks, and in the end nothing is left. */
    static final class OmniversalCollapse extends Great {
        static final int RISES = 60, OPENS = 90, PULLS = 230, BURSTS = 300, OVER = 330;
        private static final double NEAR = 9;
        private final List<Vec3> rifts = new ArrayList<>();
        private int law = 1;

        OmniversalCollapse(Astra a) {
            super(a);
        }

        @Override
        boolean untouchable() {
            return true;
        }

        @Override
        boolean tick(ServerLevel level) {
            Vec3 middle = a.middle();
            a.hover(middle.add(0, 8, 0));
            if (age == 0) {
                a.tell(level, ChatFormatting.DARK_PURPLE, "astra.collapse");
                a.playSound(SoundEvents.WITHER_SPAWN, 6, 0.4F);
                a.playSound(SoundEvents.END_PORTAL_SPAWN, 6, 0.5F);
            }
            if (age == 25) {
                a.scene(Astra.Scene.BROKEN);
                a.flash();
            }
            // structures come loose: gone from the ground, and drawn floating by the client
            if (age >= 30 && age < RISES && age % 2 == 0) loosen(level, (age - 30) / 2);
            if (age == RISES) for (int i = 0; i < 11; i++) {
                Vec3 at = Celestial.around(middle, i * 2.39996, 4 + i * 1.8).add(0, 13 + i % 3 * 2, 0);
                rifts.add(at);
                a.mark(level, Kind.GATE, at, 2.6, 0, BURSTS - RISES, i % 3 == 0 ? GOLD : i % 3 == 1 ? VIOLET : BLUE);
            }
            if (age >= OPENS && age < PULLS) {
                if (age % 3 == 0) rain(level, a, a.random(), age % 9 == 0);
                if (age % 14 == 0) {
                    Vec3 r = rifts.get(a.random().nextInt(rifts.size()));
                    a.sign(level, Kind.JUDGEMENT, a.land(level, r.x, r.z), 2.6, 22, 2.2F).lasting(72);
                }
                if ((age - OPENS) % 45 == 0) {
                    int old = law;
                    while (law == old) law = a.random().nextInt(3);
                    a.tell(level, ChatFormatting.GOLD, "astra.law" + law);
                }
                govern(level, a, law, age);
            }
            if (age == PULLS) {
                a.straighten();
                a.tell(level, ChatFormatting.RED, "astra.flee");
                a.sign(level, Kind.VERDICT, a.land(level, middle.x, middle.z), Astra.RADIUS - 1, BURSTS - PULLS, 0).tint(VIOLET);
                a.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.4F);
            }
            if (age > PULLS && age < BURSTS && age % 2 == 0) for (LivingEntity e : a.enemies(level)) { // a sprint is a little faster
                Vec3 in = Celestial.way(e.position(), middle).scale(0.16);
                Celestial.shove(e, new Vec3(in.x, e.onGround() ? 0 : e.getDeltaMovement().y, in.z));
            }
            if (age == BURSTS) {
                a.flash();
                a.playSound(SoundEvents.GENERIC_EXPLODE.value(), 8, 0.3F);
                a.playSound(SoundEvents.WARDEN_SONIC_BOOM, 8, 0.3F);
                a.mark(level, Kind.WAVE, middle, Astra.RADIUS + 6, 0, 18, VIOLET);
                for (LivingEntity e : a.enemies(level)) { // the farther away the better
                    double far = Celestial.across(e.position(), middle);
                    a.strike(e, (float) Mth.clampedMap(far, NEAR, Astra.RADIUS - 3, 30, 9));
                    Celestial.shove(e, Celestial.way(middle, e.position()).scale(0.6).add(0, 0.8, 0));
                }
                a.become(Layout.EMPTY, Astra.Scene.EMPTY);
            }
            return age < OVER;
        }

        private void loosen(ServerLevel level, int layer) {
            BlockPos home = BlockPos.containing(a.middle());
            for (int x = -Astra.RADIUS; x <= Astra.RADIUS; x++) for (int z = -Astra.RADIUS; z <= Astra.RADIUS; z++) {
                BlockPos p = home.offset(x, layer, z);
                if (Math.hypot(x, z) < Astra.RADIUS + 0.4 && !level.getBlockState(p).isAir()) a.reality.set(level, p, Blocks.AIR.defaultBlockState());
            }
        }

        @Override
        void end(ServerLevel level) {
            a.straighten();
            a.collapsed();
            if (age <= BURSTS) a.sceneOfPhase();
        }
    }

    /** True ultimate 2: the final law. Nothing moves but her. */
    static final class AbsoluteZero extends Great {
        static final int STOPS = 20, PILLAR = 100, FALLS = 150, OVER = 190;
        /** The share of all health that it takes, and how much more for every wall that still stands. */
        static final float SHARE = 0.4F, MORE = 0.15F;

        AbsoluteZero(Astra a) {
            super(a);
        }

        @Override
        boolean untouchable() {
            return true;
        }

        @Override
        boolean tick(ServerLevel level) {
            Vec3 middle = a.middle();
            a.hover(middle.add(0, 7, 0), 0.4);
            if (age == 0) {
                a.playSound(SoundEvents.BELL_RESONATE, 6, 0.4F);
                a.tell(level, ChatFormatting.WHITE, "astra.zero");
                a.scene(Astra.Scene.EMPTY); // the white goes out, so that only what is golden shines
                a.mark(level, Kind.SEAL, middle.add(0, 0.05, 0), Astra.RADIUS - 1, FALLS, OVER, GOLD);
            }
            if (age == STOPS) { // even what already flies
                for (SkyMissile m : level.getEntitiesOfClass(SkyMissile.class, a.getBoundingBox().inflate(60))) m.discard();
                a.playSound(SoundEvents.GLASS_BREAK, 6, 0.4F);
            }
            if (age >= STOPS && age < FALLS) for (LivingEntity e : a.enemies(level)) {
                e.addEffect(new MobEffectInstance(ModEffects.SPELLBOUND, 6, 0, false, false));
                Celestial.shove(e, Vec3.ZERO);
            }
            if (age == PILLAR) {
                a.sign(level, Kind.VERDICT, a.land(level, middle.x, middle.z), 9, FALLS - PILLAR, 0);
                a.playSound(SoundEvents.BEACON_ACTIVATE, 6, 0.4F);
            }
            if (age == FALLS) {
                a.flash();
                a.playSound(SoundEvents.GENERIC_EXPLODE.value(), 8, 0.3F);
                a.playSound(SoundEvents.TOTEM_USE, 6, 0.4F);
                a.mark(level, Kind.WAVE, middle, Astra.RADIUS + 6, 0, 22, GOLD);
                for (LivingEntity e : a.enemies(level)) {
                    e.invulnerableTime = 0;
                    e.hurt(ModDamage.of(level, ModDamage.TRUE, a), e.getMaxHealth() * (SHARE + MORE * a.barrier()));
                }
                a.become(Layout.GARDEN, Astra.Scene.GARDEN);
            }
            return age < OVER;
        }

        @Override
        void end(ServerLevel level) {
            if (age < FALLS) return;
            a.reborn();
            a.tell(level, ChatFormatting.GREEN, a.barrier() == 0 ? "astra.chance" : "astra.mode");
        }
    }

    private Arts() {}
}