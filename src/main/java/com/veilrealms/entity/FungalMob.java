package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The creatures of the Fungal Forest. Poison does nothing to them. */
public abstract class FungalMob extends Monster {
    protected FungalMob(EntityType<? extends FungalMob> type, Level level) {
        super(type, level);
    }

    /** False while a creature is busy with something else than walking up to its target. */
    protected boolean mayMelee() {
        return true;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return mayMelee() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return mayMelee() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !effect.is(MobEffects.POISON) && super.canBeAffected(effect);
    }

    /** The target, and every player who can be hurt. */
    protected final boolean isFoe(LivingEntity e) {
        return e.isAlive() && (e == getTarget() || e instanceof Player p && !p.isCreative() && !p.isSpectator());
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(8) == 0) level().addParticle(ModParticles.SPORE.get(), getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0.02, 0);
    }

    // ---------------------------------------------------------------- Sporeling
    /** Small, quick, never alone. It bursts into a poisonous cloud: strike it from afar, or step back in time. */
    public static class Sporeling extends FungalMob {
        public Sporeling(EntityType<? extends Sporeling> type, Level level) {
            super(type, level);
            xpReward = 5;
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 18).add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 24);
        }

        @Override
        protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.38F));
        }

        @Override
        public void die(DamageSource source) {
            super.die(source);
            if (!(level() instanceof ServerLevel level) || !dead) return;
            AreaEffectCloud cloud = new AreaEffectCloud(level, getX(), getY(), getZ());
            cloud.setOwner(this);
            cloud.setRadius(2.3F);
            cloud.setWaitTime(8);
            cloud.setDuration(70);
            cloud.setRadiusPerTick(-0.012F);
            cloud.addEffect(new MobEffectInstance(MobEffects.POISON, 70));
            level.addFreshEntity(cloud);
            level.sendParticles(ModParticles.SPORE.get(), getX(), getY() + 0.6, getZ(), 40, 0.8, 0.5, 0.8, 0);
            playSound(SoundEvents.PUFFER_FISH_BLOW_OUT, 1.0F, 1.3F);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.FUNGUS_STEP;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.FUNGUS_HIT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.FUNGUS_BREAK;
        }
    }

    // ---------------------------------------------------------------- Dusk Beetle
    /** Its shell turns blades away. When it charges and hits a wall or a mushroom instead of you, it lies on its back. */
    public static class DuskBeetle extends FungalMob {
        public enum State { WALK, AIM, CHARGE, FLIPPED }

        private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(DuskBeetle.class, EntityDataSerializers.INT);
        private static final int AIM = 16, CHARGE = 18, FLIPPED = 70, REST = 90;
        private static final double SPEED = 0.85, NEAR = 4, FAR = 14;

        private int timer, rest = 30;
        private Vec3 heading = Vec3.ZERO;

        public DuskBeetle(EntityType<? extends DuskBeetle> type, Level level) {
            super(type, level);
            xpReward = 12;
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 46).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 14)
                    .add(Attributes.ATTACK_KNOCKBACK, 1.2).add(Attributes.KNOCKBACK_RESISTANCE, 0.7).add(Attributes.FOLLOW_RANGE, 24);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(STATE, 0);
        }

        public State state() {
            return State.values()[entityData.get(STATE)];
        }

        private void enter(State state, int ticks) {
            entityData.set(STATE, state.ordinal());
            timer = ticks;
            getNavigation().stop();
        }

        @Override
        protected boolean mayMelee() {
            return state() == State.WALK;
        }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            LivingEntity target = getTarget();
            timer--;
            switch (state()) {
                case WALK -> {
                    if (--rest > 0 || target == null || !onGround()) return;
                    double far = distanceTo(target);
                    if (far < NEAR || far > FAR || Math.abs(target.getY() - getY()) > 2 || !hasLineOfSight(target)) return;
                    enter(State.AIM, AIM);
                    playSound(SoundEvents.SPIDER_AMBIENT, 1.2F, 0.5F);
                }
                case AIM -> {
                    if (target != null) {
                        getLookControl().setLookAt(target, 60, 30);
                        heading = target.position().subtract(position()).multiply(1, 0, 1).normalize();
                        face();
                    }
                    if (timer <= 0) enter(State.CHARGE, CHARGE);
                }
                case CHARGE -> charge();
                case FLIPPED -> {
                    if (timer <= 0) enter(State.WALK, 0);
                }
            }
        }

        private void face() {
            setYRot((float) Math.toDegrees(Math.atan2(-heading.x, heading.z)));
            yBodyRot = yHeadRot = getYRot();
        }

        private void charge() {
            if (horizontalCollision && timer < CHARGE - 2) {
                enter(State.FLIPPED, FLIPPED);
                rest = REST;
                setDeltaMovement(heading.scale(-0.3).add(0, 0.35, 0));
                playSound(SoundEvents.SHIELD_BLOCK, 1.3F, 0.6F);
                return;
            }
            face();
            setDeltaMovement(heading.x * SPEED, getDeltaMovement().y, heading.z * SPEED);
            for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.5, 0.2, 0.5), this::isFoe)) {
                if (!doHurtTarget(victim)) continue;
                victim.push(heading.x * 0.6, 0.35, heading.z * 0.6);
                victim.hurtMarked = true;
                timer = 0;
            }
            if (timer <= 0) {
                enter(State.WALK, 0);
                rest = REST;
            }
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            return super.hurt(source, state() == State.FLIPPED ? amount * 2 : amount);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.SILVERFISH_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return state() == State.FLIPPED ? SoundEvents.SPIDER_HURT : SoundEvents.TURTLE_EGG_CRACK;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.SPIDER_DEATH;
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 0.6F;
        }
    }

    // ---------------------------------------------------------------- Myconid
    /** Tall, slow and strong. Rings of spores mark where the ground will burst a moment later. */
    public static class Myconid extends FungalMob {
        private static final int EVERY = 110, WARNING = 26;
        private static final double BURST = 3;

        private int wait = 50;
        @Nullable
        private Vec3 spot;

        public Myconid(EntityType<? extends Myconid> type, Level level) {
            super(type, level);
            xpReward = 30;
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 110).add(Attributes.MOVEMENT_SPEED, 0.22).add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.ARMOR, 4)
                    .add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.STEP_HEIGHT, 1.1);
        }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            ServerLevel level = (ServerLevel) level();
            LivingEntity target = getTarget();
            if (spot == null) {
                if (--wait > 0 || target == null || distanceTo(target) > 14 || !hasLineOfSight(target)) return;
                spot = target.position();
                wait = WARNING;
                playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.0F, 0.5F);
                return;
            }
            for (int i = 0; i < 8; i++) {
                double a = random.nextDouble() * 2 * Math.PI;
                level.sendParticles(ModParticles.VENOM.get(), spot.x + Math.cos(a) * BURST, spot.y + 0.2, spot.z + Math.sin(a) * BURST, 1, 0, 0, 0, 0);
            }
            if (--wait > 0) return;
            Vec3 at = spot;
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(BURST, 1.5, BURST), this::isFoe)) {
                if (victim.position().subtract(at).horizontalDistance() > BURST || !victim.hurt(damageSources().mobAttack(this), 7)) continue;
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, 100), this);
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
            }
            level.sendParticles(ModParticles.VENOM.get(), at.x, at.y + 0.5, at.z, 90, BURST / 2, 0.8, BURST / 2, 0.05);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PUFFER_FISH_BLOW_UP, getSoundSource(), 1.6F, 0.5F);
            spot = null;
            wait = EVERY;
        }

        @Override
        public boolean doHurtTarget(Entity target) {
            boolean hurt = super.doHurtTarget(target);
            if (hurt && target instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.POISON, 60), this);
            return hurt;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.HOGLIN_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.WART_BLOCK_HIT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.HOGLIN_DEATH;
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 0.5F;
        }
    }
}