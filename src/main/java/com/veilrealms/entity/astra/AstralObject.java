package com.veilrealms.entity.astra;

import com.veilrealms.registry.ModEntities;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The things of a celestial fight that a player can touch, or that touch the player. Never saved. */
public class AstralObject extends Entity {
    public enum Kind {
        /** A star of the constellation in Star Alignment. */
        DEVICE,
        /** One of the four runes of the Final Equation. */
        RUNE,
        /** A piece of a star that helps whoever picks it up. */
        FRAGMENT,
        /** One of the four stars of the Astral Field. */
        FIELD,
        /** Where a cosmic chain comes out of the ground. */
        CHAIN,
        /** The way out of the Fractured Dimension. */
        GOAL,
        /** One of the circles that the Arcane Witch joins together. */
        NODE
    }

    /** States of devices and runes. */
    public static final int DARK = 0, SHOWN = 1, RIGHT = 2, WRONG = 3;
    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(AstralObject.class, EntityDataSerializers.BYTE), STATE = SynchedEntityData.defineId(AstralObject.class, EntityDataSerializers.BYTE), NUMBER = SynchedEntityData.defineId(AstralObject.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> LINK = SynchedEntityData.defineId(AstralObject.class, EntityDataSerializers.INT);

    @Nullable
    private Celestial owner;
    private Consumer<Player> touched = p -> {};
    private long lastTouch = -100;

    public AstralObject(EntityType<? extends AstralObject> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static AstralObject place(ServerLevel level, Celestial owner, Kind kind, int number, Vec3 at) {
        AstralObject thing = new AstralObject(ModEntities.ASTRAL_OBJECT.get(), level);
        thing.owner = owner;
        thing.entityData.set(KIND, (byte) kind.ordinal());
        thing.entityData.set(NUMBER, (byte) number);
        thing.setPos(at.x, at.y, at.z);
        level.addFreshEntity(thing);
        return owner.own(thing);
    }

    AstralObject whenTouched(Consumer<Player> action) {
        touched = action;
        return this;
    }

    AstralObject linkedTo(@Nullable Entity other) {
        entityData.set(LINK, other == null ? -1 : other.getId());
        return this;
    }

    void state(int state) {
        entityData.set(STATE, (byte) state);
    }

    public Kind kind() {
        return Kind.values()[entityData.get(KIND)];
    }

    public int state() {
        return entityData.get(STATE);
    }

    public int number() {
        return entityData.get(NUMBER);
    }

    /** The victim of a chain. */
    @Nullable
    public Entity link() {
        return level().getEntity(entityData.get(LINK));
    }

    /** One blow or click. The same swing often arrives as both. */
    public void touch(@Nullable Player player) {
        if (level().isClientSide || level().getGameTime() - lastTouch < 4) return;
        lastTouch = level().getGameTime();
        touched.accept(player);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (owner == null || !owner.owns(this))) discard();
    }

    private boolean isTouchable() {
        return kind() != Kind.FRAGMENT && kind() != Kind.FIELD;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSpectator() || !isTouchable()) return InteractionResult.PASS;
        touch(player);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isTouchable() && source.getEntity() instanceof Player player) touch(player);
        return false;
    }

    @Override
    public boolean isPickable() {
        return isTouchable();
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(12);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(KIND, (byte) 0).define(STATE, (byte) 0).define(NUMBER, (byte) 0).define(LINK, -1);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}