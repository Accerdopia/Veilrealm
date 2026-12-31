package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What the crater does during the fight with Ghastanious: three machines to start, a bombardment with few safe places,
 * and a floor that falls away. One at a time, in random order, and harder with every phase.
 */
public final class CraterTrials {
    public enum Trial { DEVICES, BOMBS, FLOOR }

    /** The part of the crater that is used, from the altar outwards. */
    private static final double ARENA = 35;
    public static final int FIRST = 260, BETWEEN = 360, DEVICE_TIME = 500, SHIELD_DOWN = 300;
    private static final int BLAST_DELAY = 24;
    /** Circles this far apart leave no gap between them. */
    private static final double BOMB = 4, BOMB_STEP = BOMB * 1.7;
    private static final int BOMB_DELAY = 74, BOMB_PAUSE = 24;
    private static final int[] SAFE_SPOTS = {4, 2, 1}, BOMB_WAVES = {1, 2, 3};
    private static final double[] SAFE_RADIUS = {5, 4, 3};
    /** Nobody gets a bombardment without a safe place this close. */
    private static final double REACHABLE = 13;
    private static final int TILE = 8, TILE_WARNING = 36;
    private static final int[] TILES = {7, 11, 5}, TILE_EVERY = {60, 50, 16}, TILE_WAVES = {4, 5, 18}, TILE_LASTS = {70, 80, 60};

    private final Ghastanious boss;
    private final List<PowerDevice> devices = new ArrayList<>();
    private final List<Vec3> bombs = new ArrayList<>();
    private final List<MagicCircle> signs = new ArrayList<>();
    private Trial trial, last;
    private Vec3 middle = Vec3.ZERO;
    private int ticks, wait = FIRST, shieldDown, blast;

    CraterTrials(Ghastanious boss) {
        this.boss = boss;
    }

    public Trial current() {
        return trial;
    }

    public List<PowerDevice> devices() {
        return devices;
    }

    public List<Vec3> bombs() {
        return bombs;
    }

    boolean shieldBroken() {
        return shieldDown > 0;
    }

    private int stage() {
        return boss.isArmageddon() ? 2 : boss.phase() - 1;
    }

    private RandomSource random() {
        return boss.getRandom();
    }

    // ---------------------------------------------------------------- one after the other
    void tick(ServerLevel level, LivingEntity target) {
        if (shieldDown > 0) shieldDown--;
        if (blast > 0 && --blast == 0) punish(level);
        if (trial == null) {
            if (target == null || --wait > 0) return;
            // the machines feed the shield of the ghast; without it there is nothing to switch off
            List<Trial> choice = new ArrayList<>(List.of(Trial.values()));
            choice.remove(last);
            if (boss.isArmageddon() || shieldDown > 0) choice.remove(Trial.DEVICES);
            begin(level, choice.get(random().nextInt(choice.size())));
            return;
        }
        ticks++;
        switch (trial) {
            case DEVICES -> devices(level);
            case BOMBS -> bombs(level);
            case FLOOR -> floor(level);
        }
    }

    public void begin(ServerLevel level, Trial next) {
        cancel();
        trial = last = next;
        ticks = 0;
        if (boss.home() != null) middle = Vec3.atBottomCenterOf(boss.home().below());
        else {
            LivingEntity target = boss.getTarget();
            Vec3 at = target == null ? boss.position() : target.position();
            middle = Ghastanious.ground(level, at.x, at.y, at.z);
        }
        if (next == Trial.DEVICES) {
            double turn = random().nextDouble() * 2 * Math.PI;
            for (int i = 0; i < 3; i++) devices.add(PowerDevice.place(level, boss, spot(level, turn + (i + random().nextDouble() * 0.5) * 2 * Math.PI / 3)));
            boss.playSound(SoundEvents.CONDUIT_ACTIVATE, 5, 0.7F);
        }
        tell(level, Component.translatable("message.veilrealms.trial." + next.name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.GOLD));
    }

    /** Stops whatever is going on and takes everything away that belongs to it. */
    void cancel() {
        devices.forEach(PowerDevice::discard);
        signs.forEach(MagicCircle::discard);
        devices.clear();
        signs.clear();
        bombs.clear();
        trial = null;
        blast = 0;
        wait = BETWEEN;
    }

    void reset() {
        cancel();
        shieldDown = 0;
        last = null;
        wait = FIRST;
    }

