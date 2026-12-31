package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEffects;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Chains of Exile. At two thirds and at one third of her health Jenivia tries to break out of her prison, and the
 * players hold her back with their own hands: pull while the chains are green, brace (sneak) when they turn red and
 * she heaves. All chains wound in: she lies on the ground, chained, and takes double damage. Too slow: she erupts.
 */
public final class ExileTrial {
    private enum Stage { NONE, PULL, FALL, PINNED, BREAK, LAND }

    public static final int TIME = 1000, PINNED = LordTrial.EXPOSED;
    public static final float PINNED_DAMAGE = 2;
    /** The first wave of young, and the time from one to the next. */
    private static final int YOUNG = 110, WAVES = 340;
    private static final int START = 50, FALL = 14, BREAK = 26, SHOUT = 8;
    /** From one heave to the next, and how long the chains are red before it. The second time she is wilder. */
    private static final int[] BEAT = {44, 34}, WARNING = {15, 12};
    private static final double HOOKS = 13, HIGH = 13, LOW = 5, SEAL = 12, BESIDE = 10, ORBIT = 8, EDGE = 25.5, SAFE = 20;
    private static final int GREEN = 0x4CFF6A, RED = 0xFF2A1E, GOLD = 0xFFC030;

    private final Jenivia boss;
    private final List<ExileChain> chains = new ArrayList<>();
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("message.veilrealms.exile.title"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    @Nullable
    private MagicCircle seal;
    private Stage stage = Stage.NONE;
    private Vec3 middle = Vec3.ZERO, from = Vec3.ZERO, floor = Vec3.ZERO, landing = Vec3.ZERO;
    private int ticks, sinceHeave, alone;
    /** With the lava pool there is a platform around it, and a sea of lava around that. */
    private boolean prison;

    ExileTrial(Jenivia boss) {
        this.boss = boss;
    }

    public List<ExileChain> chains() {
        return chains;
    }

    public boolean isActive() {
        return stage != Stage.NONE;
    }

    public boolean isPulling() {
        return stage == Stage.PULL;
    }

    public boolean isPinned() {
        return stage == Stage.PINNED;
    }

    /** Nothing but the chains can reach her while she fights them. */
    boolean isUntouchable() {
        return isActive() && !isPinned();
    }

    // ---------------------------------------------------------------- start and end
    public void begin(ServerLevel level) {
        cancel();
        findMiddle(level);
        stage = Stage.PULL;
        ticks = alone = 0;
        sinceHeave = 100;
        int count = boss.party() < 3 ? 3 : boss.party() < 5 ? 4 : 5;
        Vec3 side = floor.subtract(middle).multiply(1, 0, 1);
        double first = side.length() < 1 ? 0 : Math.atan2(side.z, side.x);
        for (int i = 0; i < count; i++) {
            double a = first + (i + 0.5) * 2 * Math.PI / count; // the altar stays between two of them
            Vec3 at = Jenivia.ground(level, middle.x + Math.cos(a) * HOOKS, middle.y, middle.z + Math.sin(a) * HOOKS);
            chains.add(ExileChain.place(level, boss, at));
            level.sendParticles(ModParticles.MAGMA.get(), at.x, at.y + 0.5, at.z, 30, 0.5, 0.5, 0.5, 0);
        }
        seal = MagicCircle.place(level, boss, MagicCircle.Kind.SEAL, middle.add(0, 0.06, 0), SEAL, 0, 0).lasting(TIME + PINNED + 100).tint(GOLD);
        boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.5F);
        boss.playSound(SoundEvents.WARDEN_ROAR, 5, 0.6F);
        for (LivingEntity foe : boss.foes(level, 48)) { // nobody could see the signs through flames
            foe.clearFire();
            foe.removeEffect(ModEffects.ENDLESS_BLINDNESS);
            foe.removeEffect(ModEffects.HELLFIRE_STUN);
        }
        tell(level, Component.translatable("message.veilrealms.exile.begin").withStyle(ChatFormatting.GOLD));
    }

