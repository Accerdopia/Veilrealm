package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModEffects;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Dragon lord of hellfire. Fire Resistance stops the burning but not the blasts. Walls block both flames, and
 * the ring of the Hellfire Smash is drawn where it will land before the leap, so there is time to run.
 */
public class Jenivia extends RealmBoss {
    public static final int HEALTH = FINAL_HEALTH, SMASH_INTERVAL = 300;
    private static final double WRATH_RADIUS = 10, SMASH_RADIUS = 10;
    /** Less than this much damage within the window (health really lost, for one player) and she heals a tenth. */
    private static final int COZY_WINDOW = 200, COZY_THRESHOLD = 35;
    private static final int WRATH_WARNING = 25, WRATH_TICKS = 100;
    private static final int BRASS = 0, WRATH = 1, BLINDNESS = 2, GIGA = 3, BROOD = 4;
    private static final int BROOD_PAUSE = 500, BROOD_THROW = 18, BROOD_TICKS = 34;

    private enum Move { NONE, BRASS, GIGA, RISE, FALL, BROOD }

    private Move move = Move.NONE;
    private int moveTicks, wrathTicks, cozyTicks;
    private int smashTimer = SMASH_INTERVAL;
    private float damageTaken;
    private Vec3 aim = new Vec3(0, 0, 1), landing = Vec3.ZERO;
    /** Surface of the lava pool she rises from, only while she does. */
    @Nullable
    private Vec3 pool;
    private int swimming;
    private final ExileTrial exile = new ExileTrial(this);

