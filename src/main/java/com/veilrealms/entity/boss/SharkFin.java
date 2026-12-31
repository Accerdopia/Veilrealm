package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A shadow with a fin. It either circles around its victim and gets closer and closer, or it hunts and bites. Never saved. */
public class SharkFin extends Entity {
    /** While it still circles; after that it stays where it is until the shark comes out of the ground there. */
    static final int CIRCLING = 58;
    private static final int REST = 34;
    private static final double HUNT_SPEED = 0.25;

    @Nullable
    private ShadowShark owner;
    @Nullable
    private LivingEntity victim;
    private boolean hunting;
    private double angle;
    private int rest = 30;
    private Vec3 speed = Vec3.ZERO;

    public SharkFin(EntityType<? extends SharkFin> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static SharkFin place(ServerLevel level, ShadowShark owner, LivingEntity victim, boolean hunting, double angle) {
        SharkFin fin = new SharkFin(ModEntities.SHARK_FIN.get(), level);
        fin.owner = owner;
        fin.victim = victim;
        fin.hunting = hunting;
        fin.angle = angle;
        double r = hunting ? 14 : 6;
        Vec3 at = owner.surface(level, victim.getX() + Math.cos(angle) * r, victim.getZ() + Math.sin(angle) * r);
        fin.setPos(at.x, at.y, at.z);
        level.addFreshEntity(fin);
        return fin;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (owner == null || !owner.isAlive() || victim == null || victim.isRemoved()) {
            discard();
            return;
        }
        if (!victim.isAlive()) return;
        Vec3 before = position();
        if (hunting) hunt(level);
        else if (tickCount <= CIRCLING) {
            angle += 0.16;
            double r = Mth.lerp(tickCount / (double) CIRCLING, 6, 1.4);
            go(level, victim.getX() + Math.cos(angle) * r, victim.getZ() + Math.sin(angle) * r);
        }
        Vec3 way = position().subtract(before);
        if (way.horizontalDistanceSqr() > 1.0E-4) setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        if (tickCount % 3 == 0) level.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.1, getZ(), 3, 0.3, 0.05, 0.3, 0.05);
    }

    private void go(ServerLevel level, double x, double z) {
        Vec3 at = owner.surface(level, x, z);
        setPos(x, getY() + Mth.clamp(at.y - getY(), -0.4, 0.4), z);
    }

    /** Straight at the victim, but it cannot turn on the spot. After a bite it swims on for a while. */
    private void hunt(ServerLevel level) {
        Vec3 way = victim.position().subtract(position()).multiply(1, 0, 1);
        if (rest > 0) rest--;
        else speed = speed.add(way.normalize().scale(0.022));
        if (speed.length() > HUNT_SPEED) speed = speed.normalize().scale(HUNT_SPEED);
        go(level, getX() + speed.x, getZ() + speed.z);
        if (rest > 0 || way.length() > 1.3 || Math.abs(victim.getY() - getY()) > 2) return;
        rest = REST;
        victim.invulnerableTime = 0;
        victim.hurt(ModDamage.of(level, ModDamage.SHADOW, owner), owner.bite(victim, 4));
        level.sendParticles(ModParticles.DUSK.get(), victim.getX(), victim.getY() + 0.6, victim.getZ(), 15, 0.3, 0.4, 0.3, 0.05);
        playSound(SoundEvents.EVOKER_FANGS_ATTACK, 1.4F, 0.7F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
