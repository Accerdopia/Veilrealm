package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One of the chains that keep Jenivia in her exile. Its place is the hook in the floor; the other end is around her neck. Never saved. */
public class ExileChain extends Entity {
    public enum Signal { NONE, PULL, BRACE }

    /** What it takes to wind one in. */
    public static final float NEED = 160;
    private static final float PULLED = 1.5F, BRACED = 24, SLIPPED = 30, BITTEN = 18, SLACK = 0.2F;
    private static final int LOOK = 4;
    /** From here on the chain is taut: whoever got this far only has to stand there. */
    public static final double TAUT = 20;
    private static final double LET_GO = 6.5, TOO_FAR = 40;
    private static final AttributeModifier HEAVY = new AttributeModifier(Veilrealms.id("exile_chain"), -0.55, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(ExileChain.class, EntityDataSerializers.INT), BOSS = SynchedEntityData.defineId(ExileChain.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WOUND = SynchedEntityData.defineId(ExileChain.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> SIGNAL = SynchedEntityData.defineId(ExileChain.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> LOCKED = SynchedEntityData.defineId(ExileChain.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private Jenivia owner;
    @Nullable
    private LivingEntity holder;
    /** Where the hands were that wound it in. */
    Vec3 won = Vec3.ZERO;
    private double farBefore;
    private boolean pulling;

    public ExileChain(EntityType<? extends ExileChain> type, Level level) {
        super(type, level);
    }

    static ExileChain place(ServerLevel level, Jenivia owner, Vec3 at) {
        ExileChain chain = new ExileChain(ModEntities.EXILE_CHAIN.get(), level);
        chain.owner = owner;
        chain.entityData.set(BOSS, owner.getId());
        chain.setPos(at.x, at.y, at.z);
        level.addFreshEntity(chain);
        return chain;
    }

    // ---------------------------------------------------------------- what everybody can see
    public boolean isLocked() {
        return entityData.get(LOCKED);
    }

    public Signal signal() {
        return Signal.values()[entityData.get(SIGNAL)];
    }

    /** From 0 to 1. */
    public float wound() {
        return entityData.get(WOUND) / NEED;
    }

    @Nullable
    public Entity holder() {
        int id = entityData.get(HOLDER);
        return id < 0 ? null : level().getEntity(id);
    }

    @Nullable
    public Entity dragon() {
        return level().getEntity(entityData.get(BOSS));
    }

    // ---------------------------------------------------------------- in somebody's hands
    public boolean hold(LivingEntity who) {
        if (isLocked() || holder != null || owner == null || !owner.exile().isPulling()) return false;
        for (ExileChain other : owner.exile().chains()) if (other.holder == who) other.drop();
        holder = who;
        farBefore = 0;
        pulling = false;
        entityData.set(HOLDER, who.getId());
        var speed = who.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addOrUpdateTransientModifier(HEAVY);
        playSound(SoundEvents.CHAIN_PLACE, 3, 0.6F);
        return true;
    }

    public void drop() {
        if (holder == null) return;
        var speed = holder.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(HEAVY.id());
        holder = null;
        entityData.set(HOLDER, -1);
        playSound(SoundEvents.CHAIN_FALL, 3, 0.6F);
    }

    void disturb(LivingEntity victim) {
        if (holder != victim || isLocked()) return;
        entityData.set(WOUND, Math.max(0, entityData.get(WOUND) - BITTEN));
        playSound(SoundEvents.CHAIN_HIT, 3, 0.6F);
    }

    void show(Signal signal) {
        entityData.set(SIGNAL, (byte) signal.ordinal());
    }

    /** One tick of the tug-of-war. True when this chain has just been wound in. */
    boolean work(ServerLevel level, Vec3 middle, boolean heave) {
        if (isLocked()) return false;
        float wound = entityData.get(WOUND);
        if (holder == null) {
            entityData.set(WOUND, Math.max(0, wound - SLACK));
            return false;
        }
        double far = Math.hypot(holder.getX() - middle.x, holder.getZ() - middle.z);
        if (!holder.isAlive() || holder.isRemoved() || holder.level() != level || holder.isSpectator() || far > TOO_FAR || far < LET_GO || holder.isInLava()) {
            drop();
            return false;
        }
        boolean braced = holder.isShiftKeyDown();
        if (heave) {
            pulling = false;
            if (braced) {
                wound += BRACED;
                level.sendParticles(ModParticles.GOLD.get(), holder.getX(), holder.getY() + 0.9, holder.getZ(), 30, 0.4, 0.5, 0.4, 0.4);
                playSound(SoundEvents.ANVIL_LAND, 1.2F, 1.4F);
            } else {
                wound -= SLIPPED;
                Vec3 way = middle.subtract(holder.position()).multiply(1, 0, 1).normalize();
                double power = Mth.clamp((far - LET_GO) * 0.2, 0, 1.3); // to the edge of the lava, not into it
                holder.push(way.x * power, 0.28, way.z * power);
                holder.hurtMarked = true;
                holder.hurt(ModDamage.of(level, ModDamage.HELLFIRE, owner), owner.skill(3));
                level.sendParticles(ModParticles.MAGMA.get(), holder.getX(), holder.getY() + 0.5, holder.getZ(), 12, 0.4, 0.3, 0.4, 0);
                playSound(SoundEvents.CHAIN_BREAK, 3, 0.5F);
            }
        } else if (signal() == Signal.PULL && !braced) {
            if (tickCount % LOOK == 0) {
                double step = farBefore == 0 ? 0 : far - farBefore;
                pulling = step > 0.08 || far > TAUT && step > -0.05;
                if (pulling && tickCount % (LOOK * 3) == 0) playSound(SoundEvents.CHAIN_STEP, 2, 0.6F + wound / NEED * 0.8F);
            }
            if (pulling) wound += PULLED;
        }
        if (tickCount % LOOK == 0) farBefore = far;
        entityData.set(WOUND, Mth.clamp(wound, 0, NEED));
        if (wound < NEED) return false;
        entityData.set(LOCKED, true);
        won = holder.position();
        drop();
        show(Signal.NONE);
        level.sendParticles(ModParticles.BLAST.get(), getX(), getY() + 1, getZ(), 3, 0.5, 0.5, 0.5, 0);
        level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + 1, getZ(), 60, 0.8, 1, 0.8, 0.5);
        playSound(SoundEvents.ANVIL_PLACE, 4, 0.5F);
        playSound(SoundEvents.TRIDENT_RETURN, 4, 0.5F);
        return true;
    }

    // ---------------------------------------------------------------- the entity
    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (owner == null || !owner.isAlive())) discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        drop();
        super.remove(reason);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSpectator() || isLocked()) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (holder == player) drop();
        else hold(player);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player player) hold(player);
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HOLDER, -1).define(BOSS, -1).define(WOUND, 0F).define(SIGNAL, (byte) 0).define(LOCKED, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}
}