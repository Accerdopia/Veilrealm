package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.WildCard;
import com.veilrealms.registry.ModEntities;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Has the shape of the Magician, so that he can change places with it. A double looks exactly like him and throws cards as well. Never saved. */
public class PhantomGhost extends Monster {
    private static final EntityDataAccessor<Boolean> DOUBLE = SynchedEntityData.defineId(PhantomGhost.class, EntityDataSerializers.BOOLEAN);
    private static final int LIFETIME = 900, THROW = 55;
    @Nullable
    private Magician owner;

    public PhantomGhost(EntityType<? extends PhantomGhost> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Nullable
    static PhantomGhost rise(ServerLevel level, Magician owner, Vec3 at, boolean isDouble) {
        PhantomGhost ghost = ModEntities.PHANTOM_GHOST.get().create(level);
        if (ghost == null) return null;
        ghost.owner = owner;
        ghost.entityData.set(DOUBLE, isDouble);
        ghost.getAttribute(Attributes.MAX_HEALTH).setBaseValue((isDouble ? 40 : 14) * owner.healthFactor());
        ghost.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(owner.skill(4));
        ghost.setHealth(ghost.getMaxHealth());
        ghost.moveTo(at.x, at.y, at.z, owner.getRandom().nextFloat() * 360, 0);
        ghost.setTarget(owner.getTarget());
        level.addFreshEntity(ghost);
        level.sendParticles(ModParticles.SHADE.get(), at.x, at.y + 1, at.z, 25, 0.3, 0.7, 0.3, 0.1);
        ghost.playSound(SoundEvents.VEX_AMBIENT, 1.2F, 0.6F);
        return ghost;
    }

    public boolean isDouble() {
        return entityData.get(DOUBLE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DOUBLE, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 24));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (tickCount > LIFETIME || owner == null || !owner.isAlive()) {
            vanish();
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) setTarget(owner.getTarget());
        else if (isDouble() && (tickCount + getId() * 7) % THROW == 0 && distanceTo(target) < 24 && hasLineOfSight(target)) {
            RandomSource random = getRandom();
            Vec3 from = getEyePosition().subtract(0, 0.3, 0), way = target.getBoundingBox().getCenter().subtract(from);
            level.addFreshEntity(new WildCard(this, random.nextInt(3) == 0 ? WildCard.Suit.STUN : WildCard.Suit.DAMAGE, owner.skill(4), from, way, 0.9F));
            playSound(SoundEvents.BOOK_PAGE_TURN, 2, 0.8F);
        }
    }

    void vanish() {
        if (level() instanceof ServerLevel level) level.sendParticles(ModParticles.SHADE.get(), getX(), getY() + 1, getZ(), 15, 0.3, 0.6, 0.3, 0.1);
        discard();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }
}
