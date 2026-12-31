package com.veilrealms.entity.semi;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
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
import net.minecraft.world.phys.Vec3;

/** The End: what is left where a star went out. It pulls everything in, and is empty for a moment after it bursts. */
public class Starless extends SemiBoss {
    private static final int BLINK = 0, COLLAPSE = 1, STARS = 2, PULL = 1;
    private static final int PULLING = 54;
    private static final double REACH = 17, BURST = 5.5;

    public Starless(EntityType<? extends Starless> type, Level level) {
        super(type, level);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes() {
        return stats(480, 11, 0.3, 6);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (distance < REACH - 2 && ready(COLLAPSE, 260 - phase() * 25)) {
            begin(PULL);
            MagicCircle.place(level, this, MagicCircle.Kind.BURST, ground(level, getX(), getY(), getZ()), BURST, PULLING, skill(14)).tint(0x8A5CFF);
            playSound(SoundEvents.BEACON_DEACTIVATE, 4, 0.5F);
        } else if (ready(STARS, 180 - phase() * 15)) {
            for (LivingEntity foe : foes(level, 30)) for (int i = 0; i < 4 + phase() * 2; i++) {
                double a = random.nextDouble() * Mth.TWO_PI, r = i == 0 ? 0 : 2.5 + random.nextDouble() * 6;
                MagicCircle.place(level, this, MagicCircle.Kind.BURST, ground(level, foe.getX() + Math.cos(a) * r, foe.getY(), foe.getZ() + Math.sin(a) * r), 1.8, 24 + i * 5, skill(7)).tint(0xE6D4FF);
            }
            playSound(SoundEvents.ENDER_EYE_DEATH, 3, 0.6F);
        } else if (distance > 3 && ready(BLINK, 110 - phase() * 15)) {
            // comes out behind its victim, and the ground they stand on tears open
            Vec3 behind = target.position().subtract(target.getLookAngle().multiply(1, 0, 1).normalize().scale(2.8));
            MagicCircle.place(level, this, MagicCircle.Kind.BURST, ground(level, target.getX(), target.getY(), target.getZ()), 2.4, 17, skill(8)).tint(0xB44BFF);
            blinkTo(level, ground(level, behind.x, target.getY(), behind.z));
        }
    }

    @Override
    protected void move(ServerLevel level, @Nullable LivingEntity target) {
        double shrinking = REACH * (1 - moveTicks % 18 / 18.0);
        circle(level, ModParticles.DUSK.get(), position().add(0, 0.4, 0), Math.max(1, shrinking), 26);
        for (LivingEntity foe : foes(level, REACH)) {
            Vec3 pull = position().subtract(foe.position()).multiply(1, 0, 1);
            if (pull.length() < 1.5) continue;
            foe.setDeltaMovement(foe.getKnownMovement().multiply(0.6, 1, 0.6).add(pull.normalize().scale(0.13)));
            foe.hurtMarked = true;
        }
        if (moveTicks == PULLING) level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        if (moveTicks >= PULLING + 2) daze(70);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENDERMAN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDERMAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDERMAN_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.45F;
    }
}
