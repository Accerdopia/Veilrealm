package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEntities;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What the bosses of the Sky Islands shoot. Never saved. */
public class SkyMissile extends ThrowableProjectile {
    public enum Kind {
        /** Bursts on contact or at the end of its way. */
        ORB(45, 2.6),
        /** Goes through its victims and bursts at the first wall. */
        SPEAR(32, 2.4),
        FIREBALL(40, 0),
        /** Harmless until its owner sets all of them off. */
        FEATHER(200, 0),
        /** A crescent as wide as a door that goes through everybody. */
        QI(32, 0),
        /** What the heads of the Hydra spit: poison that stays on the ground, and ice that makes slow. */
        VENOM(60, 1.6), FROST(60, 1.6),
        /** A small star of Astra. */
        STAR(70, 1.3),
        /** Only the look of the Void Lance: goes through everything. */
        LANCE(9, 0),
        /** A feather of the Nightwing Blade: straight ahead into the first monster. */
        PLUME(24, 0);

        final int life;
        final double burst;

        Kind(int life, double burst) {
            this.life = life;
            this.burst = burst;
        }
    }

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(SkyMissile.class, EntityDataSerializers.BYTE);
    private final Set<Integer> pierced = new HashSet<>();
    private float damage;
    @Nullable
    private LivingEntity followed;
    private double turning;
    private boolean halted;

    public SkyMissile(EntityType<? extends SkyMissile> type, Level level) {
        super(type, level);
    }

    public SkyMissile(LivingEntity owner, Kind kind, float damage, Vec3 from, Vec3 direction, float speed) {
        super(ModEntities.SKY_MISSILE.get(), owner, owner.level());
        this.damage = damage;
        entityData.set(KIND, (byte) kind.ordinal());
        setPos(from.x, from.y, from.z);
        shoot(direction.x, direction.y, direction.z, speed, 0);
    }

    /** Bends its way towards the victim, by this share of its speed in every tick. */
    public SkyMissile follow(LivingEntity victim, double turning) {
        this.followed = victim;
        this.turning = turning;
        return this;
    }

    public Kind kind() {
        return Kind.values()[entityData.get(KIND)];
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0);
    }

    @Override
    protected double getDefaultGravity() {
        return 0;
    }

    /** Feathers stand still in the air for a moment before they burst. */
    public void halt() {
        halted = true;
        setDeltaMovement(Vec3.ZERO);
        hasImpulse = true;
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel level) {
            if (getOwner() == null || !getOwner().isAlive()) {
                discard();
                return;
            }
            if (tickCount > kind().life) {
                burst(level);
                return;
            }
            if (followed != null && followed.isAlive() && !halted) {
                Vec3 speed = getDeltaMovement(), way = followed.getBoundingBox().getCenter().subtract(position());
                if (way.length() > 1.2) setDeltaMovement(speed.lerp(way.normalize().scale(speed.length()), turning).normalize().scale(speed.length()));
                hasImpulse = true;
            }
        } else {
            var particle = switch (kind()) {
                case ORB -> ModParticles.SHADE.get();
                case SPEAR -> ModParticles.HOLY.get();
                case FIREBALL -> ModParticles.EMBER.get();
                case FEATHER, QI, STAR, LANCE, PLUME -> null;
                case VENOM -> ModParticles.VENOM.get();
                case FROST -> ModParticles.FROST.get();
            };
            if (particle != null && tickCount % 2 == 0) level().addParticle(particle, getX(), getY() + 0.2, getZ(), 0, 0, 0);
        }
        super.tick();
        if (kind() == Kind.QI && !level().isClientSide && !isRemoved()) for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(1.5, 0.4, 1.5), this::canHitEntity)) strike(e);
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return kind() != Kind.FEATHER && kind() != Kind.LANCE && super.canHitEntity(target) && !pierced.contains(target.getId()) && target instanceof LivingEntity e && getOwner() instanceof LivingEntity owner && (e == followed || MagicCircle.isEnemy(owner, e));
    }

    private DamageSource source() {
        if (kind() == Kind.FIREBALL && getOwner() instanceof LivingEntity owner) return damageSources().mobProjectile(this, owner);
        return kind() == Kind.ORB ? ModDamage.of(level(), ModDamage.SHADOW, getOwner()) : damageSources().indirectMagic(this, getOwner());
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide || kind() == Kind.ORB || kind() == Kind.VENOM || kind() == Kind.FROST || kind() == Kind.STAR) return; // the burst does it
        strike(result.getEntity());
    }

    private void strike(Entity victim) {
        victim.invulnerableTime = 0;
        victim.hurt(source(), damage);
        if (kind() == Kind.FIREBALL) victim.igniteForSeconds(3);
        pierced.add(victim.getId());
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel level) || kind() == Kind.FEATHER) return;
        if ((kind() == Kind.SPEAR || kind() == Kind.QI) && result.getType() == HitResult.Type.ENTITY) return;
        burst(level);
    }

    private void burst(ServerLevel level) {
        switch (kind()) {
            case ORB, SPEAR, STAR -> {
                if (kind() == Kind.STAR) level.sendParticles(ModParticles.FLARE.get(), getX(), getY(), getZ(), 2, 0.2, 0.2, 0.2, 0);
                else {
                    level.sendParticles(kind() == Kind.ORB ? ModParticles.SHADE.get() : ModParticles.HOLY.get(), getX(), getY(), getZ(), 25, 0.6, 0.6, 0.6, 0.15);
                    level.sendParticles(ModParticles.BLAST.get(), getX(), getY(), getZ(), 1, 0, 0, 0, 0);
                }
                playSound(SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 1.6F);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(kind().burst), this::canHitEntity)) {
                    if (e.getBoundingBox().getCenter().distanceTo(position()) > kind().burst + 0.6) continue;
                    e.invulnerableTime = 0;
                    e.hurt(source(), damage);
                }
            }
            case VENOM, FROST -> {
                boolean venom = kind() == Kind.VENOM;
                level.sendParticles(venom ? ModParticles.VENOM.get() : ModParticles.FROST.get(), getX(), getY(), getZ(), 30, 0.6, 0.4, 0.6, 0.08);
                playSound(venom ? SoundEvents.SLIME_BLOCK_BREAK : SoundEvents.GLASS_BREAK, 1.2F, 0.7F);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(kind().burst), this::canHitEntity)) {
                    e.invulnerableTime = 0;
                    e.hurt(source(), damage);
                    if (!venom) e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 50, 1), getOwner());
                }
                if (venom && getOwner() instanceof LivingEntity owner) {
                    var floor = level.clip(new net.minecraft.world.level.ClipContext(position().add(0, 0.5, 0), position().add(0, -6, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
                    if (floor.getType() != HitResult.Type.MISS) MagicCircle.place(level, owner, MagicCircle.Kind.TOXIC, floor.getLocation(), 1.7, 14, damage * 0.3F).lasting(90);
                }
            }
            case LANCE -> {}
            case FIREBALL -> level.sendParticles(ModParticles.MAGMA.get(), getX(), getY(), getZ(), 3, 0.1, 0.1, 0.1, 0);
            case QI -> level.sendParticles(ModParticles.GOLD.get(), getX(), getY(), getZ(), 20, 0.8, 0.2, 0.8, 0.2);
            case FEATHER, PLUME -> level.sendParticles(ModParticles.DUSK.get(), getX(), getY(), getZ(), 4, 0.1, 0.1, 0.1, 0.05);
        }
        discard();
    }
}
