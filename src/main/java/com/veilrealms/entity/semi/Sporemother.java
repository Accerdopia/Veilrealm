package com.veilrealms.entity.semi;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Fungal Forest: the mother of all sporelings. Her children heal her for as long as they live. */
public class Sporemother extends SemiBoss {
    private static final int BROOD = 0, POOLS = 1, BOUNCE = 2, CLOUD = 3, JUMP = 1;
    private static final int CROUCH = 10, LANDS = 36;
    private static final double CARE = 24, CLOUD_RADIUS = 7, CRUSH = 4.6;
    private static final float CARED = 3;
    private Vec3 from = Vec3.ZERO, landing = Vec3.ZERO;

    public Sporemother(EntityType<? extends Sporemother> type, Level level) {
        super(type, level);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes() {
        return stats(620, 13, 0.23, 6);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (distance > 3 && distance < 24 && ready(BOUNCE, 190 - phase() * 15)) {
            from = position();
            landing = ground(level, target.getX(), target.getY(), target.getZ());
            begin(JUMP);
            MagicCircle.place(level, this, MagicCircle.Kind.BURST, landing, CRUSH, LANDS, skill(12)).tint(0xE07AC8);
            playSound(SoundEvents.SLIME_JUMP, 4, 0.4F);
        } else if (ready(BROOD, 380)) {
            summon(level, ModEntities.SPORELING.get(), 1 + phase());
            playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 4, 0.5F);
        } else if (distance < CLOUD_RADIUS - 1 && ready(CLOUD, 240)) {
            startWindup(24);
            playSound(SoundEvents.PUFFER_FISH_BLOW_UP, 4, 0.5F);
        } else if (ready(POOLS, 130 - phase() * 10)) {
            for (LivingEntity foe : foes(level, 28)) MagicCircle.place(level, this, MagicCircle.Kind.TOXIC, ground(level, foe.getX(), foe.getY(), foe.getZ()), 2.6, 24, skill(2));
        }
    }

    @Override
    protected void telegraph(ServerLevel level) {
        ring(level, ModParticles.VENOM.get(), CLOUD_RADIUS);
    }

    @Override
    protected void release(ServerLevel level) {
        level.sendParticles(ModParticles.SPORE.get(), getX(), getY() + 1.5, getZ(), 160, CLOUD_RADIUS / 2, 1, CLOUD_RADIUS / 2, 0.1);
        for (LivingEntity foe : foes(level, CLOUD_RADIUS)) {
            strike(foe, 5);
            foe.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 140), this);
            foe.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1), this);
        }
        playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 4, 0.4F);
    }

    /** An arc through the air: up over the middle of the way, and down on the sign. */
    @Override
    protected void move(ServerLevel level, @Nullable LivingEntity target) {
        if (moveTicks <= CROUCH) return;
        double part = Math.min(1, (moveTicks - CROUCH) / (double) (LANDS - CROUCH));
        Vec3 next = from.lerp(landing, part).add(0, 4 * 5 * part * (1 - part), 0);
        setDeltaMovement(next.subtract(position()));
        hasImpulse = true;
        if (part < 1) return;
        setDeltaMovement(Vec3.ZERO);
        level.sendParticles(ModParticles.BLAST.get(), getX(), getY() + 0.3, getZ(), 8, 1.6, 0.1, 1.6, 0);
        playSound(SoundEvents.SLIME_SQUISH, 4, 0.4F);
        daze(60);
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        super.upkeep(level, target);
        if (target == null || tickCount % 20 != 0 || getHealth() >= getMaxHealth()) return;
        for (var child : level.getEntitiesOfClass(com.veilrealms.entity.FungalMob.Sporeling.class, getBoundingBox().inflate(CARE), LivingEntity::isAlive)) {
            heal(CARED);
            Vec3 a = child.position().add(0, 0.6, 0), b = position().add(0, 1.6, 0);
            for (int i = 0; i < 10; i++) {
                Vec3 p = a.lerp(b, i / 10.0);
                level.sendParticles(ModParticles.SPORE.get(), p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SNIFFER_IDLE;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SLIME_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SNIFFER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }
}
