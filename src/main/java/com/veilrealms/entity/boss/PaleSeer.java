package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Mage who never fights hand to hand: aimed volleys, rings of bolts, and a blink when you get close. */
public class PaleSeer extends RealmBoss {
    public PaleSeer(EntityType<? extends PaleSeer> type, Level level) {
        super(type, level, 90);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected boolean usesMelee() {
        return false;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        getLookControl().setLookAt(target, 30, 30);
        if (distance > 13) getNavigation().moveTo(target, 1.0);
        else getNavigation().stop();

        if (distance < 4 && ready(0, 90 - phase() * 15)) {
            Vec3 center = Vec3.atBottomCenterOf(home() != null ? home() : blockPosition());
            // away from the target, and never onto the stairs of the castle: they come up through the floor
            Vec3 best = null;
            for (int i = 0; i < 12; i++) {
                double a = (i + random.nextDouble()) * Math.PI / 6;
                Vec3 to = center.add(Math.cos(a) * 8, 0, Math.sin(a) * 8);
                BlockPos feet = BlockPos.containing(to);
                boolean open = level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() && !level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty();
                if (open && (best == null || to.distanceToSqr(target.position()) > best.distanceToSqr(target.position()))) best = to;
            }
            if (best != null) blinkTo(level, best);
        } else if (hasLineOfSight(target) && ready(1, 60 - phase() * 10)) {
            volley(level, target, phase(), 12, 5.0F, 1.3F);
        } else if (ready(2, 200 - phase() * 35)) {
            startWindup(20);
            playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 1.6F, 1.2F);
        }
    }

    @Override
    protected void telegraph(ServerLevel level) {
        ring(level, ModParticles.HOLY.get(), 1.6);
    }

    @Override
    protected void release(ServerLevel level) {
        int bolts = 10 + phase() * 2;
        for (int i = 0; i < bolts; i++) {
            double a = i * 2 * Math.PI / bolts;
            bolt(level, new Vec3(Math.cos(a), -0.12, Math.sin(a)), 6.0F, 0.7F);
        }
    }

    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        summon(level, ModEntities.SHADE.get(), phase);
    }
    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.EVOKER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.EVOKER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.EVOKER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 1.3F;
    }
}