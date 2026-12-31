package com.veilrealms.entity.semi;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** Nether: a bull of slag and fire. Whoever stands in front of a wall makes it run its head in. */
public class Cinderhorn extends SemiBoss {
    private static final int CHARGE = 0, STOMP = 1, ERUPTION = 2, RUN = 1;
    private static final int AIM = 24, RUNNING = 34;
    private static final double SPEED = 0.95, STOMP_RADIUS = 6.5;
    private final Set<LivingEntity> gored = new HashSet<>();
    private int runs;

    public Cinderhorn(EntityType<? extends Cinderhorn> type, Level level) {
        super(type, level);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes() {
        return stats(300, 10, 0.3, 8);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (distance > 4 && distance < 26 && ready(CHARGE, 150 - phase() * 15)) {
            runs = phase() == 3 ? 2 : 1;
            begin(RUN);
            playSound(SoundEvents.RAVAGER_ROAR, 3, 0.7F);
        } else if (distance < STOMP_RADIUS && ready(STOMP, 150)) {
            startWindup(20);
            playSound(SoundEvents.HOGLIN_ANGRY, 3, 0.6F);
        } else if (phase() >= 2 && ready(ERUPTION, 190)) {
            for (LivingEntity foe : foes(level, 28)) for (int i = 0; i < 4; i++) {
                double a = random.nextDouble() * Mth.TWO_PI, r = i == 0 ? 0 : 3 + random.nextDouble() * 4;
                MagicCircle.place(level, this, MagicCircle.Kind.METEOR, ground(level, foe.getX() + Math.cos(a) * r, foe.getY(), foe.getZ() + Math.sin(a) * r), 2, 32 + i * 5, skill(7));
            }
        }
    }

    @Override
    protected void telegraph(ServerLevel level) {
        ring(level, ModParticles.EMBER.get(), STOMP_RADIUS);
    }

    @Override
    protected void release(ServerLevel level) {
        shockwave(level, STOMP_RADIUS, 8);
    }

    @Override
    protected void move(ServerLevel level, @Nullable LivingEntity target) {
        if (moveTicks < AIM / 2 && target != null) face(way = towards(target));
        if (moveTicks == AIM / 2) {
            MagicCircle.place(level, this, MagicCircle.Kind.LINE, position(), 22, AIM / 2, 0).lasting(AIM / 2 + 4).facing(way);
            gored.clear();
        }
        if (moveTicks < AIM) {
            level.sendParticles(ModParticles.SMOKE.get(), getX() - way.x, getY() + 0.2, getZ() - way.z, 3, 0.3, 0.1, 0.3, 0.02);
            return;
        }
        // its nose has to be free, or the wall behind the last run would stop it at once
        if (moveTicks > AIM + 3 && horizontalCollision) {
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 2, 0.7F);
            level.sendParticles(ModParticles.BLAST.get(), getX() + way.x, getY() + 1, getZ() + way.z, 4, 0.5, 0.5, 0.5, 0);
            daze(80);
            return;
        }
        face(way);
        setDeltaMovement(way.x * SPEED, getDeltaMovement().y - 0.08, way.z * SPEED);
        hasImpulse = true;
        level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 0.3, getZ(), 6, 0.6, 0.2, 0.6, 0.03);
        if (phase() >= 2 && moveTicks % 4 == 0) MagicCircle.place(level, this, MagicCircle.Kind.FIRE, ground(level, getX(), getY(), getZ()), 1.3, 6, skill(2));
        for (LivingEntity foe : foes(level, 4)) if (getBoundingBox().inflate(0.5).intersects(foe.getBoundingBox()) && gored.add(foe)) {
            strike(foe, 11);
            foe.setDeltaMovement(way.x * 0.9, 0.55, way.z * 0.9);
            foe.hurtMarked = true;
        }
        if (moveTicks < AIM + RUNNING) return;
        if (--runs > 0) begin(RUN);
        else move = 0;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.HOGLIN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.HOGLIN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}
