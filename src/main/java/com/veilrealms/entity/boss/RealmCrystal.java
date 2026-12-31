package com.veilrealms.entity.boss;

import javax.annotation.Nullable;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** One of the four crystals that hold up Pandea's expanded realm. Never saved; gone when she is. */
public class RealmCrystal extends Mob {
    @Nullable
    private Pandea owner;

    public RealmCrystal(EntityType<? extends RealmCrystal> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    void setOwner(Pandea owner) {
        this.owner = owner;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && owner != null && !owner.isAlive()) discard();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {}

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.AMETHYST_BLOCK_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.AMETHYST_CLUSTER_BREAK;
    }
}