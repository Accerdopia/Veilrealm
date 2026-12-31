package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Jenivia's young. Thrown as an egg that can still be smashed, then it circles, dives and breathes little flames. Never saved. */
public class BabyDragon extends Monster {
    /** Three seconds to smash an egg. */
    public static final int HATCH = 60;
    private static final int BREATH = 26, DIVE = 34;
    private static final float BITE = 5.5F, FLAME = 1, EGG_WEAKNESS = 4;
    private static final EntityDataAccessor<Boolean> EGG = SynchedEntityData.defineId(BabyDragon.class, EntityDataSerializers.BOOLEAN), BREATHING = SynchedEntityData.defineId(BabyDragon.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private Jenivia mother;
    @Nullable
    private LivingEntity prey;
    private int hatching, untilAttack = 40, diving, breathing, untilChoice;
    private double angle;

    public BabyDragon(EntityType<? extends BabyDragon> type, Level level) {
        super(type, level);
        xpReward = 5;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 80).add(Attributes.ATTACK_DAMAGE, BITE).add(Attributes.FOLLOW_RANGE, 48);
    }

    /** An egg that flies out of her jaws. */
    static void lay(ServerLevel level, Jenivia mother, Vec3 from, Vec3 throwing) {
        BabyDragon baby = ModEntities.BABY_DRAGON.get().create(level);
        if (baby == null) return;
        baby.mother = mother;
        baby.hatching = HATCH;
        baby.entityData.set(EGG, true);
        baby.angle = Math.atan2(throwing.z, throwing.x);
        baby.moveTo(from.x, from.y, from.z, level.random.nextFloat() * 360, 0);
        baby.setDeltaMovement(throwing);
        level.addFreshEntity(baby);
    }

    public boolean isEgg() {
        return entityData.get(EGG);
    }

    public boolean isBreathing() {
        return entityData.get(BREATHING);
    }

    boolean isChildOf(Jenivia boss) {
        return mother == boss;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(EGG, false).define(BREATHING, false);
    }

    /** No goals: everything is steered below. */
    @Override
    protected void registerGoals() {}

    @Override
    public void tick() {
        if (level() instanceof ServerLevel level && mother != null && (!mother.isAlive() || mother.isRemoved())) {
            level.sendParticles(ModParticles.SMOKE.get(), getX(), getY() + 0.5, getZ(), 14, 0.4, 0.4, 0.4, 0.02);
            discard();
            return;
        }
        super.tick();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (hatching > 0) {
            if (hatching % 4 == 0) level.sendParticles(onGround() ? ModParticles.EMBER.get() : ModParticles.MAGMA.get(), getX(), getY() + 0.6, getZ(), 2, 0.3, 0.3, 0.3, 0.01);
            if (hatching % 20 == 0) playSound(SoundEvents.TURTLE_EGG_CRACK, 2, 0.6F);
            if (--hatching == 0) hatch(level);
            return;
        }
        if (!isNoGravity()) setNoGravity(true);
        choosePrey(level);

        if (prey == null) { // around the mother
            stopAttacks();
            LivingEntity center = mother != null ? mother : this;
            fly(around(center, 7, center.getBbHeight() + 1.5), 0.55);
            face(getDeltaMovement());
            return;
        }
        Vec3 chest = prey.getBoundingBox().getCenter();
        if (breathing > 0) breathe(level, chest);
        else if (diving > 0) dive(level, chest);
        else {
            fly(around(prey, 5, 3.2), 0.5);
            face(chest.subtract(position()));
            if (--untilAttack <= 0 && hasLineOfSight(prey)) {
                if (random.nextInt(5) < 3) {
                    diving = DIVE;
                    playSound(SoundEvents.ENDER_DRAGON_GROWL, 1, 2);
                } else {
                    breathing = BREATH;
                    entityData.set(BREATHING, true);
                }
            }
        }
    }

