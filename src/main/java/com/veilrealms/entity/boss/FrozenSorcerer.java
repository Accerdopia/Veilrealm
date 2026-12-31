package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.IceMissile;
import com.veilrealms.entity.IceSpike;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Master of the Icy Scythe: crystals from afar, spikes up close, a tornado and walls of ice to hide behind. */
public class FrozenSorcerer extends RealmBoss {
    public static final int GHOSTS = 10, BARRIERS = 5, BARRIER_TICKS = 200;
    private static final int CRYSTAL = 0, SPIKES = 1, TORNADO = 2, BARRIER = 3, TORNADO_TICKS = 120;
    private static final double TORNADO_RADIUS = 5.5, HALL = 17;
    private static final float WALL_HEALTH = 25;
    private static final EntityDataAccessor<Integer> WALLS = SynchedEntityData.defineId(FrozenSorcerer.class, EntityDataSerializers.INT);

    private final List<FrostGhost> ghosts = new ArrayList<>();
    private int tornadoTicks, barrierTicks;
    private float wallHealth;
    private boolean nightmare;

    public FrozenSorcerer(EntityType<? extends FrozenSorcerer> type, Level level) {
        super(type, level, 120);
        setItemSlot(EquipmentSlot.MAINHAND, ModItems.ICY_SCYTHE.get().getDefaultInstance());
        setDropChance(EquipmentSlot.MAINHAND, 0); // the loot table gives a new one
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 750).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 5).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 44).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WALLS, 0);
    }

    public int walls() {
        return entityData.get(WALLS);
    }

    public boolean isTornadoUp() {
        return tornadoTicks > 0;
    }

    @Override
    protected boolean usesMelee() {
        return false;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        getLookControl().setLookAt(target, 30, 30);
        if (distance > 13 || !hasLineOfSight(target)) {
            getNavigation().moveTo(target, 1.0);
        } else if (distance < 6 && getNavigation().isDone()) {
            Vec3 away = position().add(position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(6));
            if (home() != null) {
                // never out of his hall: with his back to the wall he runs to its other side
                Vec3 middle = Vec3.atBottomCenterOf(home());
                if (away.distanceTo(middle) > HALL) away = middle.add(middle.subtract(target.position()).multiply(1, 0, 1).normalize().scale(HALL * 0.6));
            }
            getNavigation().moveTo(away.x, away.y, away.z, 1.1);
        } else if (distance > 7) {
            getNavigation().stop();
        }

        if (!nightmare && getHealth() < getMaxHealth() / 2) {
            nightmare = true;
            startWindup(40);
            playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 3.0F, 0.6F);
        } else if (walls() == 0 && ready(BARRIER, 560 - phase() * 40)) {
            entityData.set(WALLS, BARRIERS);
            barrierTicks = BARRIER_TICKS;
            wallHealth = WALL_HEALTH * healthFactor();
            playSound(SoundEvents.GLASS_PLACE, 3.0F, 0.5F);
        } else if (distance < 5.5 && ready(SPIKES, 80)) {
            Vec3 way = target.position().subtract(position());
            for (int side = -1; side <= 1; side++) IceSpike.line(level, this, way.yRot(side * 0.45F), skill(7), 6);
            swing(InteractionHand.MAIN_HAND);
        } else if (distance < 7 && ready(TORNADO, 360)) {
            tornadoTicks = TORNADO_TICKS;
            playSound(SoundEvents.BREEZE_IDLE_GROUND, 3.0F, 0.6F);
        } else if (hasLineOfSight(target) && ready(CRYSTAL, 34 - phase() * 5)) {
            Vec3 hand = getEyePosition().subtract(0, 0.3, 0), aim = target.getBoundingBox().getCenter().subtract(hand);
            for (int i = 0; i < phase(); i++) {
                level.addFreshEntity(new IceMissile(this, IceMissile.Kind.CRYSTAL, 0.5F, skill(5)).from(hand).fly(aim.yRot((i - (phase() - 1) / 2F) * 0.22F), 1.3F));
            }
            swing(InteractionHand.MAIN_HAND);
            playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 2.0F, 1.6F);
        }
    }

    // ---------------------------------------------------------------- Frozen Nightmare: only once in a fight
    @Override
    protected void telegraph(ServerLevel level) {
        for (int i = 0; i < GHOSTS; i++) {
            Vec3 p = ghostSpot(level, i);
            level.sendParticles(ModParticles.SOULFIRE.get(), p.x, p.y + 0.2, p.z, 1, 0.2, 0.3, 0.2, 0.01);
        }
    }

    private Vec3 ghostSpot(ServerLevel level, int i) {
        double a = i * 2 * Math.PI / GHOSTS;
        Vec3 p = ground(level, getX() + Math.cos(a) * 5, getY(), getZ() + Math.sin(a) * 5);
        return Math.abs(p.y - getY()) < 3 ? p : position();
    }

    @Override
    protected void release(ServerLevel level) {
        for (int i = 0; i < GHOSTS; i++) {
            FrostGhost ghost = ModEntities.FROST_GHOST.get().create(level);
            if (ghost == null) continue;
            Vec3 p = ghostSpot(level, i);
            ghost.moveTo(p.x, p.y, p.z, getYRot(), 0);
            ghost.setOwner(this);
            ghost.setTarget(getTarget());
            level.addFreshEntity(ghost);
            ghosts.add(ghost);
        }
        playSound(SoundEvents.WITHER_SPAWN, 1.0F, 1.6F);
    }

    // ---------------------------------------------------------------- Ice Tornado, Ice Barrier
    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (walls() > 0 && --barrierTicks <= 0) entityData.set(WALLS, 0);
        if (tornadoTicks <= 0) return;
        tornadoTicks--;
        for (int i = 0; i < 26; i++) {
            double h = i / 26.0 * 5, a = tornadoTicks * 0.45 + i * 0.75, r = 1.2 + h * 0.85;
            level.sendParticles(i % 3 == 0 ? ModParticles.MIST.get() : ModParticles.FROST.get(), getX() + Math.cos(a) * r, getY() + h, getZ() + Math.sin(a) * r, 1, 0.1, 0.1, 0.1, 0);
        }
        if (tornadoTicks % 20 == 0) playSound(SoundEvents.BREEZE_IDLE_GROUND, 2.0F, 0.6F);
        for (LivingEntity foe : foes(level, TORNADO_RADIUS)) {
            Vec3 out = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
            foe.setDeltaMovement(out.x * 0.7, 0.25, out.z * 0.7);
            foe.hurtMarked = true;
            if (tornadoTicks % 10 == 0) foe.hurt(damageSources().indirectMagic(this, this), skill(2));
        }
    }

    /** While a wall stands, no damage reaches the sorcerer; it wears the walls down instead. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (walls() == 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(level() instanceof ServerLevel level)) return super.hurt(source, amount);
        wallHealth -= amount;
        boolean broken = wallHealth <= 0;
        if (broken) {
            entityData.set(WALLS, walls() - 1);
            wallHealth = WALL_HEALTH * healthFactor();
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()), getX(), getY() + 1.2, getZ(), broken ? 60 : 12, 1.2, 0.8, 1.2, 0.1);
        playSound(broken ? SoundEvents.GLASS_BREAK : SoundEvents.GLASS_HIT, 2.0F, broken ? 0.6F : 1.0F);
        return false;
    }

    @Override
    protected void onReset(ServerLevel level) {
        tornadoTicks = 0;
        nightmare = false;
        entityData.set(WALLS, 0);
        ghosts.forEach(FrostGhost::vanish);
        ghosts.clear();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Nightmare", nightmare);
        tag.putInt("Walls", walls());
        tag.putInt("BarrierTicks", barrierTicks);
        tag.putFloat("WallHealth", wallHealth);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        nightmare = tag.getBoolean("Nightmare");
        entityData.set(WALLS, Mth.clamp(tag.getInt("Walls"), 0, BARRIERS));
        barrierTicks = tag.getInt("BarrierTicks");
        wallHealth = tag.getFloat("WallHealth");
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ILLUSIONER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ILLUSIONER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ILLUSIONER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.7F;
    }
}