    /** Takes everything away that belongs to it. */
    public void cancel() {
        List.copyOf(chains).forEach(ExileChain::discard);
        chains.clear();
        if (seal != null) seal.discard();
        seal = null;
        bar.removeAllPlayers();
        stage = Stage.NONE;
    }

    /** The lava pool she rose from; without one, the place where the fight is. */
    private void findMiddle(ServerLevel level) {
        BlockPos home = boss.home() != null ? boss.home() : BlockPos.containing(Jenivia.ground(level, boss.getX(), boss.getY(), boss.getZ()));
        floor = Vec3.atBottomCenterOf(home);
        double x = 0, z = 0;
        int lava = 0;
        for (BlockPos p : BlockPos.betweenClosed(home.offset(-15, -1, -15), home.offset(15, -1, 15))) {
            if (!level.getFluidState(p).is(FluidTags.LAVA)) continue;
            x += p.getX() + 0.5;
            z += p.getZ() + 0.5;
            lava++;
        }
        prison = lava >= 20;
        middle = lava < 20 ? floor : new Vec3(x / lava, home.getY(), z / lava);
    }

    private void tell(ServerLevel level, Component text) {
        for (ServerPlayer player : level.players()) if (player.distanceTo(boss) < 48) player.displayClientMessage(text, true);
    }

    /** Somebody was bitten. Whoever holds a chain loses a piece of it. */
    void disturb(LivingEntity victim) {
        if (isPulling()) for (ExileChain chain : chains) chain.disturb(victim);
    }

    // ---------------------------------------------------------------- every tick
    /** True while it keeps her from doing anything else. */
    boolean tick(ServerLevel level, @Nullable LivingEntity target) {
        if (stage == Stage.NONE) return false;
        alone = target == null && boss.foes(level, 48).isEmpty() ? alone + 1 : 0;
        if (alone > 60 && stage == Stage.PULL) { // nobody left who could hold her
            cancel();
            return false;
        }
        ticks++;
        switch (stage) {
            case PULL -> pull(level);
            case FALL -> glide(level, FALL, Stage.PINNED);
            case PINNED -> pinned(level);
            case BREAK -> breaking(level);
            case LAND -> glide(level, 24, Stage.NONE);
            default -> {}
        }
        return isActive();
    }

    private void next(Stage to) {
        stage = to;
        ticks = 0;
        from = boss.position();
    }

