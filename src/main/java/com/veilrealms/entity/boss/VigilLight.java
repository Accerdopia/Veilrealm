package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The fire in the middle, a candle, or the flame that somebody carries. {@link VigilTrial} decides about all of them. Never saved. */
public class VigilLight extends Entity {
    public enum Kind { HEARTH, CANDLE, FLAME }

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(VigilLight.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> LIT = SynchedEntityData.defineId(VigilLight.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DARK = SynchedEntityData.defineId(VigilLight.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> LIFE = SynchedEntityData.defineId(VigilLight.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> CARRIER = SynchedEntityData.defineId(VigilLight.class, EntityDataSerializers.INT);

    @Nullable
    private VigilTrial trial;

    public VigilLight(EntityType<? extends VigilLight> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Has to be known to the game before it joins the world, or it would vanish at once: the game adds it. */
    static VigilLight create(ServerLevel level, VigilTrial trial, Kind kind, Vec3 at) {
        VigilLight light = new VigilLight(ModEntities.VIGIL_LIGHT.get(), level);
        light.trial = trial;
        light.entityData.set(KIND, (byte) kind.ordinal());
        light.entityData.set(LIT, kind == Kind.FLAME);
        light.setGlowingTag(kind == Kind.CANDLE); // a dead candle has to be found in the dark
        light.setPos(at.x, at.y, at.z);
        return light;
    }

    public Kind kind() {
        return Kind.values()[entityData.get(KIND)];
    }

    public boolean isLit() {
        return entityData.get(LIT);
    }

    void light(boolean on) {
        entityData.set(LIT, on);
        setGlowingTag(!on);
    }

    /** All lights flicker right now. Only the one in the middle knows. */
    public boolean isDark() {
        return entityData.get(DARK);
    }

    void darken(boolean dark) {
        entityData.set(DARK, dark);
    }

    /** What is left of a carried flame, from 1 to 0. */
    public float life() {
        return entityData.get(LIFE);
    }

    void burn(float left) {
        entityData.set(LIFE, left);
    }

    @Nullable
    public Entity carrier() {
        return level().getEntity(entityData.get(CARRIER));
    }

    void follow(Entity who) {
        entityData.set(CARRIER, who.getId());
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (trial == null || !trial.boss.isAlive() || !trial.owns(this))) discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0).define(LIT, false).define(DARK, false).define(LIFE, 1F).define(CARRIER, -1);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
