package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A wall of running signs. Phantom ghosts come out of it until somebody breaks it. Never saved. */
public class PhantomMatrix extends Mob {
    private static final double HEALTH = 45;
    @Nullable
    private Magician owner;

    public PhantomMatrix(EntityType<? extends PhantomMatrix> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Nullable
    static PhantomMatrix place(ServerLevel level, Magician owner, Vec3 at) {
        PhantomMatrix matrix = ModEntities.PHANTOM_MATRIX.get().create(level);
        if (matrix == null) return null;
        matrix.owner = owner;
        matrix.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH * owner.healthFactor());
        matrix.setHealth(matrix.getMaxHealth());
        float yaw = (float) Math.toDegrees(Math.atan2(-(owner.getX() - at.x), owner.getZ() - at.z));
        matrix.moveTo(at.x, at.y, at.z, yaw, 0);
        matrix.setYBodyRot(yaw);
        matrix.setYHeadRot(yaw);
        level.addFreshEntity(matrix);
        level.sendParticles(ModParticles.DUSK.get(), at.x, at.y + 1.6, at.z, 80, 1, 1.4, 1, 0.1);
        matrix.playSound(SoundEvents.BEACON_ACTIVATE, 2, 0.6F);
        return matrix;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (owner == null || !owner.isAlive())) discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() instanceof Player) && super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) level.sendParticles(ModParticles.SHADE.get(), getX(), getY() + 1.6, getZ(), 120, 0.9, 1.3, 0.9, 0.6);
        playSound(SoundEvents.GLASS_BREAK, 3, 0.5F);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.AMETHYST_CLUSTER_BREAK;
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
