package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.IceMissile;
import com.veilrealms.registry.ModItems;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Of the Frozen Nightmare. Seven blows send it away, no matter how strong they are. Never saved; gone when the sorcerer is. */
public class FrostGhost extends Monster implements RangedAttackMob {
    public static final int HITS = 7;
    private static final float DAMAGE = 3;
    @Nullable
    private FrozenSorcerer owner;
    private int hits;

    public FrostGhost(EntityType<? extends FrostGhost> type, Level level) {
        super(type, level);
        xpReward = 0;
        setItemSlot(EquipmentSlot.MAINHAND, ModItems.ICY_SCYTHE.get().getDefaultInstance());
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 40);
    }

    void setOwner(FrozenSorcerer owner) {
        this.owner = owner;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new RangedAttackGoal(this, 1.0, 50, 90, 13.0F));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        Vec3 hand = getEyePosition().subtract(0, 0.3, 0);
        level().addFreshEntity(new IceMissile(this, IceMissile.Kind.CRYSTAL, 0.4F, DAMAGE).from(hand).fly(target.getBoundingBox().getCenter().subtract(hand), 1.0F));
        swing(InteractionHand.MAIN_HAND);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.8F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && owner != null && !owner.isAlive()) vanish();
    }

    /** Counts blows instead of damage. Between two of them passes the usual half second. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (level().isClientSide || amount <= 0 || !isAlive() || invulnerableTime > 10) return false;
        invulnerableTime = 20;
        level().broadcastDamageEvent(this, source);
        playSound(SoundEvents.VEX_HURT, 1.0F, 0.6F);
        if (++hits >= HITS) vanish();
        return true;
    }

    public int hits() {
        return hits;
    }

    void vanish() {
        if (level() instanceof ServerLevel level) level.sendParticles(ModParticles.FROST.get(), getX(), getY() + 1, getZ(), 25, 0.3, 0.7, 0.3, 0.05);
        discard();
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VEX_AMBIENT;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}