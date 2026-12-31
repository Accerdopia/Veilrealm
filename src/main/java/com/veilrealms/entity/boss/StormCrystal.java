package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** An amethyst on one of the Dragoon's pillars. It heals the dragon until somebody breaks it, and breaking it hurts the dragon. */
public class StormCrystal extends Mob {
    static final double REACH = 64;
    private static final float BACKLASH = 12;

    public StormCrystal(EntityType<? extends StormCrystal> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ModParticles.VOLT.get(), getX(), getY() + 1, getZ(), 60, 1, 1, 1, 0.6);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 4, 1);
        for (Dragoon dragon : level.getEntitiesOfClass(Dragoon.class, new AABB(blockPosition()).inflate(REACH))) {
            dragon.invulnerableTime = 0;
            dragon.hurt(damageSources().magic(), BACKLASH);
        }
        discard();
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

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.AMETHYST_CLUSTER_BREAK;
    }
}