    public Jenivia(EntityType<? extends Jenivia> type, Level level) {
        super(type, level, 300);
        setCooldown(BROOD, 50);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.MOVEMENT_SPEED, 0.38)
                .add(Attributes.ATTACK_DAMAGE, 13).add(Attributes.ARMOR, FINAL_ARMOR).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.6);
    }

    /** Less than the other three: her young and her fire go through armour. */
    @Override
    protected float might() {
        return 1;
    }

    // ---------------------------------------------------------------- Chains of Exile
    public ExileTrial exile() {
        return exile;
    }

    /** Twice in a fight, at two thirds and at one third of her health, she tries to break free. */
    @Override
    protected boolean isHelpless() {
        return exile.isPinned();
    }

    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        wrathTicks = 0;
        exile.begin(level);
    }

    /** Turns on the spot while she struggles. */
    void turn(double angle) {
        aim = new Vec3(aim.x, 0, aim.z).normalize().yRot((float) angle);
        follow(null, 0);
    }

    @Override
    public void remove(RemovalReason reason) {
        exile.cancel();
        super.remove(reason);
    }

    // ---------------------------------------------------------------- awakening
    /** With a pool of lava next to the altar she comes out of it, otherwise on top of the altar. */
    @Override
    public void beginAwakening(BlockPos home) {
        BlockPos altar = home.below();
        double x = 0, z = 0;
        int lava = 0;
        for (BlockPos p : BlockPos.betweenClosed(altar.offset(-22, -1, -22), altar.offset(22, -1, 22))) {
            if (!level().getFluidState(p).is(FluidTags.LAVA)) continue;
            x += p.getX() + 0.5;
            z += p.getZ() + 0.5;
            lava++;
        }
        if (lava < 20) {
            super.beginAwakening(home);
            return;
        }
        pool = new Vec3(x / lava, altar.getY(), z / lava);
        Vec3 side = Vec3.atBottomCenterOf(altar).subtract(pool).multiply(1, 0, 1).normalize();
        landing = pool.add(side.scale(9));
        super.beginAwakening(BlockPos.containing(landing));
        aim = side;
        setNoGravity(true);
        moveTo(pool.x, pool.y - 5, pool.z, (float) (Mth.atan2(side.z, side.x) * Mth.RAD_TO_DEG) - 90, 0);
    }

    /** Up through the lava, then down in front of the altar. */
    @Override
    protected void emerge(ServerLevel level, int ticksLeft) {
        if (pool == null) return;
        double up = Math.min(1, (50 - ticksLeft) / 28.0), over = Mth.clamp((22 - ticksLeft) / 22.0, 0, 1);
        Vec3 at = pool.lerp(landing, over);
        setDeltaMovement(Vec3.ZERO);
        setPos(at.x, pool.y - 5 + 10 * up - 5 * over * over, at.z);
        follow(null, 0);
        if (ticksLeft == 49) playSound(SoundEvents.ENDER_DRAGON_GROWL, 4.0F, 0.6F);
        if (ticksLeft % 10 == 0) playSound(SoundEvents.ENDER_DRAGON_FLAP, 3.0F, 0.8F);
        level.sendParticles(ModParticles.MAGMA.get(), pool.x, pool.y + 0.5, pool.z, 12, 2, 0.3, 2, 0);
        level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 1, getZ(), 10, 1.2, 1, 1.2, 0.05);
        if (ticksLeft == 0) {
            pool = null;
            setNoGravity(false);
        }
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (smashTimer <= 0 && distance < 30) {
            smashTimer = SMASH_INTERVAL;
            landing = ground(level, target.getX(), target.getY(), target.getZ());
            begin(Move.RISE, target);
            setNoGravity(true);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 2.0F, 1.2F);
        } else if (distance < 30 && !target.hasEffect(ModEffects.ENDLESS_BLINDNESS) && babies(level).size() < 3 && ready(BROOD, BROOD_PAUSE)) {
            begin(Move.BROOD, target);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 4.0F, 1.4F);
        } else if (phase() >= 2 && distance < 12 && hasLineOfSight(target) && ready(GIGA, 560)) {
            begin(Move.GIGA, target);
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 2.0F, 0.6F);
        } else if (phase() >= 2 && distance < 24 && hasLineOfSight(target) && babies(level).stream().noneMatch(BabyDragon::isEgg) && ready(BLINDNESS, 520)) {
            for (LivingEntity foe : foes(level, 24)) if (hasLineOfSight(foe)) foe.addEffect(new MobEffectInstance(ModEffects.ENDLESS_BLINDNESS, 160), this);
            playSound(SoundEvents.FIRECHARGE_USE, 2.0F, 0.6F);
        } else if (distance < 11 && hasLineOfSight(target) && ready(BRASS, 170 - phase() * 20)) {
            begin(Move.BRASS, target);
        } else if (distance < WRATH_RADIUS && wrathTicks == 0 && ready(WRATH, 440)) {
            wrathTicks = WRATH_WARNING + WRATH_TICKS;
            playSound(SoundEvents.BLAZE_AMBIENT, 2.0F, 0.5F);
        }
    }

    private void begin(Move next, LivingEntity target) {
        move = next;
        moveTicks = 0;
        aim = towards(target);
    }

    /** In front of the chest, so that the flame leaves the jaws and not the shoulders. */
    private Vec3 mouth() {
        return getEyePosition().add(new Vec3(aim.x, 0, aim.z).normalize().scale(3.6));
    }

    private Vec3 towards(LivingEntity target) {
        return target.getBoundingBox().getCenter().subtract(getEyePosition()).normalize();
    }

    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (exile.tick(level, target)) return true;
        if (move == Move.NONE) return false;
        moveTicks++;
        switch (move) {
            case BRASS -> hellfireBrass(level, target);
            case GIGA -> gigaBrass(level, target);
            case RISE -> rise(level);
            case FALL -> fall(level);
            case BROOD -> brood(level, target);
            default -> {}
        }
        return true;
    }

    /** Turns slowly, so a flame can be outrun by circling her. */
    private void follow(@Nullable LivingEntity target, double speed) {
        if (target != null && target.isAlive()) aim = aim.lerp(towards(target), speed).normalize();
        float yaw = (float) (Mth.atan2(aim.z, aim.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private boolean inFlame(LivingEntity foe, double range, double cosine) {
        Vec3 to = foe.getBoundingBox().getCenter().subtract(getEyePosition());
        return to.length() < range && (to.length() < 5 && to.normalize().dot(aim) > 0.4 || to.normalize().dot(aim) > cosine) && hasLineOfSight(foe);
    }

    private void flames(ServerLevel level, int count, double spread, double speed) {
        Vec3 from = mouth();
        for (int i = 0; i < count; i++) {
            Vec3 d = aim.add(random.nextGaussian() * spread, random.nextGaussian() * spread * 0.5, random.nextGaussian() * spread).normalize();
            level.sendParticles(ModParticles.EMBER.get(), from.x, from.y - 0.2, from.z, 0, d.x, d.y, d.z, speed);
        }
    }

    // ---------------------------------------------------------------- Hellfire Brass
    private void hellfireBrass(ServerLevel level, @Nullable LivingEntity target) {
        follow(target, 0.07);
        if (moveTicks < 12) {
            flames(level, 2, 0.05, 0.1);
            return;
        }
        flames(level, 14, 0.16, 0.6);
        if (moveTicks % 5 == 0) playSound(SoundEvents.BLAZE_SHOOT, 1.0F, 0.7F);
        if (moveTicks % 10 == 0) for (LivingEntity foe : foes(level, 13)) {
            if (!inFlame(foe, 13, 0.88)) continue;
            foe.hurt(ModDamage.of(level, ModDamage.HELLFIRE, this), skill(3));
            foe.igniteForSeconds(3);
        }
        if (moveTicks >= 52) move = Move.NONE;
    }

    // ---------------------------------------------------------------- Giga-Brass
    private void gigaBrass(ServerLevel level, @Nullable LivingEntity target) {
        if (moveTicks < 25) follow(target, 0.15); // after this the direction is fixed: get out of the way
        if (moveTicks < 45) {
            for (int i = 3; i < 16; i += 2) for (int side = -1; side <= 1; side++) {
                Vec3 p = getEyePosition().add(aim.yRot(side * 0.7F).scale(i));
                level.sendParticles(moveTicks < 25 ? ModParticles.SMOKE.get() : ModParticles.EMBER.get(), p.x, p.y - 0.6, p.z, 1, 0.05, 0.05, 0.05, 0);
            }
            return;
        }
        if (moveTicks == 45) {
            for (LivingEntity foe : foes(level, 16)) {
                if (!inFlame(foe, 16, 0.75)) continue;
                foe.hurt(ModDamage.of(level, ModDamage.TRUE, this), 14); // exactly seven hearts
                foe.igniteForSeconds(5);
            }
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.6F);
        }
        flames(level, 60, 0.4, 1.0);
        if (moveTicks >= 52) move = Move.NONE;
    }

    // ---------------------------------------------------------------- Baby Dragons
    public java.util.List<BabyDragon> babies(ServerLevel level) {
        return level.getEntitiesOfClass(BabyDragon.class, getBoundingBox().inflate(80), b -> b.isAlive() && b.isChildOf(this));
    }

    /** Five eggs, and two more for every further player. */
    private void brood(ServerLevel level, @Nullable LivingEntity target) {
        follow(target, 0.2);
        flames(level, 2, 0.3, 0.15);
        if (moveTicks == BROOD_THROW) throwEggs(level, 3 + 2 * party());
        if (moveTicks >= BROOD_TICKS) move = Move.NONE;
    }

    /** On the ground a fan in front of her; from the air each one at somebody. Never more young at once than the group can handle. */
    void throwEggs(ServerLevel level, int eggs) {
        eggs = Math.min(eggs, 5 + 3 * party() - babies(level).size());
        java.util.List<LivingEntity> foes = foes(level, 48);
        Vec3 forward = new Vec3(aim.x, 0, aim.z).normalize(), from = mouth().subtract(0, 0.6, 0);
        for (int i = 0; i < eggs; i++) {
            Vec3 way;
            if (exile.isPulling() && !foes.isEmpty()) {
                from = position().add(0, 1, 0);
                Vec3 to = foes.get(i % foes.size()).position().add(random.nextGaussian() * 3, 0, random.nextGaussian() * 3).subtract(from);
                way = new Vec3(to.x * 0.1, 0.1, to.z * 0.1); // air slows it down by a tenth per tick
            } else {
                double turn = (i / Math.max(1.0, eggs - 1) - 0.5) * 2.8;
                way = forward.yRot((float) turn).scale(0.35 + random.nextDouble() * 0.2).add(0, 0.45, 0);
            }
            BabyDragon.lay(level, this, from, way);
        }
        if (eggs <= 0) return;
        level.sendParticles(ModParticles.MAGMA.get(), from.x, from.y, from.z, 25, 0.4, 0.4, 0.4, 0);
        playSound(SoundEvents.CHICKEN_EGG, 4.0F, 0.5F);
        playSound(SoundEvents.BLAZE_SHOOT, 3.0F, 0.5F);
    }
    // ---------------------------------------------------------------- Hellfire Smash
    private void rise(ServerLevel level) {
        circle(level, ModParticles.EMBER.get(), landing, SMASH_RADIUS, 40);
        circle(level, ModParticles.EMBER.get(), landing, SMASH_RADIUS * (1 - moveTicks / 60.0), 16);
        Vec3 over = landing.add(0, 13, 0).subtract(position());
        if (moveTicks % 14 == 1) playSound(SoundEvents.ENDER_DRAGON_FLAP, 3.0F, 0.9F);
        setDeltaMovement(over.x * 0.15, Mth.clamp(over.y * 0.15, -0.5, 0.8), over.z * 0.15);
        hasImpulse = true;
        if (moveTicks >= 60) {
            move = Move.FALL;
            moveTicks = 0;
        }
    }

    private void fall(ServerLevel level) {
        setDeltaMovement(0, -1.8, 0);
        hasImpulse = true;
        level.sendParticles(ModParticles.MAGMA.get(), getX(), getY() + 1, getZ(), 6, 0.4, 0.8, 0.4, 0);
        if (moveTicks < 2 || !onGround() && moveTicks < 40) return;
        stopSmash();
        for (LivingEntity foe : foes(level, SMASH_RADIUS + 1)) {
            if (Math.abs(foe.getY() - getY()) > 4) continue;
            foe.hurt(damageSources().mobAttack(this), skill(8));
            foe.addEffect(new MobEffectInstance(ModEffects.HELLFIRE_STUN, 100), this);
        }
        level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 0.5, getZ(), 3, 3, 0.2, 3, 0);
        level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 0.3, getZ(), 200, SMASH_RADIUS / 2, 0.2, SMASH_RADIUS / 2, 0.08);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.5F);
    }

    private void stopSmash() {
        move = Move.NONE;
        setNoGravity(false);
        setDeltaMovement(Vec3.ZERO);
    }

    // ---------------------------------------------------------------- Wrath of the Hell, Cozy Warmth
    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (move == Move.NONE && isNoGravity() && !exile.isActive()) setNoGravity(false); // the world was saved in the middle of a smash
        // the lava does not hurt her, but nobody can fight her there
        swimming = move == Move.NONE && !exile.isActive() && isInLava() ? swimming + 1 : 0;
        if (swimming > 40 && home() != null) {
            swimming = 0;
            blinkTo(level, Vec3.atBottomCenterOf(home()));
        }
        if (target == null || exile.isActive()) return; // everything else waits until the chains have decided
        if (smashTimer > 0) smashTimer--;
        if (wrathTicks > 0) {
            wrathTicks--;
            circle(level, wrathTicks > WRATH_TICKS ? ModParticles.SMOKE.get() : ModParticles.EMBER.get(), position(), WRATH_RADIUS, 36);
            if (wrathTicks < WRATH_TICKS) {
                level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 0.1, getZ(), 12, WRATH_RADIUS / 2, 0, WRATH_RADIUS / 2, 0.01);
                if (wrathTicks % 10 == 0) for (LivingEntity foe : foes(level, WRATH_RADIUS)) {
                    if (!foe.onGround()) continue;
                    foe.hurt(ModDamage.of(level, ModDamage.HELLFIRE, this), skill(1.5F));
                    foe.igniteForSeconds(4);
                }
            }
        }
        if (++cozyTicks >= COZY_WINDOW) {
            if (damageTaken < COZY_THRESHOLD * healthFactor() && getHealth() < getMaxHealth()) {
                heal(getMaxHealth() * 0.1F);
                level.sendParticles(ParticleTypes.HEART, getX(), getY() + 2, getZ(), 15, 0.8, 0.6, 0.8, 0);
                playSound(SoundEvents.CAMPFIRE_CRACKLE, 3.0F, 0.8F);
            }
            cozyTicks = 0;
            damageTaken = 0;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (exile.isUntouchable()) {
                if (source.getEntity() != null) playSound(SoundEvents.SHIELD_BLOCK, 1, 0.5F);
                return false;
            }
            if (exile.isPinned()) amount *= ExileTrial.PINNED_DAMAGE;
        }
        float before = getHealth();
        boolean hurt = super.hurt(source, amount);
        damageTaken += Math.max(0, before - getHealth());
        return hurt;
    }

    @Override
    protected void onReset(ServerLevel level) {
        exile.cancel();
        babies(level).forEach(BabyDragon::discard);
        stopSmash();
        wrathTicks = 0;
        cozyTicks = 0;
        damageTaken = 0;
        smashTimer = SMASH_INTERVAL;
    }

    /** The wings reach far past the hitbox. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(6, 3, 6);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENDER_DRAGON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDER_DRAGON_GROWL;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }

    @Override
    protected void forget(net.minecraft.server.level.ServerPlayer player) {
        exile.forget(player);
    }
}