package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Servant of the Dark Angel. Cares about nothing but the sanctuary it was sent to, and is gone when that is decided. Never saved. */
public class FallenOne extends HellThrall {
    @Nullable
    private Sanctuary aim;

    public FallenOne(EntityType<? extends FallenOne> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 16).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 48);
    }

    static void send(ServerLevel level, DarkAngel owner, Sanctuary aim, Vec3 at) {
        FallenOne servant = ModEntities.FALLEN_ONE.get().create(level);
        if (servant == null) return;
        servant.aim = aim;
        servant.climb(level, owner, at);
        servant.setTarget(aim);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (aim != null && aim.isAlive() && aim.state() == Sanctuary.State.ATTACKED) {
            if (getTarget() != aim) setTarget(aim);
            return;
        }
        ((ServerLevel) level()).sendParticles(ModParticles.SMOKE.get(), getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        discard();
    }

    @Override
    protected void burn(Entity target) {}
}