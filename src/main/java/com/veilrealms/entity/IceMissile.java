package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.boss.IcyMonkey;
import com.veilrealms.entity.boss.Vech;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import javax.annotation.Nullable;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Everything the bosses of the Frozen Underworld throw. What it does on a hit depends on its kind. */
public class IceMissile extends ThrowableProjectile {
    public enum Kind {
        /** Lands on the ground when it misses, and can be thrown back. */
        BANANA(0.03, 100),
        /** Three hits freeze the victim. */
        CRYSTAL(0, 50),
        /** Vech follows it to whoever it hits. */
        KNIFE(0, 30),
        SNOWBALL(0, 50), ROCK(0, 50),
        /** Bursts where it lands. */
        BOMB(0.05, 120);

        final double gravity;
        final int life;

        Kind(double gravity, int life) {
            this.gravity = gravity;
            this.life = life;
        }
    }

    public static final float MONKEY_DAMAGE = 25;
    private static final double BURST = 2.8;
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(IceMissile.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(IceMissile.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<BlockState> BLOCK = SynchedEntityData.defineId(IceMissile.class, EntityDataSerializers.BLOCK_STATE);

    private float damage = 5, speed, fullSize;
    /** While this is above 0 it is still being lifted or rolled up. */
    private int charge, chargeTime, flown;
    @Nullable
    private LivingEntity aimAt;

    public IceMissile(EntityType<? extends IceMissile> type, Level level) {
        super(type, level);
    }

    public IceMissile(LivingEntity owner, Kind kind, float size, float damage) {
        super(ModEntities.ICE_MISSILE.get(), owner, owner.level());
        this.damage = damage;
        entityData.set(KIND, (byte) kind.ordinal());
        resize(size);
    }

    public IceMissile block(BlockState state) {
        entityData.set(BLOCK, state);
        return this;
    }

    public IceMissile from(Vec3 at) {
        setPos(at.x, at.y, at.z);
        return this;
    }

    /** Sends it off right away. */
    public IceMissile fly(Vec3 direction, float speed) {
        shoot(direction.x, direction.y, direction.z, speed, 0);
        return this;
    }

    /** Keeps it in place for some ticks (rocks rise, snowballs grow), then sends it to where the target is at that moment. */
    public IceMissile hold(LivingEntity target, int ticks, float speed) {
        this.aimAt = target;
        this.charge = this.chargeTime = ticks;
        this.speed = speed;
        this.fullSize = size();
        if (kind() == Kind.SNOWBALL) resize(fullSize * 0.25F);
        return this;
    }

    public Kind kind() {
        return Kind.values()[entityData.get(KIND)];
    }

    public float size() {
        return entityData.get(SIZE);
    }

    public BlockState block() {
        return entityData.get(BLOCK);
    }

    private void resize(float size) {
        entityData.set(SIZE, size);
        refreshDimensions();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0).define(SIZE, 0.5F).define(BLOCK, Blocks.SNOW_BLOCK.defaultBlockState());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SIZE.equals(key)) refreshDimensions();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(size(), size());
    }

