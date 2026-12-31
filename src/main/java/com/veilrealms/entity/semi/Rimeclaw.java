package com.veilrealms.entity.semi;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.IceSpike;
import com.veilrealms.entity.MagicCircle;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Frozen Underworld: a crab under a shell of ice. Little gets through from in front; after it has spun, it lies open. */
public class Rimeclaw extends SemiBoss {
    private static final int CLAW = 0, SPIKES = 1, WHIRL = 2, SLAM = 1, SPIN = 2;
    private static final int SLAM_AT = 24, SLAM_END = 52, SPINNING = 90;
    private static final double REACH = 6.5;
    private static final float SHELL = 0.35F;

    public Rimeclaw(EntityType<? extends Rimeclaw> type, Level level) {
        super(type, level);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes() {
        return stats(420, 12, 0.27, 10);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (distance < 14 && phase() >= 2 && ready(WHIRL, 320)) {
            begin(SPIN);
            playSound(SoundEvents.TRIDENT_RIPTIDE_3.value(), 3, 0.5F);
        } else if (distance < REACH - 1 && ready(CLAW, 90)) {
            begin(SLAM);
            face(way = towards(target));
            MagicCircle.place(level, this, MagicCircle.Kind.FAN, position(), REACH, SLAM_AT, 0).lasting(SLAM_AT + 3).tint(0x5FCBF0).facing(way);
            playSound(SoundEvents.TURTLE_EGG_CRACK, 4, 0.4F);
        } else if (distance > 4 && distance < 20 && ready(SPIKES, 130 - phase() * 15)) {
            // three rows from its claws, and one that comes up under its victim
            for (int i = -1; i <= 1; i++) IceSpike.line(level, this, towards(target).yRot(i * 0.4F), skill(7), 10);
            MagicCircle.place(level, this, MagicCircle.Kind.BURST, ground(level, target.getX(), target.getY(), target.getZ()), 2, 24, skill(7)).tint(0x8FE3FF);
            playSound(SoundEvents.GLASS_BREAK, 3, 0.5F);
        }
    }

    @Override
    protected void move(ServerLevel level, @Nullable LivingEntity target) {
        if (move == SLAM) {
            // it does not turn until its claw is free again: the time to run behind it
            face(way);
            if (moveTicks == SLAM_AT) {
                for (LivingEntity foe : foes(level, REACH + 1)) if (inFront(foe, REACH)) strike(foe, 11);
                level.sendParticles(ModParticles.FROST.get(), getX() + way.x * 3, getY() + 0.3, getZ() + way.z * 3, 70, 1.8, 0.2, 1.8, 0.1);
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.8F);
            }
            if (moveTicks >= SLAM_END) move = 0;
            return;
        }
        face(way = way.yRot(0.7F));
        level.sendParticles(ModParticles.FROST.get(), getX(), getY() + 0.8, getZ(), 8, 1.6, 0.4, 1.6, 0.15);
        if (moveTicks < 15) return;
        if (target != null) {
            Vec3 to = towards(target).scale(0.32);
            setDeltaMovement(to.x, getDeltaMovement().y, to.z);
            hasImpulse = true;
        }
        if (moveTicks % 10 == 0) {
            for (LivingEntity foe : foes(level, 3.6)) strike(foe, 6);
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.6F);
        }
        if (moveTicks >= SPINNING) daze(90);
    }

    /** Its shell: from in front only a third gets through. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        Vec3 from = source.getSourcePosition();
        if (!level().isClientSide && !isDazed() && from != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            Vec3 look = Vec3.directionFromRotation(0, yBodyRot), to = from.subtract(position()).multiply(1, 0, 1).normalize();
            if (move == SPIN || look.dot(to) > 0.1) {
                amount *= SHELL;
                playSound(SoundEvents.SHIELD_BLOCK, 1, 0.7F);
            }
        }
        return super.hurt(source, amount);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.TURTLE_AMBIENT_LAND;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SPIDER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.4F;
    }
}
