package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** Slow stone giant: a huge telegraphed slam up close, heavy shards at range. */
public class CragColossus extends RealmBoss {
    private static final double SLAM_RADIUS = 7.5;

    public CragColossus(EntityType<? extends CragColossus> type, Level level) {
        super(type, level, 100);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 600).add(Attributes.MOVEMENT_SPEED, 0.21)
                .add(Attributes.ATTACK_DAMAGE, 15).add(Attributes.ATTACK_KNOCKBACK, 1.5).add(Attributes.ARMOR, 14)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.6);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (distance < 5.5 && ready(0, 170 - phase() * 30)) {
            startWindup(28);
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 1.6F, 0.7F);
        } else if (distance > 6 && hasLineOfSight(target) && ready(1, 110 - phase() * 20)) {
            volley(level, target, phase(), 14, 9.0F, 0.9F);
            playSound(SoundEvents.IRON_GOLEM_ATTACK, 2.0F, 0.5F);
        }
    }

    @Override
    protected void telegraph(ServerLevel level) {
        ring(level, ModParticles.SMOKE.get(), SLAM_RADIUS);
    }

    @Override
    protected void release(ServerLevel level) {
        shockwave(level, SLAM_RADIUS, 14.0F);
    }
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.STONE_BREAK;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }
}