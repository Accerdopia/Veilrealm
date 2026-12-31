package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One of the three boxes on the stage. From afar the pictures above it lie; whoever stands next to it sees what is really in it. Never saved. */
public class MagicBox extends Entity {
    public enum Content { DEATH, ILLUSION, REBIRTH }

    /** Ticks between two blows of the same player that count. */
    private static final int PAUSE = 8;
    /** What the players are allowed to know: -1 is nothing. */
    private static final EntityDataAccessor<Byte> SHOWN = SynchedEntityData.defineId(MagicBox.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> WHOLE = SynchedEntityData.defineId(MagicBox.class, EntityDataSerializers.FLOAT);
    private final Map<Integer, Integer> blows = new HashMap<>();
    @Nullable
    private CurtainTrial game;
    private Content content = Content.DEATH;
    private int most = 1, left = 1;

    public MagicBox(EntityType<? extends MagicBox> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static MagicBox place(ServerLevel level, CurtainTrial game, Content content, int blows, Vec3 at) {
        MagicBox box = new MagicBox(ModEntities.MAGIC_BOX.get(), level);
        box.game = game;
        box.content = content;
        box.most = box.left = blows;
        box.setPos(at.x, at.y, at.z);
        level.addFreshEntity(box);
        return box;
    }

    public Content content() {
        return content;
    }

    /** What it shows to everybody, or null. */
    @Nullable
    public Content shown() {
        byte shown = entityData.get(SHOWN);
        return shown < 0 ? null : Content.values()[shown];
    }

    void show(boolean truth) {
        entityData.set(SHOWN, truth ? (byte) content.ordinal() : -1);
    }

    /** From 1 to 0. */
    public float whole() {
        return entityData.get(WHOLE);
    }

    public int blowsLeft() {
        return left;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (game == null || !game.isPlaying() || !game.owns(this))) discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || !(source.getEntity() instanceof Player player) || game == null || left <= 0) return false;
        Integer last = blows.get(player.getId());
        if (last != null && tickCount - last < PAUSE) return false;
        blows.put(player.getId(), tickCount);
        left--;
        entityData.set(WHOLE, left / (float) most);
        level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + 1, getZ(), 12, 0.5, 0.5, 0.5, 0.3);
        playSound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, 1.2F, 1.4F - 0.5F * whole());
        if (left <= 0) game.broken(level, this);
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(SHOWN, (byte) -1).define(WHOLE, 1F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}