    @Override
    protected double getDefaultGravity() {
        return kind().gravity;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    // ---------------------------------------------------------------- flight
    @Override
    public void tick() {
        if (!(level() instanceof ServerLevel server)) {
            super.tick();
            if (kind() == Kind.CRYSTAL || kind() == Kind.KNIFE) level().addParticle(ModParticles.FROST.get(), getX(), getY() + size() / 2, getZ(), 0, 0, 0);
            return;
        }
        Entity owner = getOwner();
        if (charge > 0) {
            baseTick();
            if (owner == null || !owner.isAlive()) {
                discard();
                return;
            }
            charge--;
            float done = 1 - charge / (float) chargeTime;
            if (kind() == Kind.SNOWBALL) resize(fullSize * (0.25F + 0.75F * done));
            else setPos(getX(), getY() + 0.13 * (1 - done), getZ());
            if (charge > 0) return;
            if (aimAt == null || !aimAt.isAlive()) {
                discard();
                return;
            }
            Vec3 aim = aimAt.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
            fly(kind() == Kind.SNOWBALL ? new Vec3(aim.x, 0, aim.z) : aim, speed);
            playSound(kind() == Kind.SNOWBALL ? SoundEvents.SNOW_GOLEM_SHOOT : SoundEvents.WITHER_SHOOT, kind() == Kind.SNOWBALL ? 2 : 0.5F, 0.6F);
            return;
        }
        super.tick();
        if (isRemoved()) return;
        // the flight only tests the middle; big things hit with their whole body
        if (size() > 0.8F) for (Entity e : server.getEntities(this, getBoundingBox(), this::canHitEntity)) {
            onHit(new EntityHitResult(e));
            return;
        }
        if (kind() == Kind.SNOWBALL) burst(server, 3, 0.4);
        if (++flown > kind().life) {
            if (kind() == Kind.BANANA) drop();
            discard();
        }
    }

    /** Monsters never hit each other. */
    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target) && target != getOwner() && !(getOwner() instanceof Enemy && target instanceof Enemy) && !(kind() == Kind.SNOWBALL && getOwner() instanceof Player && !(target instanceof Enemy));
    }

    private DamageSource source() {
        if (getOwner() instanceof Enemy && getOwner() instanceof LivingEntity mob) return damageSources().mobProjectile(this, mob);
        return kind() == Kind.CRYSTAL ? damageSources().indirectMagic(this, getOwner()) : damageSources().thrown(this, getOwner());
    }

    // ---------------------------------------------------------------- impact
    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide || kind() == Kind.BOMB) return;
        Entity victim = result.getEntity();
        boolean hurt = victim.hurt(source(), kind() == Kind.BANANA && victim instanceof IcyMonkey ? MONKEY_DAMAGE : damage);
        if (getOwner() instanceof IcyMonkey monkey && kind() == Kind.BANANA) monkey.bananaLanded(hurt);
        if (!hurt || !(victim instanceof LivingEntity living)) return;
        switch (kind()) {
            case CRYSTAL -> ModEffects.frostbite(living, getOwner());
            case KNIFE -> {
                if (getOwner() instanceof Vech vech) vech.knifeHit(living);
            }
            case SNOWBALL -> {
                Vec3 way = getDeltaMovement().normalize();
                living.push(way.x * 1.2, 0.45, way.z * 1.2);
                living.hurtMarked = true;
            }
            default -> {}
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level().isClientSide || kind() != Kind.BANANA) return;
        drop();
        if (getOwner() instanceof IcyMonkey monkey) monkey.bananaLanded(false);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel server)) return;
        burst(server, kind() == Kind.BANANA ? 4 : size() > 0.8F ? 40 : 12, size() * 0.5);
        switch (kind()) {
            case BANANA -> playSound(SoundEvents.SLIME_BLOCK_BREAK, 0.8F, 1.4F);
            case CRYSTAL, KNIFE -> playSound(SoundEvents.GLASS_BREAK, 0.6F, 1.6F);
            case ROCK -> playSound(SoundEvents.DEEPSLATE_BREAK, 1.5F, 0.7F);
            case SNOWBALL -> playSound(SoundEvents.SNOW_BREAK, 2.5F, 0.5F);
            case BOMB -> {
                playSound(SoundEvents.SNOW_BREAK, 2.0F, 0.7F);
                server.sendParticles(ModParticles.FROST.get(), getX(), getY() + 0.3, getZ(), 25, BURST / 2, 0.3, BURST / 2, 0.05);
                for (LivingEntity e : server.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BURST), e -> canHitEntity(e) && e.distanceTo(this) < BURST + 0.5)) e.hurt(source(), damage);
            }
        }
        discard();
    }

    private void burst(ServerLevel level, int count, double spread) {
        BlockState look = kind() == Kind.CRYSTAL || kind() == Kind.KNIFE ? Blocks.BLUE_ICE.defaultBlockState() : kind() == Kind.BANANA ? Blocks.YELLOW_WOOL.defaultBlockState() : block();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, look), getX(), getY() + size() / 2, getZ(), count, spread, spread, spread, 0.1);
    }

    private void drop() {
        ItemEntity banana = new ItemEntity(level(), getX(), getY() + 0.2, getZ(), ModItems.BANANA.get().getDefaultInstance());
        banana.setPickUpDelay(5);
        banana.lifespan = 600;
        level().addFreshEntity(banana);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Kind", entityData.get(KIND));
        tag.putFloat("Size", size());
        tag.putFloat("Damage", damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(KIND, (byte) Math.floorMod(tag.getByte("Kind"), Kind.values().length));
        if (tag.contains("Size")) resize(tag.getFloat("Size"));
        damage = tag.getFloat("Damage");
    }
}