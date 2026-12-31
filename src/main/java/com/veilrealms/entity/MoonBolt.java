package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import java.util.List;
import com.veilrealms.magic.SpellShow;
import com.veilrealms.magic.Mastery;
import com.veilrealms.magic.Spell;
import com.veilrealms.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Straight-flying magic projectile shared by the staff and the Hollow King. */
public class MoonBolt extends ThrowableProjectile {
    private static final EntityDataAccessor<Byte> RANK = SynchedEntityData.defineId(MoonBolt.class, EntityDataSerializers.BYTE);
    private static final int LIFETIME = 80;
    private float damage = 6.0F;
    /** Practice for the caster of the spell, and the size of the burst of its last form. */
    private boolean teaches;
    private double burst;

    public MoonBolt(EntityType<? extends MoonBolt> type, Level level) {
        super(type, level);
    }

    public MoonBolt(Level level, LivingEntity owner, float damage) {
        super(ModEntities.MOON_BOLT.get(), owner, level);
        this.damage = damage;
    }

    public MoonBolt fromSpell(boolean teaches, double burst, Mastery rank) {
        entityData.set(RANK, (byte) rank.ordinal());
        this.teaches = teaches;
        this.burst = burst;
        return this;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(RANK, (byte) 0);
    }

    /** How richly it is drawn; 0 for those of monsters. */
    public int rank() {
        return entityData.get(RANK);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.0;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(ModParticles.HOLY.get(), getX(), getY() + 0.2, getZ(), 0, 0, 0);
        } else if (tickCount > LIFETIME) {
            discard();
        }
    }

    /** Monsters never hit each other with bolts. */
    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && !(getOwner() instanceof Enemy && target instanceof Enemy);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide) return;
        DamageSource source = getOwner() instanceof Enemy && getOwner() instanceof LivingEntity mob
                ? damageSources().mobProjectile(this, mob) : damageSources().indirectMagic(this, getOwner());
        if (result.getEntity().hurt(source, damage) && teaches && getOwner() instanceof ServerPlayer player) Mastery.practise(player, Spell.MOON_BOLT, Mastery.worth(player, result.getEntity()));
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ModParticles.HOLY.get(), getX(), getY(), getZ(), burst > 0 ? 40 : 10, 0.1, 0.1, 0.1, burst > 0 ? 0.25 : 0.08);
            if (burst > 0 && getOwner() instanceof ServerPlayer player) {
                Entity struck = result instanceof EntityHitResult direct ? direct.getEntity() : null;
                // where it hit: the bolt itself is still a step behind
                for (LivingEntity e : Spell.foes(server, player, new AABB(result.getLocation(), result.getLocation()).inflate(burst))) if (e != struck) e.hurt(damageSources().indirectMagic(this, player), damage / 2);
            }
            if (rank() > 0) SpellShow.of(SpellShow.STRIKE, Spell.MOON_BOLT, Mastery.values()[rank()], getId(), result.getLocation(), getDeltaMovement().normalize(), List.of()).send(server);
            playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 0.8F, 1.4F);
            discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.getFloat("Damage");
    }
}