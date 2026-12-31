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

/** Sky Islands: a bird of thunder. Out of reach for swords until it dives; then it needs a while to get up again. */
public class Skylash extends SemiBoss {
    private static final int THUNDER = 0, FEATHERS = 1, DIVE = 2, FALL = 1;
    private static final int AIM = 28, LONGEST = 60;
    private static final double RADIUS = 10, HEIGHT = 8;
    private Vec3 landing = Vec3.ZERO;

    public Skylash(EntityType<? extends Skylash> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes() {
        return stats(500, 12, 0.3, 6);
    }

    @Override
    protected boolean usesMelee() {
        return false;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        fly(target.position(), target);
        if (ready(DIVE, 210 - phase() * 20)) {
            landing = ground(level, target.getX(), target.getY(), target.getZ());
            begin(FALL);
            MagicCircle.place(level, this, MagicCircle.Kind.BURST, landing, 3.4, AIM + 9, skill(13)).tint(0xFFE066);
            playSound(SoundEvents.PHANTOM_SWOOP, 5, 0.5F);
        } else if (ready(THUNDER, 90 - phase() * 10)) {
            for (LivingEntity foe : foes(level, 34)) for (int i = 0; i < phase(); i++) {
                double a = random.nextDouble() * Mth.TWO_PI, r = i == 0 ? 0 : 3;
                MagicCircle.place(level, this, MagicCircle.Kind.THUNDER, ground(level, foe.getX() + Math.cos(a) * r, foe.getY(), foe.getZ() + Math.sin(a) * r), 2, 24 + i * 6, skill(7));
            }
        } else if (hasLineOfSight(target) && ready(FEATHERS, 140)) volley(level, target, 3 + phase() * 2, 9, 5, 1.3F);
    }

    /** Circles above whatever it watches. */
    private void fly(Vec3 around, @Nullable LivingEntity target) {
        double a = tickCount * 0.045;
        Vec3 to = around.add(Math.cos(a) * RADIUS, HEIGHT, Math.sin(a) * RADIUS).subtract(position()).scale(0.12);
        setDeltaMovement(to.length() > 0.75 ? to.normalize().scale(0.75) : to);
        hasImpulse = true;
        if (target != null) face(towards(target));
    }

    @Override
    protected void move(ServerLevel level, @Nullable LivingEntity target) {
        Vec3 to = landing.subtract(position());
        if (moveTicks < AIM) {
            setDeltaMovement(getDeltaMovement().scale(0.8).add(0, 0.03, 0));
            face(way = to.multiply(1, 0, 1).normalize());
            return;
        }
        level.sendParticles(ModParticles.VOLT.get(), getX(), getY() + 0.8, getZ(), 6, 0.6, 0.4, 0.6, 0.1);
        setDeltaMovement(to.length() > 1.9 ? to.normalize().scale(1.9) : to);
        hasImpulse = true;
        if (to.length() > 1.6 && moveTicks < LONGEST) return;
        setDeltaMovement(Vec3.ZERO);
        MagicCircle.flash(level, landing);
        playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 3, 0.8F);
        daze(100);
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        super.upkeep(level, target);
        setNoGravity(!isDazed());
        if (target == null && move == 0 && !isDazed() && home() != null) fly(Vec3.atBottomCenterOf(home()), null);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.PHANTOM_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PARROT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PHANTOM_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }
}