    private void pull(ServerLevel level) {
        int wild = boss.phase() >= 3 ? 1 : 0, at = (ticks - START) % BEAT[wild];
        boolean started = ticks > START, heave = started && at == 0, red = started && at >= BEAT[wild] - WARNING[wild] || heave;
        ExileChain.Signal signal = !started ? ExileChain.Signal.NONE : red ? ExileChain.Signal.BRACE : ExileChain.Signal.PULL;
        int locked = 0;
        boolean another = false;
        for (ExileChain chain : chains) {
            if (!chain.isLocked()) chain.show(signal);
            if (chain.work(level, middle, heave)) {
                another = true;
                Vec3 side = chain.won.subtract(middle).multiply(1, 0, 1).normalize();
                landing = Jenivia.ground(level, middle.x + side.x * BESIDE, middle.y, middle.z + side.z * BESIDE);
            }
            if (chain.isLocked()) locked++;
        }
        if (prison && ticks % 20 == 0) for (LivingEntity foe : boss.foes(level, 60)) throwBack(level, foe);
        if (seal != null) seal.tint(!started ? GOLD : red ? RED : GREEN);
        if (another) boss.playSound(SoundEvents.ENDER_DRAGON_HURT, 5, 0.5F);
        if (started && at == BEAT[wild] - WARNING[wild]) boss.playSound(SoundEvents.NOTE_BLOCK_BELL.value(), 5, 0.5F); // the sign can be heard, too
        sinceHeave = heave ? 0 : sinceHeave + 1;
        if (heave) shake(level);
        if (ticks >= YOUNG && (ticks - YOUNG) % WAVES == 0) boss.throwEggs(level, 2 + boss.party());

        // every chain that is wound in brings her closer to the ground
        double high = HIGH - (HIGH - LOW) * locked / chains.size() + (sinceHeave < SHOUT ? 2.5 : 0);
        double round = ticks * 0.016; // once around the lava falls in twenty seconds
        hold(middle.add(Math.cos(round) * ORBIT, high + Math.sin(ticks * 0.23) * 0.5, Math.sin(round) * ORBIT), 0.14);
        boss.turn(0.02);

        if (ticks % 10 == 1) {
            bar.setProgress(Math.max(0, 1 - ticks / (float) TIME));
            for (ServerPlayer player : level.players()) if (player.distanceTo(boss) < 48) bar.addPlayer(player);
            else bar.removePlayer(player);
            if (started) tell(level, Component.translatable("message.veilrealms.exile.left", locked, chains.size(), Math.max(0, TIME - ticks) / 20).withStyle(TIME - ticks < 200 ? ChatFormatting.RED : ChatFormatting.GOLD));
        }
        if (locked == chains.size()) {
            next(Stage.FALL);
            floor = landing; // within reach of the one who did it
            bar.removeAllPlayers();
            boss.playSound(SoundEvents.ENDER_DRAGON_DEATH, 3, 1.4F);
        } else if (ticks >= TIME) {
            next(Stage.BREAK);
            for (ExileChain chain : chains) {
                chain.drop();
                level.sendParticles(ModParticles.BLAST.get(), chain.getX(), chain.getY() + 1, chain.getZ(), 4, 0.5, 0.5, 0.5, 0);
            }
            boss.playSound(SoundEvents.CHAIN_BREAK, 6, 0.4F);
            boss.playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.5F);
            tell(level, Component.translatable("message.veilrealms.exile.failed").withStyle(ChatFormatting.RED));
        }
    }

    /** Nobody could win the chains from the islands in the lava: the lava itself spits them out. The bridge is as high as the platform and does not count. */
    private void throwBack(ServerLevel level, LivingEntity foe) {
        Vec3 way = foe.position().subtract(middle).multiply(1, 0, 1);
        double high = foe.getY() - middle.y;
        if (way.length() < EDGE || !(high < -1.5 || foe.onGround() && Math.abs(high) > 0.1)) return;
        Vec3 at = Jenivia.ground(level, middle.x + way.x / way.length() * SAFE, middle.y, middle.z + way.z / way.length() * SAFE);
        level.sendParticles(ModParticles.MAGMA.get(), foe.getX(), foe.getY() + 0.5, foe.getZ(), 40, 0.6, 0.6, 0.6, 0);
        foe.teleportTo(at.x, at.y, at.z);
        foe.fallDistance = 0;
        foe.clearFire();
        level.sendParticles(ModParticles.MAGMA.get(), at.x, at.y + 0.3, at.z, 40, 0.6, 0.3, 0.6, 0);
        level.sendParticles(ModParticles.SMOKE.get(), at.x, at.y + 0.3, at.z, 12, 0.5, 0.2, 0.5, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BUCKET_EMPTY_LAVA, boss.getSoundSource(), 3, 0.6F);
    }

    private void hold(Vec3 goal, double speed) {
        boss.setNoGravity(true);
        boss.setDeltaMovement(goal.subtract(boss.position()).scale(speed));
        boss.hasImpulse = true;
    }

    /** The whole prison trembles: lava leaps up all around, ice comes down from the frozen realm above. */
    private void shake(ServerLevel level) {
        RandomSource random = boss.getRandom();
        boss.playSound(SoundEvents.ENDER_DRAGON_FLAP, 5, 0.5F);
        boss.playSound(SoundEvents.WITHER_BREAK_BLOCK, 2, 0.5F);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            level.sendParticles(ModParticles.MAGMA.get(), middle.x + Math.cos(a) * 5, middle.y + 0.3, middle.z + Math.sin(a) * 5, 5, 0.4, 0.2, 0.4, 0);
            for (int k = 0; k < 2; k++) level.sendParticles(ModParticles.EMBER.get(), middle.x + Math.cos(a + k * 0.26) * 6, middle.y + 0.2, middle.z + Math.sin(a + k * 0.26) * 6, 0, Math.cos(a + k * 0.26), 0.05, Math.sin(a + k * 0.26), 0.5);
        }
        BlockParticleOption ice = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
        for (int i = 0; i < 14; i++) level.sendParticles(ice, middle.x + random.nextGaussian() * 11, middle.y + 14 + random.nextInt(5), middle.z + random.nextGaussian() * 11, 10, 0.6, 0.3, 0.6, 0.05);
    }

    /** Down to the floor in front of the pool: thrown by the chains, or on her own wings when she has won. */
    private void glide(ServerLevel level, int time, Stage then) {
        double t = Math.min(1, ticks / (double) time);
        Vec3 at = from.lerp(floor, t);
        boss.setDeltaMovement(Vec3.ZERO);
        boss.setPos(at.x, from.y + (floor.y - from.y) * t * t, at.z);
        if (ticks < time) return;
        boss.setNoGravity(false);
        if (then == Stage.NONE) {
            cancel();
            return;
        }
        next(then);
        boss.throwEggs(level, 2 + boss.party()); // to protect her
        level.sendParticles(ModParticles.GREAT_BLAST.get(), floor.x, floor.y + 0.5, floor.z, 5, 3, 0.3, 3, 0);
        level.sendParticles(ModParticles.SMOKE.get(), floor.x, floor.y + 0.3, floor.z, 60, 4, 0.2, 4, 0.03);
        level.sendParticles(ModParticles.GOLD.get(), floor.x, floor.y + 2, floor.z, 150, 3, 2, 3, 1);
        boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.4F);
        boss.playSound(SoundEvents.ANVIL_LAND, 5, 0.4F);
        if (seal != null) seal.tint(GOLD);
    }

    private void pinned(ServerLevel level) {
        boss.setDeltaMovement(0, Math.min(0, boss.getDeltaMovement().y), 0);
        if (ticks % 4 == 0) level.sendParticles(ModParticles.GOLD.get(), boss.getX(), boss.getY() + 2, boss.getZ(), 6, 2, 1.5, 2, 0.2);
        if (ticks % 10 == 1) tell(level, Component.translatable("message.veilrealms.exile.pinned", LordTrial.seconds(PINNED - ticks)).withStyle(ChatFormatting.GREEN));
        if (ticks % 40 == 20) boss.playSound(SoundEvents.CHAIN_HIT, 4, 0.5F);
        if (ticks < PINNED) return;
        for (ExileChain chain : chains) level.sendParticles(ModParticles.BLAST.get(), chain.getX(), chain.getY() + 1, chain.getZ(), 3, 0.5, 0.5, 0.5, 0);
        boss.playSound(SoundEvents.CHAIN_BREAK, 6, 0.5F);
        boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 5, 0.8F);
        cancel();
    }

    /** Too late. She gathers all the fire there is, and nobody around escapes it. */
    private void breaking(ServerLevel level) {
        hold(middle.add(0, HIGH, 0), 0.2);
        level.sendParticles(ModParticles.EMBER.get(), boss.getX(), boss.getY() + 2, boss.getZ(), 40, 3, 3, 3, 0.02);
        if (ticks < BREAK) return;
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, r = 6 + i % 3 * 6;
            level.sendParticles(ModParticles.GREAT_BLAST.get(), middle.x + Math.cos(a) * r, middle.y + 1, middle.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
        level.sendParticles(ModParticles.EMBER.get(), middle.x, middle.y + 1, middle.z, 500, 10, 1, 10, 0.3);
        boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 6, 0.4F);
        for (LivingEntity foe : boss.foes(level, 44)) {
            foe.invulnerableTime = 0;
            foe.hurt(ModDamage.of(level, ModDamage.HELLFIRE, boss), boss.skill(13));
            foe.igniteForSeconds(5);
        }
        boss.heal(boss.getMaxHealth() * 0.1F);
        List.copyOf(chains).forEach(ExileChain::discard);
        chains.clear();
        next(Stage.LAND);
    }

    /** For somebody who has left. */
    void forget(ServerPlayer player) {
        bar.removePlayer(player);
    }
}