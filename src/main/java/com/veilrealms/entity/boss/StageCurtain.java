package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The violet curtain around the stage. Only the look of it: the game itself keeps the players inside. Never saved. */
public class StageCurtain extends Entity {
    /** Ticks until it is all the way down, and until it has closed over the middle in the end. */
    public static final int FALL = 30, CLOSE = 30;
    private static final EntityDataAccessor<Integer> CLOSING = SynchedEntityData.defineId(StageCurtain.class, EntityDataSerializers.INT);
    @Nullable
    private LivingEntity owner;
    /** When this side of the game first knew that it closes. */
    private int closingSince = -1;

    public StageCurtain(EntityType<? extends StageCurtain> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static StageCurtain place(ServerLevel level, LivingEntity owner, Vec3 at) {
        StageCurtain curtain = new StageCurtain(ModEntities.STAGE_CURTAIN.get(), level);
        curtain.owner = owner;
        curtain.setPos(at.x, at.y, at.z);
        level.addFreshEntity(curtain);
        return curtain;
    }

    void close() {
        if (entityData.get(CLOSING) < 0) entityData.set(CLOSING, tickCount);
    }

    /** From 0 to 1 while it comes down. */
    public float down(float partialTick) {
        return Math.min(1, (tickCount + partialTick) / FALL);
    }

    /** From 0 to 1 while it closes. */
    public float closed(float partialTick) {
        return closingSince < 0 ? 0 : Math.max(0, Math.min(1, (tickCount + partialTick - closingSince) / CLOSE));
    }

    @Override
    public void tick() {
        super.tick();
        if (closingSince < 0 && entityData.get(CLOSING) >= 0) closingSince = tickCount;
        if (level().isClientSide) return;
        if (owner == null || !owner.isAlive() || closingSince >= 0 && tickCount - closingSince > CLOSE) discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CLOSING, -1);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160 * 160;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(CurtainTrial.RADIUS + 1, 16, CurtainTrial.RADIUS + 1);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