    private void tell(ServerLevel level, Component text) {
        for (Player player : level.players()) if (player.distanceTo(boss) < 48) player.displayClientMessage(text, true);
    }

    private boolean isFloor(ServerLevel level, double x, double z) {
        BlockPos below = BlockPos.containing(x, middle.y - 0.5, z);
        return !level.getBlockState(below).getCollisionShape(level, below).isEmpty() && level.getBlockState(below.above()).getCollisionShape(level, below.above()).isEmpty();
    }

    /** A place to stand on the floor of the crater, as close to the wished direction as the walls allow. */
    private Vec3 spot(ServerLevel level, double angle) {
        for (int i = 0; i < 40; i++) {
            double a = angle + (random().nextDouble() - 0.5) * i * 0.05, r = 11 + random().nextDouble() * 12;
            Vec3 at = middle.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            boolean free = true;
            for (int k = 0; k < 9; k++) free &= isFloor(level, at.x + k % 3 - 1, at.z + k / 3 - 1);
            if (free) return at;
        }
        return Ghastanious.ground(level, middle.x + Math.cos(angle) * 6, middle.y, middle.z + Math.sin(angle) * 6);
    }

    // ---------------------------------------------------------------- A: three machines
    private void devices(ServerLevel level) {
        int running = (int) devices.stream().filter(PowerDevice::isRunning).count();
        if (running == devices.size()) {
            cancel();
            shieldDown = SHIELD_DOWN;
            level.sendParticles(ModParticles.GREAT_BLAST.get(), boss.getX(), boss.getY() + 2, boss.getZ(), 3, 1, 1, 1, 0);
            boss.playSound(SoundEvents.SHIELD_BREAK, 5, 0.6F);
            boss.playSound(SoundEvents.GHAST_HURT, 5, 0.5F);
            tell(level, Component.translatable("message.veilrealms.trial.shield_down", SHIELD_DOWN / 20).withStyle(ChatFormatting.GREEN));
        } else if (ticks >= DEVICE_TIME) {
            cancel();
            blast = BLAST_DELAY;
            boss.playSound(SoundEvents.GHAST_SCREAM, 6, 0.5F);
            tell(level, Component.translatable("message.veilrealms.trial.failed").withStyle(ChatFormatting.RED));
        } else if (ticks % 10 == 0) {
            int left = (DEVICE_TIME - ticks) / 20;
            tell(level, Component.translatable("message.veilrealms.trial.devices_left", running, devices.size(), left).withStyle(left < 6 ? ChatFormatting.RED : ChatFormatting.GOLD));
            if (left < 6 && ticks % 20 == 0) boss.playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 5, 0.6F);
        }
    }

    /** Too late: nobody around escapes this one. */
    private void punish(ServerLevel level) {
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, r = 5 + i % 3 * 6;
            level.sendParticles(ModParticles.GREAT_BLAST.get(), boss.getX() + Math.cos(a) * r, middle.y + 1, boss.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
        boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.5F);
        for (LivingEntity foe : boss.foes(level, 40)) {
            foe.invulnerableTime = 0;
            foe.hurt(boss.damageSources().explosion(boss, boss), boss.skill(14));
            foe.igniteForSeconds(5);
        }
    }

    // ---------------------------------------------------------------- B: the bombardment
    private void bombs(ServerLevel level) {
        int stage = stage(), length = BOMB_DELAY + BOMB_PAUSE, at = ticks % length;
        if (at == 1) {
            if (ticks > length * BOMB_WAVES[stage]) {
                cancel();
                return;
            }
            aim(level, stage);
        } else if (at == BOMB_DELAY + 1) {
            boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.6F);
            for (LivingEntity foe : boss.foes(level, 48)) {
                if (Math.abs(foe.getY() - middle.y) > 5 || bombs.stream().noneMatch(b -> Math.hypot(b.x - foe.getX(), b.z - foe.getZ()) < BOMB)) continue;
                foe.invulnerableTime = 0;
                foe.hurt(boss.damageSources().explosion(boss, boss), boss.skill(13));
                foe.igniteForSeconds(4);
            }
            bombs.clear();
            signs.clear(); // they end by themselves
        } else if (at < BOMB_DELAY && at % 12 == 0) boss.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), 4, 0.5F + at / 100F);
    }

    private void aim(ServerLevel level, int stage) {
        List<LivingEntity> foes = boss.foes(level, 48);
        List<Vec3> safe = new ArrayList<>();
        for (LivingEntity foe : foes) if (safe.stream().noneMatch(s -> s.distanceTo(foe.position()) < REACHABLE)) safe.add(near(level, foe.position(), stage));
        while (safe.size() < SAFE_SPOTS[stage]) safe.add(spot(level, random().nextDouble() * 2 * Math.PI));
        bombs.clear();
        int rows = (int) Math.ceil(ARENA / BOMB_STEP) + 1;
        for (int row = -rows; row <= rows; row++) for (int k = -rows; k <= rows; k++) { // like the cells of a honeycomb
            double x = (k + (Math.floorMod(row, 2) == 0 ? 0 : 0.5)) * BOMB_STEP, z = row * BOMB_STEP * 0.866;
            if (Math.hypot(x, z) > ARENA) continue;
            Vec3 at = middle.add(x, 0, z);
            // nobody is safe where they already stand, but every safe place keeps at least two blocks around it
            boolean aimed = foes.stream().anyMatch(foe -> Math.hypot(foe.getX() - at.x, foe.getZ() - at.z) < BOMB);
            if (safe.stream().anyMatch(s -> Math.hypot(s.x - at.x, s.z - at.z) < BOMB + (aimed ? 2 : SAFE_RADIUS[stage]))) continue;
            bombs.add(at);
            signs.add(MagicCircle.place(level, boss, MagicCircle.Kind.BOMB, at, BOMB, BOMB_DELAY, 0));
        }
    }

    /** A few steps from this victim, but never where they already stand. */
    private Vec3 near(ServerLevel level, Vec3 from, int stage) {
        for (int i = 0; i < 40; i++) {
            double a = random().nextDouble() * 2 * Math.PI, r = 2 * BOMB + 0.5 + SAFE_RADIUS[stage] * 0.6 + random().nextDouble() * 1.5;
            Vec3 at = new Vec3(from.x + Math.cos(a) * r, middle.y, from.z + Math.sin(a) * r);
            if (at.distanceTo(middle) < ARENA - 5 && isFloor(level, at.x, at.z)) return at;
        }
        Vec3 way = middle.subtract(from).multiply(1, 0, 1); // out at the rim: towards the middle
        Vec3 step = way.length() < 1 ? new Vec3(1, 0, 0).yRot(random().nextFloat() * Mth.TWO_PI) : way.normalize();
        return new Vec3(from.x, middle.y, from.z).add(step.scale(2 * BOMB + 1 + SAFE_RADIUS[stage] * 0.6));
    }

    // ---------------------------------------------------------------- C: the floor falls away
    private void floor(ServerLevel level) {
        int stage = stage();
        signs.removeIf(MagicCircle::isRemoved);
        if (ticks % TILE_EVERY[stage] != 1) return;
        if (ticks > TILE_EVERY[stage] * TILE_WAVES[stage]) {
            if (signs.isEmpty() || ticks > 1200) cancel();
            return;
        }
        List<Vec3> whole = new ArrayList<>();
        int all = 0, rows = (int) (ARENA / TILE);
        for (int x = -rows; x <= rows; x++) for (int z = -rows; z <= rows; z++) {
            Vec3 at = middle.add(x * TILE, 0, z * TILE);
            if (Math.hypot(x * TILE, z * TILE) > ARENA) continue;
            all++;
            if (signs.stream().noneMatch(s -> s.position().distanceTo(at) < 1)) whole.add(at);
        }
        for (int i = 0; i < TILES[stage] && signs.size() < all * 0.45; i++) {
            // the first one always breaks under somebody's feet
            List<LivingEntity> foes = boss.foes(level, 48);
            Vec3 aim = i == 0 && !foes.isEmpty() ? foes.get(random().nextInt(foes.size())).position() : null;
            Vec3 at = aim == null ? whole.get(random().nextInt(whole.size())) : whole.stream().min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(aim))).orElseThrow();
            whole.remove(at);
            signs.add(MagicCircle.place(level, boss, MagicCircle.Kind.TILE, at, TILE / 2.0, TILE_WARNING, boss.skill(3)).lasting(TILE_WARNING + TILE_LASTS[stage]));
        }
        boss.playSound(SoundEvents.DEEPSLATE_TILES_HIT, 5, 0.5F);
    }

}