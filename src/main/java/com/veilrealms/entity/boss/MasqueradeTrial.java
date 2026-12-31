package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Shadow Masquerade. Pandea stands in a ring of figures that look exactly like her. For a moment a light shows which one
 * she is, then they whirl around each other and change places, and the players have to strike the right one. Three
 * rounds, each faster than the one before. A wrong one bursts; three wrong ones, or nobody struck in time, and it is lost.
 */
public final class MasqueradeTrial extends LordTrial<Pandea> {
    public static final int ROUNDS = 3, MISTAKES = 3, SHOW = 50, GUESS = 200;
    private static final int FOUND = 26, POOLS = 55;
    private static final int[] SWAPS = {5, 7, 8}, PACE = {18, 14, 12};
    private static final double RING = 11;

    private final List<ShadowMask> masks = new ArrayList<>();
    /** The place of each mask in the ring, and with whom it changes places right now (-1: nobody). */
    private int[] place = {}, partner = {};
    private ShadowMask.Mood mood = ShadowMask.Mood.SHOW;
    @Nullable
    private ShadowMask truth;
    @Nullable
    private MagicCircle seal;
    private int round, clock, mistakes, places;
    private double turn;

    MasqueradeTrial(Pandea boss) {
        super(boss, "masquerade", BossEvent.BossBarColor.PURPLE);
    }

    /** The one that is really her. */
    @Nullable
    public ShadowMask truth() {
        return truth;
    }

    public List<ShadowMask> masks() {
        return masks;
    }

    public ShadowMask.Mood mood() {
        return mood;
    }

    public int round() {
        return round;
    }

