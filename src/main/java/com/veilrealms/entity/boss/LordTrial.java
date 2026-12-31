package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModDamage;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** A game that a lord plays with the players in the middle of the fight. Won: the lord is helpless for a while. Lost: everybody is hurt, and the lord heals. */
abstract class LordTrial<B extends RealmBoss> {
    private enum State { NONE, PLAY, EXPOSED }

    /** Three and a half seconds, for every lord. */
    public static final int EXPOSED = 70;
    public static final float EXPOSED_DAMAGE = 2, HEAL = 0.1F;
    protected static final double RANGE = 48;

    protected final B boss;
    private final String name;
    private final ServerBossEvent bar;
    private State state = State.NONE;
    protected Vec3 middle = Vec3.ZERO;
    protected int ticks;
    private int alone;

    LordTrial(B boss, String name, BossEvent.BossBarColor color) {
        this.boss = boss;
        this.name = name;
        this.bar = new ServerBossEvent(text("title"), color, BossEvent.BossBarOverlay.PROGRESS);
    }

    /** In halves: 3.5, 3.0, 2.5. */
    static String seconds(int ticks) {
        return String.valueOf(Math.ceil(ticks / 10.0) / 2);
    }

    /** Puts everything in place. */
    protected abstract void start(ServerLevel level);

    /** Every tick, until it calls {@link #win} or {@link #lose}. */
    protected abstract void play(ServerLevel level);

    /** Takes everything away that belongs to it. */
    protected abstract void clean();

    public final boolean isActive() {
        return state != State.NONE;
    }

    public final boolean isPlaying() {
        return state == State.PLAY;
    }

    public final boolean isExposed() {
        return state == State.EXPOSED;
    }

    public final void begin(ServerLevel level) {
        cancel();
        BlockPos home = boss.home();
        middle = home != null ? Vec3.atBottomCenterOf(home) : RealmBoss.ground(level, boss.getX(), boss.getY(), boss.getZ());
        state = State.PLAY;
        ticks = alone = 0;
        boss.getNavigation().stop();
        start(level);
        tell(level, text("begin").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    public final void cancel() {
        clean();
        bar.removeAllPlayers();
        if (state != State.NONE) free();
        state = State.NONE;
    }

    /** For somebody who has left. */
    final void forget(ServerPlayer player) {
        bar.removePlayer(player);
    }

    private void free() {
        boss.setNoGravity(false);
        boss.setInvisible(false);
    }

    /** True while it keeps the boss from doing anything else. */
    final boolean tick(ServerLevel level, @Nullable LivingEntity target) {
        if (state == State.NONE) return false;
        alone = target == null && boss.foes(level, RANGE).isEmpty() ? alone + 1 : 0;
        if (alone > 60) {
            cancel();
            return false;
        }
        ticks++;
        if (state == State.PLAY) {
            play(level);
        } else {
            boss.setDeltaMovement(0, Math.min(0, boss.getDeltaMovement().y), 0);
            if (ticks % 4 == 0) level.sendParticles(ModParticles.GOLD.get(), boss.getX(), boss.getY() + 1.2, boss.getZ(), 5, 0.6, 0.9, 0.6, 0.2);
            if (ticks % 10 == 1) tell(level, text("exposed", seconds(EXPOSED - ticks)).withStyle(ChatFormatting.GREEN));
            if (ticks >= EXPOSED) cancel();
        }
        return isActive();
    }

    protected final void win(ServerLevel level, Vec3 at) {
        clean();
        bar.removeAllPlayers();
        free();
        boss.teleportTo(at.x, at.y, at.z);
        state = State.EXPOSED;
        ticks = 0;
        level.sendParticles(ModParticles.GREAT_BLAST.get(), at.x, at.y + 1, at.z, 1, 0, 0, 0, 0);
        level.sendParticles(ModParticles.GOLD.get(), at.x, at.y + 1.4, at.z, 120, 1.5, 1.5, 1.5, 1);
        boss.playSound(SoundEvents.TOTEM_USE, 2, 0.6F);
        boss.playSound(SoundEvents.WITHER_HURT, 3, 0.5F);
    }

    protected final void lose(ServerLevel level) {
        for (int i = 0; i < 18; i++) {
            double a = i * Math.PI / 9, r = 5 + i % 3 * 6;
            level.sendParticles(ModParticles.GREAT_BLAST.get(), middle.x + Math.cos(a) * r, middle.y + 1, middle.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
        boss.playSound(SoundEvents.GENERIC_EXPLODE.value(), 5, 0.4F);
        boss.playSound(SoundEvents.WARDEN_SONIC_BOOM, 4, 0.5F);
        for (LivingEntity foe : boss.foes(level, 44)) {
            foe.invulnerableTime = 0;
            foe.hurt(ModDamage.of(level, ModDamage.SHADOW, boss), boss.skill(13));
        }
        boss.heal(boss.getMaxHealth() * HEAL);
        tell(level, text("failed").withStyle(ChatFormatting.RED));
        Vec3 at = RealmBoss.ground(level, middle.x + 3, middle.y, middle.z);
        cancel();
        boss.teleportTo(at.x, at.y, at.z);
    }

    /** Out of reach, above the middle. */
    protected final void hover(double high) {
        boss.setNoGravity(true);
        boss.setDeltaMovement(Vec3.ZERO);
        boss.setPos(middle.x, middle.y + high, middle.z);
    }

    protected final void show(ServerLevel level, float left) {
        bar.setProgress(Math.max(0, Math.min(1, left)));
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceTo(middle) < RANGE) bar.addPlayer(player);
            else bar.removePlayer(player);
        }
    }

    protected final net.minecraft.network.chat.MutableComponent text(String key, Object... values) {
        return Component.translatable("message.veilrealms." + name + "." + key, values);
    }

    protected final void tell(ServerLevel level, Component text) {
        for (ServerPlayer player : level.players()) if (player.position().distanceTo(middle) < RANGE) player.displayClientMessage(text, true);
    }
}