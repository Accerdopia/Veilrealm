package com.veilrealms.entity.boss;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** The part of a Hydra that one can aim at: a head, or the stump that is left of it. The Hydra itself moves it. */
public class HydraHead extends PartEntity<Hydra> {
    static final float WIDE = 1.9F, HIGH = 1.7F;
    private final EntityDimensions size = EntityDimensions.scalable(WIDE, HIGH);
    public final int slot;

    HydraHead(Hydra hydra, int slot) {
        super(hydra);
        this.slot = slot;
        refreshDimensions();
    }

    /** @param middle where the middle of the head is */
    void follow(Vec3 middle) {
        xo = xOld = getX();
        yo = yOld = getY();
        zo = zOld = getZ();
        setPos(middle.x, middle.y - HIGH / 2, middle.z);
    }

    @Override
    public boolean isPickable() {
        Hydra.State state = getParent().state(slot);
        return (state == Hydra.State.ALIVE || state == Hydra.State.STUMP) && !getParent().isUnder() && getParent().isAlive();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !isInvulnerableTo(source) && getParent().hurtHead(slot, source, amount);
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || getParent() == entity;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return size == null ? super.getDimensions(pose) : size;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        throw new UnsupportedOperationException();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