    @Override
    protected void start(ServerLevel level) {
        round = mistakes = 0;
        turn = boss.getRandom().nextDouble() * 6;
        seal = MagicCircle.place(level, boss, MagicCircle.Kind.SEAL, middle.add(0, 0.06, 0), RING + 2, 0, 0).lasting(20 * 120).tint(0xA04BFF);
        boss.setInvisible(true);
        boss.playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 4, 0.5F);
        form(level);
    }

    /** A full ring, in a new order. */
    private void form(ServerLevel level) {
        masks.forEach(ShadowMask::vanish);
        masks.clear();
        places = 5 + Math.min(4, boss.party()) + round;
        place = new int[places];
        partner = new int[places];
        for (int i = 0; i < places; i++) {
            place[i] = i;
            partner[i] = -1;
            ShadowMask mask = ShadowMask.create(level, this);
            masks.add(mask);
            move(mask, spot(i), true);
            level.addFreshEntity(mask);
            level.sendParticles(ModParticles.SMOKE.get(), mask.getX(), mask.getY() + 1, mask.getZ(), 14, 0.3, 0.7, 0.3, 0.02);
        }
        truth = masks.get(boss.getRandom().nextInt(places));
        truth.light(true);
        next(ShadowMask.Mood.SHOW);
        boss.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 4, 0.7F);
    }

    private void next(ShadowMask.Mood to) {
        mood = to;
        clock = 0;
        for (ShadowMask mask : masks) mask.show(to);
    }

    private Vec3 spot(double index) {
        double a = turn + index * 2 * Math.PI / places;
        return middle.add(Math.cos(a) * RING, 0, Math.sin(a) * RING);
    }

    private void move(ShadowMask mask, Vec3 at, boolean first) {
        float yaw = (float) Math.toDegrees(Math.atan2(-(middle.x - at.x), middle.z - at.z)) + (mood == ShadowMask.Mood.DANCE && !first ? clock * 40 : 0);
        if (first) mask.moveTo(at.x, at.y, at.z, yaw, 0);
        else mask.setPos(at.x, at.y, at.z);
        mask.setYRot(yaw);
        mask.setYBodyRot(yaw);
        mask.setYHeadRot(yaw);
    }

    @Override
    protected void play(ServerLevel level) {
        hover(9);
        clock++;
        int stage = Math.min(round, ROUNDS - 1);
        switch (mood) {
            case SHOW -> {
                if (truth != null) level.sendParticles(ModParticles.GOLD.get(), truth.getX(), truth.getY() + 1.2, truth.getZ(), 6, 0.3, 0.6, 0.3, 0.15);
                if (clock % 10 == 1) tell(level, text("watch", round + 1, ROUNDS).withStyle(ChatFormatting.GOLD));
                if (clock >= SHOW) {
                    if (truth != null) truth.light(false);
                    next(ShadowMask.Mood.DANCE);
                }
            }
            case DANCE -> dance(level, SWAPS[stage], PACE[stage]);
            case GUESS -> {
                if (clock % 10 == 1) tell(level, text("strike", round + 1, ROUNDS, Mth.positiveCeilDiv(GUESS - clock, 20), MISTAKES - mistakes).withStyle(clock > GUESS - 80 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
                if (clock % 20 == 0) boss.playSound(SoundEvents.NOTE_BLOCK_HAT.value(), 3, clock > GUESS - 80 ? 1.6F : 1);
            }
            case FOUND -> {
                if (clock >= FOUND) {
                    if (++round >= ROUNDS) {
                        Vec3 at = truth == null ? middle : truth.position();
                        boss.playSound(SoundEvents.GLASS_BREAK, 4, 0.5F);
                        win(level, RealmBoss.ground(level, at.x, at.y, at.z));
                        return;
                    }
                    form(level);
                }
            }
        }
        for (int i = 0; i < masks.size(); i++) if (mood != ShadowMask.Mood.DANCE || partner[i] < 0) move(masks.get(i), spot(place[i]), false);
        if (ticks % 5 == 1) show(level, mood == ShadowMask.Mood.GUESS ? 1 - clock / (float) GUESS : 1);
        // from the second round on nobody can just stand there and watch
        if (round > 0 && (mood == ShadowMask.Mood.DANCE || mood == ShadowMask.Mood.GUESS) && ticks % POOLS == 0) for (LivingEntity foe : boss.foes(level, 30))
            MagicCircle.place(level, boss, MagicCircle.Kind.SIGIL, RealmBoss.ground(level, foe.getX(), foe.getY(), foe.getZ()).add(0, 0.06, 0), 2.6, 26, boss.skill(4));
        if (mood == ShadowMask.Mood.GUESS && clock >= GUESS) lose(level);
    }

    /** Pairs circle around the point between them until each stands where the other one was. In the later rounds two pairs at a time, and the whole ring turns. */
    private void dance(ServerLevel level, int swaps, int pace) {
        RandomSource random = boss.getRandom();
        int step = (clock - 1) % pace, number = (clock - 1) / pace;
        if (step == 0) {
            for (int i = 0; i < partner.length; i++) if (partner[i] > i) { // the last pair has arrived
                int other = partner[i], old = place[i];
                place[i] = place[other];
                place[other] = old;
            }
            java.util.Arrays.fill(partner, -1);
            if (number >= swaps) {
                next(ShadowMask.Mood.GUESS);
                boss.playSound(SoundEvents.BELL_BLOCK, 4, 0.6F);
                return;
            }
            int her = masks.indexOf(truth);
            for (int pair = 0; pair < (round > 0 ? 2 : 1); pair++) {
                int a = pair == 0 && random.nextInt(4) > 0 ? her : random.nextInt(places), b = random.nextInt(places);
                if (a == b || partner[a] >= 0 || partner[b] >= 0) {
                    if (pair == 0) b = (a + 1 + random.nextInt(places - 1)) % places;
                    else continue;
                }
                partner[a] = b;
                partner[b] = a;
            }
            boss.playSound(SoundEvents.PHANTOM_FLAP, 4, 0.7F + number * 0.06F);
        }
        if (round > 0) turn += 0.012 * round;
        double t = (step + 1) / (double) pace, angle = Math.PI * t * t * (3 - 2 * t);
        for (int i = 0; i < partner.length; i++) {
            if (partner[i] < 0) continue;
            Vec3 mine = spot(place[i]), other = spot(place[partner[i]]), half = mine.subtract(other).scale(0.5);
            Vec3 around = new Vec3(half.x * Math.cos(angle) - half.z * Math.sin(angle), 0, half.x * Math.sin(angle) + half.z * Math.cos(angle));
            move(masks.get(i), mine.add(other).scale(0.5).add(around), false);
            level.sendParticles(ModParticles.SHADE.get(), masks.get(i).getX(), masks.get(i).getY() + 0.8, masks.get(i).getZ(), 2, 0.2, 0.6, 0.2, 0);
        }
    }

    /** Somebody has made a choice. */
    public void guess(ShadowMask mask, LivingEntity who) {
        if (!isPlaying() || mood != ShadowMask.Mood.GUESS || !masks.contains(mask) || !(boss.level() instanceof ServerLevel level)) return;
        if (mask == truth) {
            truth.light(true);
            next(ShadowMask.Mood.FOUND);
            level.sendParticles(ModParticles.GOLD.get(), mask.getX(), mask.getY() + 1.2, mask.getZ(), 60, 0.4, 0.8, 0.4, 0.5);
            boss.playSound(SoundEvents.PLAYER_LEVELUP, 3, 1.2F);
            boss.playSound(SoundEvents.ILLUSIONER_HURT, 4, 0.8F);
            tell(level, text("found").withStyle(ChatFormatting.GREEN));
            return;
        }
        mistakes++;
        int index = masks.indexOf(mask);
        masks.remove(index);
        place = without(place, index);
        partner = without(partner, index);
        java.util.Arrays.fill(partner, -1);
        level.sendParticles(ModParticles.BLAST.get(), mask.getX(), mask.getY() + 1, mask.getZ(), 4, 0.5, 0.6, 0.5, 0);
        level.sendParticles(ModParticles.VENOM.get(), mask.getX(), mask.getY() + 1, mask.getZ(), 60, 1.2, 0.8, 1.2, 0.02);
        boss.playSound(SoundEvents.WITCH_CELEBRATE, 4, 0.7F);
        for (LivingEntity foe : boss.foes(level, 40)) {
            if (foe != who && foe.distanceTo(mask) > 4) continue;
            foe.invulnerableTime = 0;
            foe.hurt(ModDamage.of(level, ModDamage.SHADOW, boss), boss.skill(7));
            foe.addEffect(new MobEffectInstance(ModEffects.PANDEMIC, 80, 0), boss);
        }
        mask.vanish();
        tell(level, text("wrong").withStyle(ChatFormatting.RED));
        if (mistakes >= MISTAKES) lose(level);
    }

    private static int[] without(int[] all, int index) {
        int[] rest = new int[all.length - 1];
        for (int i = 0; i < rest.length; i++) rest[i] = all[i < index ? i : i + 1];
        return rest;
    }

    @Override
    protected void clean() {
        List.copyOf(masks).forEach(ShadowMask::vanish);
        masks.clear();
        truth = null;
        if (seal != null) seal.discard();
        seal = null;
    }
}