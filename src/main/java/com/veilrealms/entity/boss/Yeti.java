package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.IceMissile;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEffects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Rolls snowballs, throws the ground at you, roars until up is down, and leaps. No block is ever broken: the rocks are copies. */
public class Yeti extends RealmBoss {
    private static final int SNOWBALL = 0, ROCKS = 1, SHOUT = 2;
    private static final int LEAP_INTERVAL = 600, LEAP_ROCKS = 12;
    private static final double SHOUT_RADIUS = 13, LEAP_RADIUS = 5;
    private static final float ROCK_DAMAGE = 6, LEAP_FACTOR = 3.5F;

    private enum Move { NONE, THROW, RISE, FALL }

    private Move move = Move.NONE;
    private int moveTicks, moveLength, leapTimer = 160;
    private Vec3 landing = Vec3.ZERO;

    public Yeti(EntityType<? extends Yeti> type, Level level) {
        super(type, level, 150);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 850).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 15).add(Attributes.ATTACK_KNOCKBACK, 1).add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 44).add(Attributes.STEP_HEIGHT, 1.6);
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (phase() >= 2 && leapTimer <= 0 && distance < 30) {
            leapTimer = LEAP_INTERVAL;
            landing = ground(level, target.getX(), target.getY(), target.getZ());
            begin(Move.RISE, 0);
            setNoGravity(true);
            playSound(SoundEvents.RAVAGER_ROAR, 3.0F, 0.6F);
        } else if (distance < SHOUT_RADIUS - 2 && ready(SHOUT, 380)) {
            startWindup(22);
            playSound(SoundEvents.POLAR_BEAR_WARNING, 3.0F, 0.5F);
        } else if (distance > 5 && hasLineOfSight(target) && ready(SNOWBALL, 130 - phase() * 15)) {
            // rolls it along in front of its feet, then lets go
            Vec3 ahead = target.position().subtract(position()).multiply(1, 0, 1).normalize().scale(2.6);
            level.addFreshEntity(new IceMissile(this, IceMissile.Kind.SNOWBALL, 1.9F, skill(11)).from(position().add(ahead).add(0, 0.1, 0)).hold(target, 26, 1.9F));
            begin(Move.THROW, 28);
            playSound(SoundEvents.SNOW_STEP, 3.0F, 0.5F);
        } else if (hasLineOfSight(target) && ready(ROCKS, 190 - phase() * 20)) {
            int rocks = 2 + phase();
            for (int i = 0; i < rocks; i++) rock(level, target, (i - (rocks - 1) / 2.0) * 0.6, 3.2, 24 + i * 5, skill(ROCK_DAMAGE));
            begin(Move.THROW, 26 + rocks * 5);
            playSound(SoundEvents.DEEPSLATE_BREAK, 3.0F, 0.5F);
        }
    }

    /** Lifts a copy of the ground and sends it after the target. The angle is measured from the way to the target. */
    private void rock(ServerLevel level, LivingEntity target, double angle, double distance, int ticks, float damage) {
        Vec3 way = target.position().subtract(position()).multiply(1, 0, 1).normalize().yRot((float) angle).scale(distance);
        Vec3 at = ground(level, getX() + way.x, getY(), getZ() + way.z);
        BlockPos below = BlockPos.containing(at).below();
        BlockState stone = level.getBlockState(below);
        if (!stone.isSolidRender(level, below)) stone = ModBlocks.RIMESTONE.get().defaultBlockState();
        level.addFreshEntity(new IceMissile(this, IceMissile.Kind.ROCK, 0.95F, damage).block(stone).from(at.subtract(0, 0.6, 0)).hold(target, ticks, 1.5F));
    }

    private void begin(Move next, int length) {
        move = next;
        moveTicks = 0;
        moveLength = length;
    }

    // ---------------------------------------------------------------- Shouting
    @Override
    protected void telegraph(ServerLevel level) {
        ring(level, ModParticles.MIST.get(), 3);
    }

    @Override
    protected void release(ServerLevel level) {
        for (LivingEntity foe : foes(level, SHOUT_RADIUS)) {
            foe.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160), this);
            foe.addEffect(new MobEffectInstance(ModEffects.DIZZY, 100), this);
        }
        for (int r = 2; r <= SHOUT_RADIUS; r += 2) circle(level, ModParticles.FROST.get(), position().add(0, 1, 0), r, r * 7);
        level.sendParticles(ModParticles.RIPPLE.get(), getX(), getEyeY(), getZ(), 1, 0, 0, 0, 0);
        playSound(SoundEvents.RAVAGER_ROAR, 4.0F, 0.5F);
    }

    // ---------------------------------------------------------------- Leap
    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (move == Move.NONE) return false;
        moveTicks++;
        if (target != null) {
            Vec3 way = target.position().subtract(position());
            float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
        switch (move) {
            case THROW -> {
                if (moveTicks >= moveLength) move = Move.NONE;
            }
            case RISE -> {
                circle(level, ModParticles.MIST.get(), landing, LEAP_RADIUS, 24);
                circle(level, ModParticles.FROST.get(), landing, LEAP_RADIUS * (1 - moveTicks / 45.0), 14);
                Vec3 over = landing.add(0, 18, 0).subtract(position());
                setDeltaMovement(over.x * 0.14, Mth.clamp(over.y * 0.2, -0.5, 1.4), over.z * 0.14);
                hasImpulse = true;
                if (moveTicks >= 45) begin(Move.FALL, 0);
            }
            case FALL -> {
                setDeltaMovement(0, -2.2, 0);
                hasImpulse = true;
                if (moveTicks >= 2 && (onGround() || moveTicks > 40)) slam(level, target);
            }
            default -> {}
        }
        return true;
    }

    private void slam(ServerLevel level, @Nullable LivingEntity target) {
        stopLeap();
        for (LivingEntity foe : foes(level, LEAP_RADIUS + 1)) if (Math.abs(foe.getY() - getY()) < 4) foe.hurt(damageSources().mobAttack(this), skill(8));
        level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 0.5, getZ(), 2, 2, 0.2, 2, 0);
        level.sendParticles(ModParticles.FROST.get(), getX(), getY() + 0.3, getZ(), 150, LEAP_RADIUS / 2, 0.3, LEAP_RADIUS / 2, 0.15);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.5F);
        for (LivingEntity foe : foes(level, 30)) {
            for (int i = 0; i < LEAP_ROCKS; i++) rock(level, foe, i * 2 * Math.PI / LEAP_ROCKS, 3.5, 14 + i % 4 * 6, skill(ROCK_DAMAGE * LEAP_FACTOR));
        }
    }

    private void stopLeap() {
        move = Move.NONE;
        setNoGravity(false);
        setDeltaMovement(Vec3.ZERO);
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (move == Move.NONE && isNoGravity()) setNoGravity(false); // the world was saved in the middle of a leap
        if (target != null && leapTimer > 0) leapTimer--;
    }

    @Override
    protected void onReset(ServerLevel level) {
        stopLeap();
        leapTimer = 160;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.POLAR_BEAR_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.POLAR_BEAR_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.POLAR_BEAR_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }
}