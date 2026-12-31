package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.registry.ModDamage;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Feed the Black Hole. A great black hole opens in the middle of the arena, and lost stars drift around it. The players
 * knock them in like billiard balls: a star flies where the one who hits it is looking, bounces off the rim and off other
 * stars, and bends towards the hole when it passes close by. The hole races around, faster with every star, and rises and
 * sinks: only while it is low, above a green circle, it catches them. So one has to aim ahead of it, at the right moment. Void hurls some of them back,
 * and he does not only watch: bolts from above (the stars stop them), rifts below everybody's feet, and a blow out of a portal
 * in somebody's back. Enough stars, and it collapses.
 */
public final class StarfallTrial extends LordTrial<TheVoid> {
    public static final int TIME = 500;
    /** Stars that come closer to the middle than this are gone. */
    public static final double MOUTH = 2.4;
    private static final double RIM = 23, REACH = 6.5, HIGH = 1.7, DANGER = 2.9;
    /** It rises by twice this and comes down again in so many ticks; up to the last height it reaches the stars. */
    private static final double SWING = 2, LOW = 3.9;
    private static final int CYCLE = 70, GREEN = 0x50FF70, VIOLET = 0xC060FF;
    private static final int THROW = 130, GULP = 50, STILL = 50;
    /** Blocks in a tick: a sprint at first, much faster than one before the last star. */
    private static final double PACE = 0.3, FASTER = 0.06, ROAM = 13;

