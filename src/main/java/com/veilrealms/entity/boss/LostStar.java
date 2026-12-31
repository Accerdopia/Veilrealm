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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A ball in the game around Void's black hole. {@link StarfallTrial} moves it. Never saved. */
public class LostStar extends Entity {
    private static final EntityDataAccessor<Boolean> HOT = SynchedEntityData.defineId(LostStar.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<org.joml.Vector3f> HOLE = SynchedEntityData.defineId(LostStar.class, EntityDataSerializers.VECTOR3);
    private static final double STRIKE = 1.0, RUNNING = 1.25;

    @Nullable
    private StarfallTrial trial;
    Vec3 speed = Vec3.ZERO;
    private int heat, rest;
    /** Only a star that a player has sent on its way counts. */
    boolean struck;

    public LostStar(EntityType<? extends LostStar> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    static LostStar create(ServerLevel level, StarfallTrial trial, Vec3 at) {
        LostStar star = new LostStar(ModEntities.LOST_STAR.get(), level);
        star.trial = trial;
        star.setPos(at.x, at.y, at.z);
        star.entityData.set(HOLE, trial.hole().toVector3f());
        level.addFreshEntity(star);
        return star;
    }

    /** Thrown by Void: it hurts whom it hits, until somebody strikes it. */
    public boolean isHot() {
        return entityData.get(HOT);
    }

    /** Where it has to go. */
    public Vec3 hole() {
        return new Vec3(entityData.get(HOLE));
    }

    void aimAt(Vec3 hole) {
        entityData.set(HOLE, hole.toVector3f());
    }

    void heat(int ticks) {
        heat = ticks;
        entityData.set(HOT, true);
    }

    void cool() {
        heat = 0;
        entityData.set(HOT, false);
    }

    void ring() {
        playSound(SoundEvents.AMETHYST_BLOCK_HIT, 2, 0.7F + random.nextFloat() * 0.3F);
    }

    /** Flies the way the striker looks, or on in the direction of the arrow. */
    public boolean strike(LivingEntity who, @Nullable Entity with) {
        if (rest > 0 || trial == null || !trial.isPlaying()) return false;
        Vec3 way = (with instanceof Projectile ? with.getDeltaMovement() : who.getLookAngle()).multiply(1, 0, 1);
        if (way.length() < 0.05) return false;
        rest = 5;
        struck = true;
        cool();
        speed = way.normalize().scale(who.isSprinting() ? RUNNING : STRIKE);
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + 0.6, getZ(), 16, 0.3, 0.3, 0.3, 0.4);
            level.sendParticles(ModParticles.HOLY.get(), getX(), getY() + 0.6, getZ(), 8, 0.2, 0.2, 0.2, 0.08);
        }
        playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 2.5F, 1.2F);
        playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.5F, 1.3F);
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(ModParticles.HOLY.get(), getX() + random.nextGaussian() * 0.25, getY() + 0.6 + random.nextGaussian() * 0.25, getZ() + random.nextGaussian() * 0.25, 0, 0.01, 0);
            return;
        }
        if (trial == null || !trial.boss.isAlive() || !trial.stars().contains(this)) {
            discard();
            return;
        }
        if (rest > 0) rest--;
        if (heat > 0 && --heat == 0) cool();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSpectator() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide) strike(player, null);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && source.getEntity() instanceof Player who) strike(who, source.getDirectEntity());
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HOT, false).define(HOLE, new org.joml.Vector3f());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}