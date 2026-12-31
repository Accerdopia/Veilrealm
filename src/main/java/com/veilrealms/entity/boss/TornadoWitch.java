package com.veilrealms.entity.boss;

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
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** First of the Sky Islands. Hovers around her victim, throws storms, calls lightning, and burns the ground with light. */
public class TornadoWitch extends RealmBoss {
    public static final double JUDGEMENT_RADIUS = 7;
    private static final int STORM = 0, SMASH = 1, JUDGE = 2;
    private static final int RAISE = 40, AIMING = 34, TIRED = 70, STROKE = 7;
    private static final double RANGE = 8, YARD = 19, SPEED = 0.24;

    private int smashTicks, judgeTicks, tiredTicks;
    private double angle;
    private int turn = 1;

    public TornadoWitch(EntityType<? extends TornadoWitch> type, Level level) {
        super(type, level, 180);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 750).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.FOLLOW_RANGE, 44);
    }

    @Override
    protected boolean usesMelee() {
        return false;
    }

    @Override
    protected double arena() {
        return 52;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        getLookControl().setLookAt(target, 40, 40);
        if (tiredTicks > 0) { // out of breath: the best moment to strike
            tiredTicks--;
            sink(level);
            if (tiredTicks % 6 == 0) level.sendParticles(ModParticles.MIST.get(), getX(), getEyeY(), getZ(), 2, 0.2, 0.1, 0.2, 0.02);
            return;
        }
        hover(level, target);
        if (phase() >= 2 && distance < 26 && ready(JUDGE, 520)) {
            judgeTicks = RAISE;
            playSound(SoundEvents.BEACON_POWER_SELECT, 3, 0.7F);
        } else if (distance < 26 && ready(STORM, 190 - phase() * 20)) {
            int storms = 1 + phase() + party() / 2;
            for (int i = 0; i < storms; i++) {
                Vec3 way = target.position().subtract(position()).multiply(1, 0, 1).normalize().yRot((i - (storms - 1) / 2F) * 0.7F);
                MagicCircle storm = MagicCircle.place(level, this, MagicCircle.Kind.TORNADO, ground(level, getX() + way.x * 2, getY(), getZ() + way.z * 2), 1.5, 8, skill(5)).chase(target);
                storm.setDeltaMovement(way.scale(0.22));
            }
            playSound(SoundEvents.BREEZE_SHOOT, 3, 0.5F);
        } else if (distance < 30 && ready(SMASH, 170 - phase() * 15)) {
            smashTicks = STROKE * (4 + phase());
            playSound(SoundEvents.TRIDENT_THUNDER.value(), 2, 1.3F);
        }
    }

    // ---------------------------------------------------------------- movement
    /** Around the victim, a step above the ground, and never away from her own circle of stones. */
    private void hover(ServerLevel level, LivingEntity target) {
        if (tickCount % 120 == 0 && random.nextBoolean()) turn = -turn;
        angle += turn * 0.022;
        Vec3 goal = target.position().add(Math.cos(angle) * RANGE, 0, Math.sin(angle) * RANGE);
        if (home() != null) {
            Vec3 middle = Vec3.atBottomCenterOf(home()), out = goal.subtract(middle).multiply(1, 0, 1);
            if (out.length() > YARD) goal = middle.add(out.normalize().scale(YARD));
        }
        goal = ground(level, goal.x, goal.y, goal.z).add(0, 1.1 + Mth.sin(tickCount * 0.1F) * 0.3, 0);
        Vec3 way = goal.subtract(position());
        Vec3 speed = getDeltaMovement().scale(0.8).add(way.scale(Math.min(1, 0.06 / Math.max(0.01, way.length()))));
        setDeltaMovement(speed.length() > SPEED ? speed.normalize().scale(SPEED) : speed);
        hasImpulse = true;
    }

    private void sink(ServerLevel level) {
        Vec3 floor = ground(level, getX(), getY(), getZ());
        setDeltaMovement(getDeltaMovement().x * 0.5, Mth.clamp((floor.y - getY()) * 0.2, -0.2, 0.2), getDeltaMovement().z * 0.5);
    }

    // ---------------------------------------------------------------- Thunder Smash, Divine Judgement
    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (smashTicks <= 0 && judgeTicks <= 0) return false;
        if (target == null || !target.isAlive()) {
            smashTicks = judgeTicks = 0;
            return false;
        }
        getLookControl().setLookAt(target, 40, 40);
        setDeltaMovement(getDeltaMovement().scale(0.7));
        if (smashTicks > 0) {
            if (smashTicks-- % STROKE != 0) return true;
            for (LivingEntity foe : foes(level, 32)) stroke(level, foe.position().add(foe.getDeltaMovement().multiply(6, 0, 6)));
            for (int i = 0; i < phase(); i++) stroke(level, target.position().add(random.nextGaussian() * 5, 0, random.nextGaussian() * 5));
            return true;
        }
        level.sendParticles(ModParticles.HOLY.get(), getX(), getY() + 2.6, getZ(), 6, 0.5, 0.3, 0.5, 0.05);
        if (--judgeTicks == 0) {
            MagicCircle.place(level, this, MagicCircle.Kind.JUDGEMENT, ground(level, target.getX(), target.getY(), target.getZ()), JUDGEMENT_RADIUS, AIMING, skill(3));
            playSound(SoundEvents.BEACON_DEACTIVATE, 4, 1.8F);
            tiredTicks = TIRED;
        }
        return true;
    }

    private void stroke(ServerLevel level, Vec3 at) {
        MagicCircle.place(level, this, MagicCircle.Kind.THUNDER, ground(level, at.x, at.y, at.z), 2.3, 20, skill(8));
    }

    @Override
    protected void onReset(ServerLevel level) {
        smashTicks = judgeTicks = tiredTicks = 0;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITCH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITCH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITCH_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.8F;
    }
}