    /** His own attacks: the first one, how far apart, and how much closer together below a third of his health. */
    private static final int FIRST = 60, EVERY = 46, HURRY = 10;
    /** The blow out of the portal: when he comes out, when he strikes, when he leaves again. */
    private static final int COMES = 16, STRIKES = 25, LEAVES = 34;
    private static final int RIFT_DELAY = 24, ROSE = 0xFF3A78;
    private static final double RIFT = 2.4, BLADE = 3.2;
    private static final net.minecraft.core.particles.DustParticleOptions EDGE = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1, 0.25F, 0.45F), 1.6F);

    private record Rift(Vec3 at, int bursts, MagicCircle sign) {}

    private final List<Rift> rifts = new ArrayList<>();
    private final int[] hits = new int[2];
    private int nextAttack, attacks, dive;
    private Vec3 gate = Vec3.ZERO;

    private final List<LostStar> stars = new ArrayList<>();
    @Nullable
    private MagicCircle seal;
    private int fed;
    /** The ground below the hole, how it moves, and where it wants to go. */
    private Vec3 at = Vec3.ZERO, drift = Vec3.ZERO, aim = Vec3.ZERO;

    StarfallTrial(TheVoid boss) {
        super(boss, "starfall", BossEvent.BossBarColor.WHITE);
    }

    public List<LostStar> stars() {
        return stars;
    }

    /** How often a rift or his blade has hit somebody. */
    public int riftHits() {
        return hits[0];
    }

    public int bladeHits() {
        return hits[1];
    }

    public int fed() {
        return fed;
    }

    public int needed() {
        return 3 + boss.party();
    }

    public Vec3 hole() {
        return at.add(0, height(ticks), 0);
    }

    private static double height(int ticks) {
        return HIGH + (ticks < STILL ? 0 : SWING * (1 - Math.cos((ticks - STILL) * 2 * Math.PI / CYCLE)));
    }

    /** Whether it will catch stars in so many ticks. */
    public boolean isLow(int ahead) {
        return height(ticks + ahead) < LOW;
    }

    /** How far the hole moves in one tick. */
    public Vec3 drift() {
        return drift;
    }

    /** In wide curves from one place to the next, never close to the rim. */
    private void wander() {
        if (ticks < STILL) return;
        var random = boss.getRandom();
        for (int i = 0; i < 20 && aim.distanceTo(at) < 4; i++) {
            double a = random.nextDouble() * 2 * Math.PI, far = ROAM * Math.sqrt(random.nextDouble());
            Vec3 next = middle.add(Math.cos(a) * far, 0, Math.sin(a) * far);
            if (next.distanceTo(at) > 9) aim = next;
        }
        double pace = PACE + FASTER * Math.min(fed, 4);
        Vec3 way = aim.subtract(at);
        drift = drift.scale(0.88).add(way.length() < 0.01 ? Vec3.ZERO : way.normalize().scale(pace * 0.12));
        if (drift.length() > pace) drift = drift.normalize().scale(pace);
        at = at.add(drift);
        boss.moveHole(hole());
        if (seal != null) {
            seal.setPos(at.x, at.y + 0.06, at.z);
            if (isLow(0) != isLow(-1)) seal.tint(isLow(0) ? GREEN : VIOLET);
        }
        stars.forEach(star -> star.aimAt(hole()));
    }

    @Override
    protected void start(ServerLevel level) {
        fed = attacks = dive = hits[0] = hits[1] = 0;
        nextAttack = FIRST;
        at = aim = middle;
        drift = Vec3.ZERO;
        boss.openHole(hole());
        seal = MagicCircle.place(level, boss, MagicCircle.Kind.SEAL, middle.add(0, 0.06, 0), DANGER + 1.5, 0, 0).lasting(TIME + 100).tint(GREEN);
        for (int i = 0; i < 4 + boss.party(); i++) appear(level, i * 2 * Math.PI / (4 + boss.party()) + 0.4);
        boss.playSound(SoundEvents.PORTAL_TRIGGER, 3, 0.4F);
        boss.playSound(SoundEvents.END_PORTAL_SPAWN, 2, 0.6F);
    }

    private void appear(ServerLevel level, double angle) {
        double far = 11 + boss.getRandom().nextDouble() * 6;
        Vec3 to = middle.add(Math.cos(angle) * far, 1, Math.sin(angle) * far);
        for (int k = 1; k < 32 && (to.distanceTo(at) < 9 || !level.noCollision(new net.minecraft.world.phys.AABB(to, to).inflate(0.8))); k++) to = middle.add(Math.cos(angle + k * 0.2) * far, 1, Math.sin(angle + k * 0.2) * far);
        stars.add(LostStar.create(level, this, to));
        level.sendParticles(ModParticles.HOLY.get(), to.x, to.y + 6, to.z, 40, 0.1, 3, 0.1, 0.02); // it fell from the sky
        level.playSound(null, to.x, to.y, to.z, SoundEvents.AMETHYST_BLOCK_RESONATE, boss.getSoundSource(), 3, 1.4F);
    }

    @Override
    protected void play(ServerLevel level) {
        if (dive == 0) hover(8 + Math.sin(ticks * 0.08) * 0.4);
        attack(level);
        wander();
        var random = boss.getRandom();
        Vec3 hole = hole();
        for (LostStar star : List.copyOf(stars)) {
            fly(level, star);
            if (isLow(0) && Math.hypot(star.getX() - at.x, star.getZ() - at.z) < MOUTH) {
                if (star.struck) swallow(level, star);
                else spit(level, star);
            }
        }
        collide();
        if (fed >= needed()) {
            collapse(level);
            return;
        }
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * 2 * Math.PI, far = 4 + random.nextDouble() * 7;
            level.sendParticles(ModParticles.SHADE.get(), hole.x, hole.y - 0.6, hole.z, 0, Math.cos(a) * far, random.nextDouble() * 4 - 2, Math.sin(a) * far, 1);
        }
        if (ticks % 20 == 0) boss.playSound(SoundEvents.PORTAL_AMBIENT, 2, 0.4F);
        for (LivingEntity foe : boss.foes(level, 30)) {
            Vec3 way = foe.position().subtract(at).multiply(1, 0, 1);
            double far = way.length();
            Vec3 out = far < 0.1 ? new Vec3(1, 0, 0) : way.scale(1 / far);
            if (far < DANGER && isLow(0) && Math.abs(foe.getY() - middle.y) < 4 && ticks % 10 == 0) { // it does not like how you taste
                foe.hurt(ModDamage.of(level, ModDamage.SHADOW, boss), boss.skill(6));
                foe.setDeltaMovement(out.x * 1.2, 0.45, out.z * 1.2);
                foe.hurtMarked = true;
            } else if (ticks % GULP == 0 && far < 13) {
                foe.setDeltaMovement(-out.x * 0.55, 0.12, -out.z * 0.55);
                foe.hurtMarked = true;
            }
        }
        if (ticks % GULP == 0) boss.playSound(SoundEvents.WARDEN_HEARTBEAT, 3, 0.5F);
        if (ticks % THROW == 0 && dive == 0) hurl(level);
        if (ticks % 5 == 1) show(level, 1 - ticks / (float) TIME);
        if (ticks > 40 && ticks % 10 == 1) tell(level, text("left", fed, needed(), (TIME - ticks) / 20).withStyle(TIME - ticks < 120 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
        if (ticks >= TIME) lose(level);
    }

    // ---------------------------------------------------------------- his own attacks
    /** One after the other, never two at once; the rifts burst on their own. */
    private void attack(ServerLevel level) {
        for (Rift rift : List.copyOf(rifts)) {
            if (ticks >= rift.bursts) burst(level, rift);
            else if (ticks % 3 == 0) RealmBoss.circle(level, EDGE, rift.at, RIFT, 18); // the floor is dark, so the edge has to glow
        }
        if (dive > 0) {
            blade(level);
            return;
        }
        if (ticks < nextAttack || TIME - ticks < 30) return;
        List<LivingEntity> foes = boss.foes(level, 40);
        if (foes.isEmpty()) return;
        nextAttack = ticks + EVERY - (boss.getHealth() < boss.getMaxHealth() / 3 ? HURRY : 0);
        LivingEntity foe = foes.get(boss.getRandom().nextInt(foes.size()));
        switch (attacks++ % 3) {
            case 0 -> {
                for (LivingEntity each : foes) boss.volley(level, each, 3, 9, 5, 1.2F);
                boss.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            }
            case 1 -> {
                for (LivingEntity each : foes) {
                    rift(level, each.position());
                    double turn = boss.getRandom().nextDouble() * 2 * Math.PI;
                    for (int i = 0; i < 2; i++) rift(level, each.position().add(Math.cos(turn + i * Math.PI) * 4, 0, Math.sin(turn + i * Math.PI) * 4));
                }
                boss.playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 3, 0.6F);
            }
            default -> {
                Vec3 look = Vec3.directionFromRotation(0, foe.getYRot()), spot = foe.position().subtract(look.scale(2)), off = spot.subtract(middle).multiply(1, 0, 1);
                if (off.length() > RIM - 1) spot = middle.add(off.normalize().scale(RIM - 1));
                gate = RealmBoss.ground(level, spot.x, middle.y, spot.z);
                boss.setTarget(foe);
                level.sendParticles(ModParticles.DUSK.get(), boss.getX(), boss.getY() + 1.5, boss.getZ(), 60, 0.5, 1.2, 0.5, 0.1);
                boss.setInvisible(true);
                level.playSound(null, gate.x, gate.y, gate.z, SoundEvents.PORTAL_TRIGGER, boss.getSoundSource(), 1.5F, 1.6F);
                dive = 1;
            }
        }
    }

    private void rift(ServerLevel level, Vec3 to) {
        if (to.subtract(middle).horizontalDistance() > RIM) return;
        Vec3 spot = new Vec3(to.x, RealmBoss.ground(level, to.x, middle.y, to.z).y, to.z);
        rifts.add(new Rift(spot, ticks + RIFT_DELAY, MagicCircle.place(level, boss, MagicCircle.Kind.SEAL, spot.add(0, 0.08, 0), RIFT, 0, 0).lasting(RIFT_DELAY + 20).tint(ROSE)));
    }

    private void burst(ServerLevel level, Rift rift) {
        rifts.remove(rift);
        rift.sign.discard();
        level.sendParticles(ModParticles.BLAST.get(), rift.at.x, rift.at.y + 0.6, rift.at.z, 3, 0.6, 0.3, 0.6, 0);
        level.sendParticles(ModParticles.DUSK.get(), rift.at.x, rift.at.y + 0.4, rift.at.z, 60, 0.7, 1, 0.7, 0.25);
        level.playSound(null, rift.at.x, rift.at.y, rift.at.z, SoundEvents.GENERIC_EXPLODE.value(), boss.getSoundSource(), 1.2F, 1.4F);
        for (LivingEntity foe : boss.foes(level, 40)) {
            if (foe.position().subtract(rift.at).horizontalDistance() > RIFT || Math.abs(foe.getY() - rift.at.y) > 2.5) continue;
            if (!foe.hurt(ModDamage.of(level, ModDamage.SHADOW, boss), boss.skill(7))) continue;
            foe.setDeltaMovement(foe.getDeltaMovement().x, 0.55, foe.getDeltaMovement().z);
            foe.hurtMarked = true;
            hits[0]++;
        }
    }

    /** The portal opens in the back of its victim, he steps out, raises his blade, strikes, and is gone again. */
    private void blade(ServerLevel level) {
        dive++;
        boss.setDeltaMovement(Vec3.ZERO);
        LivingEntity foe = boss.getTarget();
        if (dive < COMES) {
            for (int k = 0; k < 10; k++) {
                double a = (k + dive * 0.3) * Math.PI / 5;
                level.sendParticles(ModParticles.SHADE.get(), gate.x + Math.cos(a) * 0.9, gate.y + 1.4 + Math.sin(a) * 1.4, gate.z, 1, 0, 0, 0, 0);
            }
            level.sendParticles(ModParticles.HOLY.get(), gate.x, gate.y + 1.4, gate.z, 2, 0.3, 0.7, 0.3, 0.02);
        } else if (dive == COMES) {
            boss.teleportTo(gate.x, gate.y, gate.z);
            boss.setInvisible(false);
            boss.playSound(SoundEvents.ENDERMAN_TELEPORT, 2, 0.5F);
        }
        if (dive >= COMES && dive < STRIKES && foe != null) boss.lookAt(foe, 360, 360);
        if (dive == STRIKES) {
            boss.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            boss.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, 0.5F);
            level.sendParticles(ModParticles.SLASH.get(), boss.getX(), boss.getY() + 1.2, boss.getZ(), 8, 1.4, 0.3, 1.4, 0);
            for (LivingEntity each : boss.foes(level, BLADE)) if (each.hurt(boss.damageSources().mobAttack(boss), boss.skill(9))) hits[1]++;
        }
        if (dive < LEAVES) return;
        level.sendParticles(ModParticles.DUSK.get(), boss.getX(), boss.getY() + 1.5, boss.getZ(), 60, 0.5, 1.2, 0.5, 0.1);
        boss.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.5F, 0.7F);
        dive = 0;
    }

    /** One tick of a star's way. */
    private void fly(ServerLevel level, LostStar star) {
        Vec3 to = at.subtract(star.position()).multiply(1, 0, 1), inwards = middle.subtract(star.position()).multiply(1, 0, 1);
        double far = to.length();
        Vec3 speed = star.speed.scale(0.955);
        if (far > REACH && speed.length() < 0.1) star.struck = false; // it lies still: the hole does not get it for nothing by coming along
        if (far < REACH && far > 0.1 && isLow(0)) speed = speed.add(to.scale(1 / far * 0.045 * (1.3 - far / REACH)));
        if (inwards.length() > RIM && speed.dot(inwards) < 0) { // off the rim
            Vec3 in = inwards.normalize();
            speed = speed.subtract(in.scale(2 * speed.dot(in))).scale(0.85);
            star.ring();
        }
        Vec3 before = star.position();
        star.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(speed.x, (middle.y + 0.7 + Math.sin(star.tickCount * 0.1) * 0.15 - star.getY()) * 0.2, speed.z));
        Vec3 done = star.position().subtract(before);
        if (star.horizontalCollision) {
            boolean x = Math.abs(done.x - speed.x) > 1.0E-4, z = Math.abs(done.z - speed.z) > 1.0E-4;
            speed = new Vec3(x ? -speed.x * 0.85 : speed.x, 0, z ? -speed.z * 0.85 : speed.z);
            star.ring();
        }
        star.speed = new Vec3(speed.x, 0, speed.z);
        if (!star.isHot()) return;
        level.sendParticles(ModParticles.SPORE.get(), star.getX(), star.getY() + 0.6, star.getZ(), 4, 0.2, 0.2, 0.2, 0);
        for (LivingEntity foe : boss.foes(level, 40)) if (foe.getBoundingBox().inflate(0.35).intersects(star.getBoundingBox())) {
            foe.hurt(ModDamage.of(level, ModDamage.SHADOW, boss), boss.skill(6));
            star.cool();
            star.speed = star.speed.scale(-0.4);
            break;
        }
    }

    /** Equal weights: where two of them meet they exchange what drives them into each other. */
    private void collide() {
        for (int i = 0; i < stars.size(); i++) for (int k = i + 1; k < stars.size(); k++) {
            LostStar a = stars.get(i), b = stars.get(k);
            Vec3 between = b.position().subtract(a.position()).multiply(1, 0, 1);
            double far = between.length();
            if (far > 1.25 || far < 0.01) continue;
            Vec3 line = between.scale(1 / far);
            double into = a.speed.subtract(b.speed).dot(line);
            if (into <= 0) continue;
            a.struck = b.struck = a.struck || b.struck;
            a.speed = a.speed.subtract(line.scale(into * 0.95));
            b.speed = b.speed.add(line.scale(into * 0.95));
            a.ring();
        }
    }

    /** Nobody has touched this one, so the hole does not want it: back out it goes, the way it came. */
    private void spit(ServerLevel level, LostStar star) {
        Vec3 out = star.position().subtract(at).multiply(1, 0, 1);
        star.speed = (out.length() < 0.05 ? new Vec3(1, 0, 0) : out.normalize()).scale(0.9);
        level.sendParticles(ModParticles.DUSK.get(), star.getX(), star.getY() + 0.6, star.getZ(), 20, 0.2, 0.2, 0.2, 0.2);
        star.ring();
    }

    private void swallow(ServerLevel level, LostStar star) {
        stars.remove(star);
        star.discard();
        fed++;
        Vec3 hole = hole();
        level.sendParticles(ModParticles.FLARE.get(), hole.x, hole.y, hole.z, 1, 0, 0, 0, 0);
        level.sendParticles(ModParticles.HOLY.get(), hole.x, hole.y, hole.z, 60, 0.3, 0.3, 0.3, 0.35);
        boss.playSound(SoundEvents.BEACON_POWER_SELECT, 4, 0.7F + fed * 0.12F);
        boss.playSound(SoundEvents.ENDERMAN_HURT, 4, 0.4F);
        if (fed < needed()) appear(level, boss.getRandom().nextDouble() * 2 * Math.PI);
    }

    /** Whether the straight way from one place to the other leads through the hole. */
    private boolean crosses(Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from).multiply(1, 0, 1), hole = at.subtract(from).multiply(1, 0, 1);
        double part = way.lengthSqr() < 0.01 ? 0 : Math.clamp(hole.dot(way) / way.lengthSqr(), 0, 1);
        return hole.subtract(way.scale(part)).length() < MOUTH + 0.8;
    }

    /** He takes the star that is nearest to the hole and throws it at somebody. It can be struck back. */
    private void hurl(ServerLevel level) {
        List<LivingEntity> foes = boss.foes(level, 40);
        if (foes.isEmpty()) return;
        LivingEntity foe = foes.get(boss.getRandom().nextInt(foes.size()));
        LostStar star = stars.stream().filter(s -> s.speed.length() < 0.25 && !crosses(s.position(), foe.position())).min(java.util.Comparator.comparingDouble(s -> s.position().distanceToSqr(at))).orElse(null);
        if (star == null) return;
        Vec3 way = foe.position().subtract(star.position()).multiply(1, 0, 1);
        if (way.length() < 0.5) return;
        star.speed = way.normalize().scale(0.95);
        star.struck = false;
        star.heat(34);
        for (int i = 0; i <= 12; i++) {
            Vec3 p = boss.getEyePosition().lerp(star.position().add(0, 0.6, 0), i / 12.0);
            level.sendParticles(ModParticles.SHADE.get(), p.x, p.y, p.z, 3, 0.05, 0.05, 0.05, 0);
        }
        boss.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        boss.playSound(SoundEvents.EVOKER_CAST_SPELL, 3, 0.5F);
    }

    /** It has had more than it can hold, and pulls its master down with it. */
    private void collapse(ServerLevel level) {
        Vec3 hole = hole();
        level.sendParticles(ModParticles.DUSK.get(), hole.x, hole.y, hole.z, 300, 0.3, 0.3, 0.3, 1.2);
        level.sendParticles(ModParticles.GREAT_BLAST.get(), hole.x, hole.y, hole.z, 3, 1, 0.6, 1, 0);
        level.sendParticles(ModParticles.FLARE.get(), hole.x, hole.y, hole.z, 2, 0, 0, 0, 0);
        boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.5F);
        boss.playSound(SoundEvents.SHIELD_BREAK, 4, 0.5F);
        LivingEntity near = boss.foes(level, RANGE).stream().min(java.util.Comparator.comparingDouble(f -> f.position().distanceToSqr(at))).orElse(null);
        Vec3 way = near == null ? new Vec3(1, 0, 0) : near.position().subtract(at).multiply(1, 0, 1);
        way = way.length() < 0.1 ? new Vec3(1, 0, 0) : way.normalize();
        boss.breakShields();
        win(level, RealmBoss.ground(level, at.x + way.x * 5, at.y, at.z + way.z * 5));
    }

    @Override
    protected void clean() {
        List.copyOf(stars).forEach(LostStar::discard);
        stars.clear();
        rifts.forEach(rift -> rift.sign.discard());
        rifts.clear();
        dive = 0;
        boss.closeHole();
        if (seal != null) seal.discard();
        seal = null;
    }
}