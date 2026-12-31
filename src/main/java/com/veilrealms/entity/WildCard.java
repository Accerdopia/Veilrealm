package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The Magician's cards. Their colour shows what they do: red bursts, yellow stuns, green heals him. Never saved. */
public class WildCard extends ThrowableProjectile {
    public enum Suit {
        DAMAGE(0xFF3A3A), STUN(0xFFD84A), HEAL(0x5CFF7A);

        public final int color;

        Suit(int color) {
            this.color = color;
        }
    }

    public static final int STUN_TICKS = 40;
    public static final float HEAL_SHARE = 0.1F;
    public static final double BURST = 4;
    /** Nobody is stunned again right after a stun, or five cards could hold a player for the whole fight. */
    private static final int STUN_PAUSE = 70, LIFE = 60;
    private static final String STUNNED = "veilrealms:spellbound";
    private static final EntityDataAccessor<Byte> SUIT = SynchedEntityData.defineId(WildCard.class, EntityDataSerializers.BYTE);
    private float damage;

    public WildCard(EntityType<? extends WildCard> type, Level level) {
        super(type, level);
    }

    /** @param damage of the red card; the others only scratch */
    public WildCard(LivingEntity owner, Suit suit, float damage, Vec3 from, Vec3 direction, float speed) {
        super(ModEntities.WILD_CARD.get(), owner, owner.level());
        this.damage = damage;
        entityData.set(SUIT, (byte) suit.ordinal());
        setPos(from.x, from.y, from.z);
        shoot(direction.x, direction.y, direction.z, speed, 0);
    }

    public Suit suit() {
        return Suit.values()[entityData.get(SUIT)];
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SUIT, (byte) 0);
    }

    @Override
    protected double getDefaultGravity() {
        return 0;
    }

    @Override
    public void tick() {
        if (level().isClientSide) {
            if (tickCount % 2 == 0) level().addParticle(ModParticles.SHADE.get(), getX(), getY() + 0.2, getZ(), 0, 0, 0);
        } else if (getOwner() == null || !getOwner().isAlive() || tickCount > LIFE) {
            discard();
            return;
        }
        super.tick();
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && target instanceof LivingEntity e && getOwner() instanceof LivingEntity owner && MagicCircle.isEnemy(owner, e);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!(level() instanceof ServerLevel level) || suit() == Suit.DAMAGE || !(result.getEntity() instanceof LivingEntity victim) || !(getOwner() instanceof LivingEntity owner)) return;
        victim.invulnerableTime = 0;
        victim.hurt(damageSources().indirectMagic(this, owner), damage / 3);
        if (suit() == Suit.HEAL) {
            owner.heal(owner.getMaxHealth() * HEAL_SHARE);
            if (owner instanceof com.veilrealms.entity.boss.Magician magician) magician.onHealed();
            level.sendParticles(ParticleTypes.HEART, owner.getX(), owner.getY() + 2, owner.getZ(), 12, 0.6, 0.6, 0.6, 0);
            owner.playSound(SoundEvents.PLAYER_LEVELUP, 1.5F, 1.6F);
            return;
        }
        long now = level.getGameTime();
        if (now < victim.getPersistentData().getLong(STUNNED)) return;
        victim.getPersistentData().putLong(STUNNED, now + STUN_TICKS + STUN_PAUSE);
        victim.addEffect(new MobEffectInstance(ModEffects.SPELLBOUND, STUN_TICKS), owner);
        level.sendParticles(ModParticles.SHADE.get(), victim.getX(), victim.getY() + 1.2, victim.getZ(), 40, 0.4, 0.7, 0.4, 0.4);
        playSound(SoundEvents.BELL_BLOCK, 1.5F, 1.7F);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel level)) return;
        if (suit() == Suit.DAMAGE && getOwner() instanceof LivingEntity owner) {
            level.sendParticles(ModParticles.BLAST.get(), getX(), getY(), getZ(), 5, 1, 0.6, 1, 0);
            level.sendParticles(ModParticles.SPORE.get(), getX(), getY(), getZ(), 40, 1.6, 1, 1.6, 0.1);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.3F);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BURST), e -> e != owner && e.isAlive() && MagicCircle.isEnemy(owner, e))) {
                if (e.getBoundingBox().getCenter().distanceTo(position()) > BURST + 0.6) continue;
                e.invulnerableTime = 0;
                e.hurt(ModDamage.of(level, ModDamage.SHADOW, owner), damage);
            }
        }
        discard();
    }
}
