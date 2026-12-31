package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One of the three holy places in his arena. Only the Dark Angel and his servants can hurt it, and only while it is their turn. Never saved. */
public class Sanctuary extends Mob {
    public enum State { WAITING, ATTACKED, SAVED, BROKEN }

    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Sanctuary.class, EntityDataSerializers.BYTE);
    private final ServerBossEvent bar;
    @Nullable
    private DarkAngel owner;

    public Sanctuary(EntityType<? extends Sanctuary> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
        bar = new ServerBossEvent(type.getDescription(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
        bar.setVisible(false);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Nullable
    static Sanctuary place(ServerLevel level, DarkAngel owner, Vec3 at) {
        Sanctuary shrine = ModEntities.SANCTUARY.get().create(level);
        if (shrine == null) return null;
        shrine.owner = owner;
        shrine.moveTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(shrine);
        return shrine;
    }

    public State state() {
        return State.values()[entityData.get(STATE)];
    }

    void become(State next) {
        entityData.set(STATE, (byte) next.ordinal());
        if (next == State.ATTACKED) setHealth(getMaxHealth());
        bar.setVisible(next == State.ATTACKED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte) 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (owner == null || !owner.isAlive()) discard();
        bar.setProgress(getHealth() / getMaxHealth());
    }

    /** No pause between two blows: ten servants do ten times the harm of one. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (!(level() instanceof ServerLevel level) || state() != State.ATTACKED || !(source.getEntity() instanceof FallenOne || source.getEntity() instanceof DarkAngel)) return false;
        setHealth(Math.max(1, getHealth() - amount));
        level.broadcastDamageEvent(this, source);
        level.sendParticles(ModParticles.HOLY.get(), getX(), getY() + 1.2, getZ(), 8, 0.5, 0.8, 0.5, 0.1);
        playSound(SoundEvents.AMETHYST_BLOCK_HIT, 2, 0.6F);
        if (getHealth() <= 1) become(State.BROKEN);
        return true;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }
}