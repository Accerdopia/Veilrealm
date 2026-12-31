package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One of the three machines that feed the shield of Ghastanious. A click or a blow from a player starts it. Never saved. */
public class PowerDevice extends Entity {
    private static final EntityDataAccessor<Boolean> RUNNING = SynchedEntityData.defineId(PowerDevice.class, EntityDataSerializers.BOOLEAN);
    @Nullable
    private Ghastanious owner;

    public PowerDevice(EntityType<? extends PowerDevice> type, Level level) {
        super(type, level);
    }

    static PowerDevice place(ServerLevel level, Ghastanious owner, Vec3 at) {
        PowerDevice device = new PowerDevice(ModEntities.POWER_DEVICE.get(), level);
        device.owner = owner;
        device.setPos(at.x, at.y, at.z);
        level.addFreshEntity(device);
        return device;
    }

    public boolean isRunning() {
        return entityData.get(RUNNING);
    }

    public void start() {
        if (isRunning() || !(level() instanceof ServerLevel level)) return;
        entityData.set(RUNNING, true);
        level.sendParticles(ModParticles.SPORE.get(), getX(), getY() + 1, getZ(), 30, 0.6, 0.8, 0.6, 0.1);
        playSound(SoundEvents.BEACON_ACTIVATE, 3, 1.3F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (owner == null || !owner.isAlive())) discard();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSpectator()) return InteractionResult.PASS;
        start();
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player) start();
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RUNNING, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}