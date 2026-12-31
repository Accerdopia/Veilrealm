package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A thorn of ice that shoots out of the ground, hurts once and slows by 40%. Never saved. */
public class IceSpike extends Entity {
    public static final int LENGTH = 5;
    private static final int STAY = 26, SLOW_TICKS = 80;
    private static final EntityDataAccessor<Integer> DELAY = SynchedEntityData.defineId(IceSpike.class, EntityDataSerializers.INT);

    @Nullable
    private LivingEntity owner;
    private float damage;

    public IceSpike(EntityType<? extends IceSpike> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** A row of thorns from the caster's feet, five blocks long. */
    public static void line(ServerLevel level, LivingEntity owner, Vec3 direction, float damage, int delay) {
        Vec3 way = new Vec3(direction.x, 0, direction.z).normalize();
        for (int i = 1; i <= LENGTH; i++) {
            double x = owner.getX() + way.x * i, z = owner.getZ() + way.z * i;
            BlockPos.MutableBlockPos p = BlockPos.containing(x, owner.getY() + 1.5, z).mutable();
            for (int down = 0; down < 5; down++, p.move(0, -1, 0)) {
                if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty() || level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) continue;
                IceSpike spike = new IceSpike(ModEntities.ICE_SPIKE.get(), level);
                spike.owner = owner;
                spike.damage = damage;
                spike.entityData.set(DELAY, delay + i * 2);
                spike.moveTo(x, p.getY(), z, level.random.nextFloat() * 360, 0);
                level.addFreshEntity(spike);
                break;
            }
        }
    }

    /** How far it has come out of the ground, 0 to 1. */
    public float height(float partialTick) {
        float age = tickCount + partialTick - entityData.get(DELAY);
        return Mth.clamp(age < STAY - 6 ? age / 3 : (STAY - age) / 6, 0, 1);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        int age = tickCount - entityData.get(DELAY);
        if (age < 0) level.sendParticles(ModParticles.FROST.get(), getX(), getY() + 0.1, getZ(), 1, 0.3, 0, 0.3, 0);
        if (age == 1) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), getX(), getY() + 0.3, getZ(), 10, 0.3, 0.2, 0.3, 0.1);
            playSound(SoundEvents.GLASS_PLACE, 1, 0.6F);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.3, 0, 0.3), this::canHurt)) {
                if (e.hurt(damageSources().indirectMagic(this, owner), damage)) e.addEffect(new MobEffectInstance(ModEffects.RIME_GRIP, SLOW_TICKS), owner);
            }
        }
        if (age > STAY) discard();
    }

    /** Monsters spare each other; players spare everything that is not after them. */
    private boolean canHurt(LivingEntity e) {
        if (e == owner || !e.isAlive()) return false;
        if (owner instanceof Enemy) return !(e instanceof Enemy);
        return e instanceof Enemy || e instanceof Mob mob && mob.getTarget() == owner;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DELAY, 0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}