package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Giant wolf: pounces across the arena and lands with a shockwave, and howls for shades and speed. */
public class MoonfangAlpha extends RealmBoss {
    private int pounceTicks;

    public MoonfangAlpha(EntityType<? extends MoonfangAlpha> type, Level level) {
        super(type, level, 80);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 450).add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (pounceTicks > 0) {
            pounceTicks++;
            if (onGround() && pounceTicks > 6) {
                pounceTicks = 0;
                shockwave(level, 3.5, 7.0F);
            } else if (pounceTicks > 60) {
                pounceTicks = 0;
            }
        } else if (distance > 4 && distance < 15 && onGround() && ready(0, 100 - phase() * 20)) {
            Vec3 leap = target.position().subtract(position()).multiply(0.16, 0, 0.16);
            setDeltaMovement(leap.x, 0.55, leap.z);
            pounceTicks = 1;
            playSound(SoundEvents.WOLF_GROWL, 2.0F, 0.6F);
        } else if (ready(1, 420 - phase() * 60)) {
            startWindup(30);
            playSound(SoundEvents.WOLF_HOWL, 3.0F, 0.7F);
        }
    }

    @Override
    protected void telegraph(ServerLevel level) {
        ring(level, ModParticles.HOLY.get(), 2.5);
    }

    @Override
    protected void release(ServerLevel level) {
        summon(level, ModEntities.SHADE.get(), 1 + phase());
        addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 1));
    }
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WOLF_GROWL;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOLF_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F;
    }
}