    private void hatch(ServerLevel level) {
        entityData.set(EGG, false);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MAGMA_BLOCK.defaultBlockState()), getX(), getY() + 0.6, getZ(), 40, 0.4, 0.4, 0.4, 0.1);
        level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 0.6, getZ(), 30, 0.3, 0.3, 0.3, 0.08);
        playSound(SoundEvents.TURTLE_EGG_HATCH, 2, 0.6F);
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 1, 2);
        setDeltaMovement(0, 0.5, 0);
    }

    /** Every few seconds somebody else, so that a group shares them. */
    private void choosePrey(ServerLevel level) {
        if (prey != null && prey.isAlive() && !prey.isRemoved() && prey.level() == level && --untilChoice > 0) return;
        List<LivingEntity> foes = mother == null ? List.of() : mother.foes(level, 48);
        prey = foes.isEmpty() ? null : foes.get(random.nextInt(foes.size()));
        untilChoice = 120;
        setTarget(prey);
    }

    private void stopAttacks() {
        diving = 0;
        if (breathing > 0) entityData.set(BREATHING, false);
        breathing = 0;
        untilAttack = Math.max(untilAttack, 15);
    }

    private void rest() {
        stopAttacks();
        untilAttack = 20 + random.nextInt(30);
    }

    private Vec3 around(LivingEntity center, double radius, double high) {
        angle += (getId() % 2 == 0 ? 1 : -1) * 0.05;
        return center.position().add(Math.cos(angle) * radius, high + Math.sin(tickCount * 0.1) * 0.6, Math.sin(angle) * radius);
    }

    private void fly(Vec3 goal, double speed) {
        Vec3 way = goal.subtract(position());
        Vec3 wanted = way.length() < 0.05 ? Vec3.ZERO : way.normalize().scale(Math.min(speed, way.length() * 0.3));
        if (horizontalCollision) wanted = wanted.add(0, 0.4, 0); // over whatever is in the way
        setDeltaMovement(getDeltaMovement().scale(0.7).add(wanted.scale(0.3)));
        hasImpulse = true;
    }

    private void face(Vec3 way) {
        if (way.horizontalDistanceSqr() < 0.0004) return;
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(Mth.rotLerp(0.35F, getYRot(), yaw));
        setYBodyRot(getYRot());
        setYHeadRot(getYRot());
    }

    private float strength(float damage) {
        return mother == null ? damage : mother.skill(damage);
    }

    private void dive(ServerLevel level, Vec3 chest) {
        fly(chest.add(chest.subtract(position()).normalize()), 1.3);
        face(chest.subtract(position()));
        level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 0.5, getZ(), 2, 0.2, 0.2, 0.2, 0);
        diving--;
        if (prey != null && getBoundingBox().inflate(0.35).intersects(prey.getBoundingBox())) {
            if (prey.hurt(damageSources().mobAttack(this), strength(BITE))) {
                if (mother != null) mother.exile().disturb(prey);
                prey.igniteForSeconds(2);
            }
            playSound(SoundEvents.FOX_BITE, 1.5F, 0.7F);
            rest();
        } else if (diving <= 0) rest();
    }

    private void breathe(ServerLevel level, Vec3 chest) {
        Vec3 mouth = getEyePosition(), way = chest.subtract(mouth);
        fly(around(prey, 4, 2), 0.4);
        face(way);
        Vec3 d = way.normalize();
        for (int i = 0; i < 4; i++) level.sendParticles(ModParticles.EMBER.get(), mouth.x + d.x, mouth.y + d.y, mouth.z + d.z, 0, d.x + random.nextGaussian() * 0.12, d.y + random.nextGaussian() * 0.12, d.z + random.nextGaussian() * 0.12, 0.35);
        if (breathing % 8 == 0) {
            playSound(SoundEvents.BLAZE_SHOOT, 0.6F, 1.6F);
            if (way.length() < 7 && hasLineOfSight(prey)) prey.hurt(ModDamage.of(level, ModDamage.HELLFIRE, this), strength(FLAME));
        }
        if (--breathing <= 0) {
            entityData.set(BREATHING, false);
            rest();
        }
    }

    /** The shell breaks easily: smashing eggs is the way to stay ahead of them. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, isEgg() ? amount * EGG_WEAKNESS : amount);
    }

    // ---------------------------------------------------------------- the rest
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isEgg() ? null : SoundEvents.ENDER_DRAGON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isEgg() ? SoundEvents.TURTLE_EGG_CRACK : SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return isEgg() ? SoundEvents.TURTLE_EGG_BREAK : SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6F;
    }

    @Override
    public float getVoicePitch() {
        return 1.8F;
    }
}