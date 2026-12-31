package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** One of the figures of the Shadow Masquerade. They all look like Pandea, and one of them is. {@link MasqueradeTrial} moves them. Never saved. */
public class ShadowMask extends Monster {
    public enum Mood { SHOW, DANCE, GUESS, FOUND }

    private static final EntityDataAccessor<Byte> MOOD = SynchedEntityData.defineId(ShadowMask.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> LIT = SynchedEntityData.defineId(ShadowMask.class, EntityDataSerializers.BOOLEAN);
    @Nullable
    private MasqueradeTrial trial;

    public ShadowMask(EntityType<? extends ShadowMask> type, Level level) {
        super(type, level);
        xpReward = 0;
        noPhysics = true;
        setNoGravity(true);
        setNoAi(true);
    }

    static ShadowMask create(ServerLevel level, MasqueradeTrial trial) {
        ShadowMask mask = new ShadowMask(ModEntities.SHADOW_MASK.get(), level);
        mask.trial = trial;
        return mask;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20);
    }

    public Mood mood() {
        return Mood.values()[entityData.get(MOOD)];
    }

    /** Only while everybody may know it. */
    public boolean isLit() {
        return entityData.get(LIT);
    }

    void show(Mood mood) {
        entityData.set(MOOD, (byte) mood.ordinal());
    }

    void light(boolean on) {
        entityData.set(LIT, on);
        setGlowingTag(on);
    }

    void vanish() {
        if (isRemoved()) return;
        if (level() instanceof ServerLevel level) level.sendParticles(ModParticles.SMOKE.get(), getX(), getY() + 1, getZ(), 14, 0.3, 0.7, 0.3, 0.02);
        discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MOOD, (byte) 0);
        builder.define(LIT, false);
    }

    @Override
    protected void registerGoals() {}

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (trial == null || !trial.boss.isAlive() || !trial.masks().contains(this))) discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (!level().isClientSide && trial != null && source.getEntity() instanceof LivingEntity who && who != trial.boss) trial.guess(this, who);
        return false;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide && trial != null) trial.guess(this, player);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {}

    @Override
    protected void pushEntities() {}

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }
}