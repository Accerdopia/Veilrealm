package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The creatures of the Frozen Underworld. Whatever they hit starts to freeze. */
public abstract class FrozenMob extends Monster {
    protected FrozenMob(EntityType<? extends FrozenMob> type, Level level) {
        super(type, level);
    }

    protected abstract void addAttackGoal();

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        addAttackGoal();
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Never beyond the point where the cold itself starts to hurt for longer than a few seconds. */
    protected static void chill(LivingEntity victim, int ticks) {
        if (victim.canFreeze()) victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 60, victim.getTicksFrozen() + ticks));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && target instanceof LivingEntity living) chill(living, 90);
        return hurt;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && random.nextInt(6) == 0) level().addParticle(ModParticles.FROST.get(), getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, -0.02, 0);
    }

    /** A warrior the ice did not let go: quick on its feet, hits hard. */
    public static class Rimebound extends FrozenMob {
        public Rimebound(EntityType<? extends Rimebound> type, Level level) {
            super(type, level);
            xpReward = 8;
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 36).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ATTACK_DAMAGE, 7)
                    .add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, 24);
        }

        @Override
        protected void addAttackGoal() {
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.STRAY_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.PLAYER_HURT_FREEZE;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.GLASS_BREAK;
        }
    }

    /** A lost soul that keeps its distance and throws bolts. */
    public static class FrostWraith extends FrozenMob implements RangedAttackMob {
        public FrostWraith(EntityType<? extends FrostWraith> type, Level level) {
            super(type, level);
            xpReward = 8;
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.ATTACK_DAMAGE, 5)
                    .add(Attributes.FOLLOW_RANGE, 26);
        }

        @Override
        protected void addAttackGoal() {
            goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0, 45, 15.0F));
        }

        @Override
        public void performRangedAttack(LivingEntity target, float power) {
            MoonBolt bolt = new MoonBolt(level(), this, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
            Vec3 aim = target.getEyePosition().subtract(0, 0.3, 0).subtract(bolt.position());
            bolt.shoot(aim.x, aim.y, aim.z, 0.9F, 2.0F);
            level().addFreshEntity(bolt);
            playSound(SoundEvents.POWDER_SNOW_BREAK, 1.5F, 0.7F);
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }

        @Override
        public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
            return false;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.VEX_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.VEX_DEATH;
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 0.5F;
        }
    }

    /** Rare and slow. Its blows shake the ground around the victim, so a group should not stand together. */
    public static class FrostGiant extends FrozenMob {
        private static final double SHOCK = 3.5;

        public FrostGiant(EntityType<? extends FrostGiant> type, Level level) {
            super(type, level);
            xpReward = 40;
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.MOVEMENT_SPEED, 0.23).add(Attributes.ATTACK_DAMAGE, 13)
                    .add(Attributes.ATTACK_KNOCKBACK, 1.0).add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.FOLLOW_RANGE, 22).add(Attributes.STEP_HEIGHT, 1.1);
        }

        @Override
        protected void addAttackGoal() {
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        }

        @Override
        public boolean doHurtTarget(Entity target) {
            boolean hurt = super.doHurtTarget(target);
            if (!(level() instanceof ServerLevel server)) return hurt;
            for (Player player : server.getEntitiesOfClass(Player.class, target.getBoundingBox().inflate(SHOCK, 1, SHOCK))) {
                if (player == target || player.isCreative() || player.isSpectator()) continue;
                if (player.hurt(damageSources().mobAttack(this), 5)) chill(player, 90);
            }
            server.sendParticles(ModParticles.FROST.get(), target.getX(), target.getY() + 0.2, target.getZ(), 40, SHOCK / 2, 0.2, SHOCK / 2, 0.05);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 0.6F);
            return hurt;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.RAVAGER_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.RAVAGER_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.RAVAGER_DEATH;
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 0.7F;
        }
    }
}

