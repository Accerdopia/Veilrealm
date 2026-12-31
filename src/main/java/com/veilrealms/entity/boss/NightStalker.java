package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A shadow of Pandea that only moves while nobody looks at it. {@link VigilTrial} moves it. Never saved. */
public class NightStalker extends Monster {
    private static final EntityDataAccessor<Boolean> FROZEN = SynchedEntityData.defineId(NightStalker.class, EntityDataSerializers.BOOLEAN);
    @Nullable
    private VigilTrial trial;

    public NightStalker(EntityType<? extends NightStalker> type, Level level) {
        super(type, level);
        xpReward = 0;
        noPhysics = true;
        setNoGravity(true);
        setNoAi(true);
    }

    static NightStalker create(ServerLevel level, VigilTrial trial) {
        NightStalker stalker = new NightStalker(ModEntities.NIGHT_STALKER.get(), level);
        stalker.trial = trial;
        return stalker;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20);
    }

    /** Somebody is looking at it. */
    public boolean isFrozen() {
        return entityData.get(FROZEN);
    }

    void freeze(boolean still) {
        entityData.set(FROZEN, still);
    }

    void go(Vec3 at, Vec3 look) {
        setPos(at.x, at.y, at.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FROZEN, false);
    }

    @Override
    protected void registerGoals() {}

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (trial == null || !trial.boss.isAlive() || !trial.stalkers().contains(this))) discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (!level().isClientSide && trial != null && source.getEntity() instanceof LivingEntity who && who != trial.boss) trial.strike(this);
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {}

    @Override
    protected void pushEntities() {}

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}
