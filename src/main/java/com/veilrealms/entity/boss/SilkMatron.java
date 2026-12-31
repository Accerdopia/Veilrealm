package com.veilrealms.entity.boss;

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
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;

/** Spider queen: webs her prey in place, poisons with every bite and keeps hatching broods. */
public class SilkMatron extends RealmBoss {
    /** Webs are only spun inside the lair, never in the world around it. */
    private static final double LAIR_RADIUS = 20.0;

    public SilkMatron(EntityType<? extends SilkMatron> type, Level level) {
        super(type, level, 80);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (distance > 3 && hasLineOfSight(target) && ready(0, 130 - phase() * 25)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2), this);
            BlockPos feet = target.blockPosition();
            if (home() != null && feet.closerThan(home(), LAIR_RADIUS) && level.getBlockState(feet).isAir()) level.setBlockAndUpdate(feet, Blocks.COBWEB.defaultBlockState());
            level.sendParticles(ParticleTypes.ITEM_COBWEB, target.getX(), target.getY() + 1, target.getZ(), 30, 0.4, 0.7, 0.4, 0.05);
            playSound(SoundEvents.SPIDER_HURT, 1.6F, 1.6F);
        } else if (ready(1, 380 - phase() * 60)) {
            startWindup(25);
            playSound(SoundEvents.TURTLE_EGG_CRACK, 2.0F, 0.6F);
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && target instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.POISON, 80), this);
        return hurt;
    }

    /** Her own webs do not slow her. */
    @Override
    public void makeStuckInBlock(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.phys.Vec3 motion) {
        if (!state.is(Blocks.COBWEB)) super.makeStuckInBlock(state, motion);
    }

    @Override
    protected void telegraph(ServerLevel level) {
        ring(level, ParticleTypes.ITEM_COBWEB, 3);
    }

    @Override
    protected void release(ServerLevel level) {
        summon(level, EntityType.CAVE_SPIDER, 1 + phase());
    }
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }
}