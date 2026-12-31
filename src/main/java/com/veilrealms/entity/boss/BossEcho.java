package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A copy of a boss. Armageddon's copies charge like he does; what the Dark Angel leaves behind only looks like it. Never saved. */
public class BossEcho extends Monster {
    public static final int INFERNO_LIFE = 100, AFTERIMAGE_LIFE = 24;
    private static final int AIM = 14, PAUSE = 12;
    private static final EntityDataAccessor<Boolean> INFERNO = SynchedEntityData.defineId(BossEcho.class, EntityDataSerializers.BOOLEAN);
    private final Set<Integer> struck = new HashSet<>();
    @Nullable
    private LivingEntity owner;
    private float damage;
    private int step;
    private Vec3 way = Vec3.ZERO;

    public BossEcho(EntityType<? extends BossEcho> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.1);
    }

    /** With damage it is one of Armageddon's, without only an afterimage. */
    static BossEcho leave(ServerLevel level, RealmBoss owner, Vec3 at, float damage) {
        BossEcho echo = ModEntities.BOSS_ECHO.get().create(level);
        if (echo == null) return null;
        echo.owner = owner;
        echo.damage = damage;
        echo.step = level.random.nextInt(10);
        echo.entityData.set(INFERNO, damage > 0);
        echo.moveTo(at.x, at.y, at.z, owner.getYRot(), 0);
        echo.setYBodyRot(owner.getYRot());
        echo.setYHeadRot(owner.getYRot());
        echo.setTarget(owner.getTarget());
        if (damage > 0) echo.setItemSlot(EquipmentSlot.MAINHAND, Ghastanious.dagger());
        level.addFreshEntity(echo);
        return echo;
    }

    public boolean isInferno() {
        return entityData.get(INFERNO);
    }

    public int life() {
        return isInferno() ? INFERNO_LIFE : AFTERIMAGE_LIFE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(INFERNO, false);
    }

    @Override
    protected void registerGoals() {}

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (owner == null || !owner.isAlive() || tickCount >= life()) {
            vanish(level);
            return;
        }
        LivingEntity target = getTarget();
        if (!isInferno() || target == null || !target.isAlive()) return;
        if (++step < AIM) {
            way = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            Ghastanious.face(this, way);
            setDeltaMovement(0, getDeltaMovement().y, 0);
        } else if (step < AIM + Ghastanious.CHARGE) {
            if (step == AIM) struck.clear();
            if (!Ghastanious.charge(level, this, way, damage, struck, step)) step = AIM + Ghastanious.CHARGE;
        } else {
            setDeltaMovement(getDeltaMovement().multiply(0.5, 1, 0.5));
            if (step > AIM + Ghastanious.CHARGE + PAUSE) step = 0;
        }
    }

    private void vanish(ServerLevel level) {
        level.sendParticles(isInferno() ? ModParticles.EMBER.get() : ModParticles.DUSK.get(), getX(), getY() + 1, getZ(), 20, 0.3, 0.7, 0.3, 0.05);
        discard();
    }

    /** An afterimage cannot be hit. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return !isInferno() || super.isInvulnerableTo(source);
    }

    @Override
    public boolean isPickable() {
        return isInferno() && super.isPickable();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
