package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.IceMissile;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A vampire with two lives. In the first he digs, drinks blood and throws knives; killed once, he comes back with full
 * health and wings, and only drops snow from the sky until he has to rest on the ground.
 */
public class Vech extends RealmBoss {
    public static final int KNIVES = 30, REST_TICKS = 200;
    private static final int DIG = 0, DRAIN = 1, KNIFE = 2;
    private static final int UNDER = 4, AIM = 10, OUT = 16, DIGS = 3, BREATH = 8, BITES = 7, FLY_TICKS = 170;
    private static final float DRINK = 2.5F;
    private static final EntityDataAccessor<Boolean> SECOND = SynchedEntityData.defineId(Vech.class, EntityDataSerializers.BOOLEAN), FLYING = SynchedEntityData.defineId(Vech.class, EntityDataSerializers.BOOLEAN);

    private enum Move { NONE, DIG, DRAIN }

    private final Set<Integer> cut = new HashSet<>();
    private Move move = Move.NONE;
    private int moveTicks, digsLeft, flyTicks, restTicks;
    private Vec3 exit = Vec3.ZERO;

    public Vech(EntityType<? extends Vech> type, Level level) {
        super(type, level, 180);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.FOLLOW_RANGE, 44).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SECOND, false).define(FLYING, false);
    }

    public boolean isSecondLife() {
        return entityData.get(SECOND);
    }

    public boolean isFlying() {
        return entityData.get(FLYING);
    }

    private boolean isUnderground() {
        return move == Move.DIG && moveTicks > UNDER;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (isSecondLife()) return;
        if (distance < 3 && hasLineOfSight(target) && ready(DRAIN, 120 - phase() * 15)) {
            begin(Move.DRAIN);
            playSound(SoundEvents.PHANTOM_BITE, 2.0F, 0.6F);
        } else if (distance < 16 && ready(KNIFE, 260 - phase() * 30)) {
            startWindup(18);
            playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 2.0F, 1.6F);
        } else if (ready(DIG, 90 - phase() * 15)) {
            digsLeft = DIGS;
            begin(Move.DIG);
        }
    }

    private void begin(Move next) {
        move = next;
        moveTicks = 0;
    }

    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (target == null || !target.isAlive()) {
            stopMoves();
            return false;
        }
        if (isSecondLife()) return bombard(level, target);
        if (move == Move.NONE) return false;
        moveTicks++;
        if (move == Move.DIG) dig(level, target);
        else drain(level, target);
        return true;
    }

    // ---------------------------------------------------------------- Digger
    /** Under a second from going down to bursting out, three times in a row. In between he can be hit for a moment. */
    private void dig(ServerLevel level, LivingEntity target) {
        if (moveTicks <= 0) return;
        setDeltaMovement(0, Math.min(0, getDeltaMovement().y), 0);
        if (moveTicks <= UNDER) {
            dust(level, position(), 10);
            if (moveTicks % 4 == 0) playSound(SoundEvents.GRAVEL_BREAK, 1.5F, 0.6F);
            if (moveTicks == UNDER) setInvisible(true);
            return;
        }
        if (moveTicks <= AIM) {
            // the trail of dust shows where he is going
            exit = ground(level, target.getX(), target.getY(), target.getZ());
            dust(level, position().lerp(exit, (moveTicks - UNDER) / (double) (AIM - UNDER)), 6);
            if (moveTicks < AIM) return;
            Vec3 front = target.getLookAngle().multiply(1, 0, 1).normalize().scale(1.7), spot = ground(level, target.getX() + front.x, target.getY(), target.getZ() + front.z);
            if (Math.abs(spot.y - target.getY()) < 2) exit = spot;
            playSound(SoundEvents.WARDEN_DIG, 2.0F, 1.4F);
        }
        dust(level, exit, 12);
        if (moveTicks < OUT) return;
        moveTo(exit.x, exit.y, exit.z, getYRot(), 0);
        setInvisible(false);
        move = Move.NONE;
        dust(level, exit, 60);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 1.2F);
        for (LivingEntity foe : foes(level, 2.8)) {
            if (!foe.hurt(damageSources().mobAttack(this), skill(9))) continue;
            foe.push(0, 0.7, 0);
            foe.hurtMarked = true;
        }
        setDeltaMovement(0, 0.45, 0);
        if (--digsLeft > 0 && distanceTo(target) < 24) {
            begin(Move.DIG);
            moveTicks = -BREATH;
        }
    }

    private static void dust(ServerLevel level, Vec3 at, int count) {
        BlockPos p = BlockPos.containing(at);
        BlockState ground = level.getBlockState(p).isAir() ? level.getBlockState(p.below()) : level.getBlockState(p);
        if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, at.y + 0.2, at.z, count, 0.5, 0.15, 0.5, 0.1);
    }

    /** Nothing reaches him below the ground. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return isUnderground() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    // ---------------------------------------------------------------- Vampirism
    private void drain(ServerLevel level, LivingEntity target) {
        getLookControl().setLookAt(target, 60, 60);
        if (distanceTo(target) > 4) { // got away
            move = Move.NONE;
            return;
        }
        if (moveTicks % 3 != 0) return;
        target.invulnerableTime = 0;
        float before = target.getHealth();
        target.hurt(damageSources().mobAttack(this), skill(2.5F));
        float drunk = before - target.getHealth();
        if (drunk > 0) {
            heal(drunk * DRINK * healthFactor());
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, target.getX(), target.getY() + 1, target.getZ(), 4, 0.3, 0.3, 0.3, 0.1);
        }
        swinging = false;
        swing(moveTicks % 2 == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.5F);
        if (moveTicks >= BITES * 3) move = Move.NONE;
    }

    // ---------------------------------------------------------------- Snowy Knife
    @Override
    protected void telegraph(ServerLevel level) {
        ring(level, ModParticles.GOLD.get(), 1.6);
    }

    @Override
    protected void release(ServerLevel level) {
        cut.clear();
        for (int i = 0; i < KNIVES; i++) {
            double a = i * 2 * Math.PI / KNIVES;
            level.addFreshEntity(new IceMissile(this, IceMissile.Kind.KNIFE, 0.5F, skill(4)).from(position().add(0, 0.9, 0)).fly(new Vec3(Math.cos(a), 0, Math.sin(a)), 0.9F));
        }
        playSound(SoundEvents.TRIDENT_THROW.value(), 2.0F, 1.4F);
    }

    /** He is right behind his knife. Once per victim and throw. */
    public void knifeHit(LivingEntity victim) {
        if (!(level() instanceof ServerLevel level) || !isAlive() || isSecondLife() || move != Move.NONE || !cut.add(victim.getId())) return;
        Vec3 behind = victim.position().subtract(victim.getLookAngle().multiply(1, 0, 1).normalize().scale(1.4));
        blinkTo(level, behind);
        Vec3 way = victim.position().subtract(position());
        setYRot((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90);
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().mobAttack(this), skill(11));
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.PLAYER_ATTACK_CRIT, 2.0F, 0.7F);
    }

    // ---------------------------------------------------------------- Change, Snowy Bomb
    /** Dies only the second time. */
    @Override
    public void die(DamageSource source) {
        if (isSecondLife() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) {
            super.die(source);
            return;
        }
        stopMoves();
        entityData.set(SECOND, true);
        setHealth(getMaxHealth());
        restartPhases();
        takeOff();
        level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 1, getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ModParticles.FROST.get(), getX(), getY() + 1, getZ(), 150, 1, 1, 1, 0.3);
        playSound(SoundEvents.TOTEM_USE, 2.0F, 0.6F);
        playSound(SoundEvents.PHANTOM_AMBIENT, 3.0F, 0.5F);
    }

    private void takeOff() {
        flyTicks = FLY_TICKS;
        restTicks = 0;
        entityData.set(FLYING, true);
        setNoGravity(true);
    }

    /** In the air: circles over the target and drops snow. On the ground: rests for ten seconds and only strikes. */
    private boolean bombard(ServerLevel level, LivingEntity target) {
        if (!isFlying()) {
            if (--restTicks > 0) return false;
            takeOff();
        }
        flyTicks--;
        double a = tickCount * 0.06;
        Vec3 goal = target.position().add(Math.cos(a) * 3.5, 9, Math.sin(a) * 3.5), way = goal.subtract(position());
        setDeltaMovement(way.scale(0.12).multiply(1, 0.8, 1));
        hasImpulse = true;
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        if (flyTicks % 16 == 0) playSound(SoundEvents.PHANTOM_FLAP, 2.0F, 0.8F);
        if (getY() > target.getY() + 5 && flyTicks % (11 - phase() * 2) == 0) {
            // most of them where the target is going to be, the rest somewhere around it
            Vec3 lead = target.getDeltaMovement().multiply(12, 0, 12), spread = new Vec3(random.nextGaussian() * 1.6, 0, random.nextGaussian() * 1.6);
            Vec3 at = target.position().add(lead).add(spread).subtract(position());
            double fall = Math.sqrt(Math.max(1, -at.y) * 2 / 0.05);
            IceMissile bomb = new IceMissile(this, IceMissile.Kind.BOMB, 0.8F, skill(6)).from(position().subtract(0, 0.9, 0));
            bomb.setDeltaMovement(at.x / fall, 0, at.z / fall);
            level.addFreshEntity(bomb);
            playSound(SoundEvents.SNOWBALL_THROW, 1.5F, 0.5F);
        }
        if (flyTicks <= 0) {
            entityData.set(FLYING, false);
            setNoGravity(false);
            setDeltaMovement(Vec3.ZERO);
            restTicks = REST_TICKS;
        }
        return true;
    }

    // ---------------------------------------------------------------- housekeeping
    private void stopMoves() {
        move = Move.NONE;
        setInvisible(false);
        if (isFlying()) {
            entityData.set(FLYING, false);
            setNoGravity(false);
        }
    }

    /** The world was saved in the middle of something. */
    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (move == Move.NONE && isInvisible()) setInvisible(false);
        if (!isFlying() && isNoGravity()) setNoGravity(false);
    }

    @Override
    protected void onReset(ServerLevel level) {
        stopMoves();
        entityData.set(SECOND, false);
        restTicks = 0;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Second", isSecondLife());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SECOND, tag.getBoolean("Second"));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VINDICATOR_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VINDICATOR_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VINDICATOR_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.7F;
    }
}