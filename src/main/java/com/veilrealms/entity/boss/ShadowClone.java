package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Pandea's illusion. Its hits stack Weakness, which feeds her Pandemic Horror. Never saved; gone when she is. */
public class ShadowClone extends Monster {
    private static final int LIFETIME = 600;
    @Nullable
    private Pandea owner;

    public ShadowClone(EntityType<? extends ShadowClone> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 3).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.MOVEMENT_SPEED, 0.31).add(Attributes.FOLLOW_RANGE, 40);
    }

    void setup(Pandea owner, double health, double damage) {
        this.owner = owner;
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
        setHealth(getMaxHealth());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (tickCount > LIFETIME || owner != null && !owner.isAlive())) vanish();
    }

    void vanish() {
        if (level() instanceof ServerLevel level) level.sendParticles(ModParticles.SMOKE.get(), getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        discard();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && target instanceof LivingEntity living) {
            MobEffectInstance old = living.getEffect(MobEffects.WEAKNESS);
            living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, old == null ? 0 : Math.min(2, old.getAmplifier() + 1)), this);
        }
        return hurt;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}