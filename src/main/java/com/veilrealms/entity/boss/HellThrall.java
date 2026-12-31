package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Servant of Ghastanious. Climbs out of the ground like the dead do; many and weak. Never saved. */
public class HellThrall extends Monster {
    private static final int RISE = 26, LIFE = 900;
    private static final double DEEP = 2.1;
    @Nullable
    private LivingEntity owner;
    private int rising;

    public HellThrall(EntityType<? extends HellThrall> type, Level level) {
        super(type, level);
        xpReward = 1;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 12).add(Attributes.MOVEMENT_SPEED, 0.26).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 40);
    }

    public static void rise(ServerLevel level, @Nullable LivingEntity owner, Vec3 at) {
        HellThrall thrall = ModEntities.HELL_THRALL.get().create(level);
        if (thrall != null) thrall.climb(level, owner, at);
    }

    protected final void climb(ServerLevel level, @Nullable LivingEntity owner, Vec3 at) {
        this.owner = owner;
        rising = RISE;
        noPhysics = true;
        moveTo(at.x, at.y - DEEP, at.z, level.random.nextFloat() * 360, 0);
        if (owner instanceof Mob mob) setTarget(mob.getTarget());
        level.addFreshEntity(this);
        playSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 0.6F, 0.6F);
    }

    public boolean isRising() {
        return rising > 0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel level) {
            if (owner != null && !owner.isAlive() || tickCount > LIFE) {
                level.sendParticles(ModParticles.SMOKE.get(), getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
                discard();
                return;
            }
            if (rising > 0) {
                rising--;
                double top = getY() + DEEP * (rising + 1) / RISE;
                setDeltaMovement(Vec3.ZERO);
                setPos(getX(), getY() + DEEP / RISE, getZ());
                BlockState ground = level.getBlockState(BlockPos.containing(getX(), top - 0.5, getZ()));
                if (!ground.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), top + 0.1, getZ(), 5, 0.3, 0.05, 0.3, 0.1);
                if (rising == 0) noPhysics = false;
            }
        }
        super.tick();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (rising > 0) getNavigation().stop();
    }

    @Override
    public boolean isNoGravity() {
        return rising > 0 || super.isNoGravity();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = rising == 0 && super.doHurtTarget(target);
        if (hurt) burn(target);
        return hurt;
    }

    protected void burn(Entity target) {
        target.igniteForSeconds(2);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.HUSK_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.HUSK_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.HUSK_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.7F;
    }
}
