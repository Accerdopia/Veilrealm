package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModDamage;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Lord of the space between. Five shields that throw attacks back at half health, and at a tenth three
 * that never break: only projectiles that fly through the gaps between them still hurt.
 */
public class TheVoid extends RealmBoss {
    public static final int HEALTH = FINAL_HEALTH, BREAKABLE = 5, UNBREAKABLE = 3;
    private static final EntityDataAccessor<Integer> SHIELDS = SynchedEntityData.defineId(TheVoid.class, EntityDataSerializers.INT);
    /** Seconds of Eternal Force left; -1 while it is still coming. */
    private static final EntityDataAccessor<Integer> FORCE_SIGN = SynchedEntityData.defineId(TheVoid.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> PULLING = SynchedEntityData.defineId(TheVoid.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GREAT = SynchedEntityData.defineId(TheVoid.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<org.joml.Vector3f> HOLE = SynchedEntityData.defineId(TheVoid.class, EntityDataSerializers.VECTOR3);
    /** The black hole hangs this far above the marked ground. */
    private static final double HOLE_HEIGHT = 2.4;
    private static final int FORCE_WARNING = 30, HOLE_GROWS = 10;
    private static final float SHIELD_STRENGTH = 40, MAX_REFLECT = 8;
    private static final int FORCE_TICKS = 200, PULL_TICKS = 80, PORTAL_TICKS = 45, PORTALS = 5;
    private static final int FORCE = 0, ATTRACTION = 1, PORTAL = 2, BOLTS = 3;
    private static final AttributeModifier FORCE_SLOW = new AttributeModifier(Veilrealms.id("eternal_force"), -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private final List<Vec3> portals = new ArrayList<>();
    private float shieldLeft = SHIELD_STRENGTH;
    /** 0: no shields yet, 1: the five that break, 2: the three that do not. */
    private int stage;
    private int forceTicks, pullTicks, portalTicks;
    private Vec3 mark = Vec3.ZERO;
    private boolean forceComing;
    private final StarfallTrial starfall = new StarfallTrial(this);
    /** Client only: how far the black hole has opened, in ticks. */
    private int holeAge, holeAgeBefore;
    /** Client only: where it was, so that it glides. */
    private Vec3 holeNow = Vec3.ZERO, holeBefore = Vec3.ZERO;

    public TheVoid(EntityType<? extends TheVoid> type, Level level) {
        super(type, level, 300);
        setCooldown(FORCE, 300);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 20).add(Attributes.ARMOR, FINAL_ARMOR).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHIELDS, 0);
        builder.define(FORCE_SIGN, 0);
        builder.define(PULLING, false);
        builder.define(GREAT, false);
        builder.define(HOLE, new org.joml.Vector3f());
    }

    /** The whole disc, with room for a jump over its edge. */
    @Override
    protected double arena() {
        return 74;
    }

    // ---------------------------------------------------------------- Feed the Black Hole
    public StarfallTrial starfall() {
        return starfall;
    }

    /** At two thirds and at one third of his health. */
    @Override
    protected boolean isHelpless() {
        return starfall.isExposed();
    }

    @Override
    protected void enterPhase(ServerLevel level, int phase) {
        endForce();
        forceComing = false;
        entityData.set(FORCE_SIGN, 0);
        pullTicks = portalTicks = 0;
        starfall.begin(level);
    }

    @Override
    public void remove(RemovalReason reason) {
        starfall.cancel();
        super.remove(reason);
    }

    void openHole(Vec3 at) {
        entityData.set(HOLE, at.toVector3f());
        entityData.set(PULLING, true);
        entityData.set(GREAT, true);
    }

    void moveHole(Vec3 to) {
        entityData.set(HOLE, to.toVector3f());
    }

    void closeHole() {
        if (!entityData.get(GREAT)) return;
        entityData.set(PULLING, false);
        entityData.set(GREAT, false);
    }

    /** The five that can break, all at once and for good. */
    void breakShields() {
        if (stage == 1) entityData.set(SHIELDS, 0);
    }

    /** The one he feeds with stars is much bigger. */
    public boolean isHoleGreat() {
        return entityData.get(GREAT);
    }

    /** 0: no danger, -1: every hit will kill in a moment, otherwise the seconds it still lasts. */
    public int forceSign() {
        return entityData.get(FORCE_SIGN);
    }

    public boolean isPulling() {
        return entityData.get(PULLING);
    }

    /** Where to draw it between two ticks. */
    public Vec3 hole(float partialTick) {
        return holeBefore.lerp(holeNow, partialTick);
    }

    /** Middle of the black hole. */
    public Vec3 hole() {
        return new Vec3(entityData.get(HOLE));
    }

    /** Client only: 0 closed, 1 fully open. */
    public float holeSize(float partialTick) {
        return Mth.lerp(partialTick, holeAgeBefore, holeAge) / HOLE_GROWS;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        holeAgeBefore = holeAge;
        holeBefore = holeNow;
        holeNow = hole();
        if (holeNow.distanceTo(holeBefore) > 2) holeBefore = holeNow; // a new one, somewhere else
        holeAge = Mth.clamp(holeAge + (isPulling() ? 1 : -2), 0, HOLE_GROWS);
    }

    // ---------------------------------------------------------------- the warning before Eternal Force
    @Override
    protected void telegraph(ServerLevel level) {
        if (!forceComing) return;
        if (tickCount % 8 == 0) playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 3.0F, 0.6F);
        level.sendParticles(ModParticles.SPORE.get(), getX(), getY() + 1.4, getZ(), 12, 1, 1.4, 1, 0);
    }

    @Override
    protected void release(ServerLevel level) {
        if (!forceComing) return;
        forceComing = false;
        forceTicks = FORCE_TICKS;
        entityData.set(FORCE_SIGN, FORCE_TICKS / 20); // the sign changes in the same moment
        setGlowingTag(true);
        getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(FORCE_SLOW);
        playSound(SoundEvents.WITHER_SPAWN, 1.0F, 1.4F);
    }

    public int shields() {
        return Math.abs(entityData.get(SHIELDS));
    }

    /** Stored as a negative count, so that clients know as well. */
    public boolean shieldsUnbreakable() {
        return entityData.get(SHIELDS) < 0;
    }

    /** Direction of the first shield in radians. Uses the world clock, which server and client share. */
    public float shieldAngle(float partialTick) {
        return ((level().getGameTime() % 90) + partialTick) * 4 * Mth.DEG_TO_RAD;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (forceTicks > 0) return; // ten seconds of nothing but the chase
        if (pullTicks == 0 && ready(FORCE, 1020 - phase() * 120)) {
            forceComing = true; // he stands still under the sign first
            startWindup(FORCE_WARNING);
        } else if (distance > 3 && distance < 18 && ready(ATTRACTION, 340 - phase() * 30)) {
            double a = random.nextDouble() * 2 * Math.PI;
            mark = ground(level, getX() + Math.cos(a) * 3, getY(), getZ() + Math.sin(a) * 3);
            pullTicks = PULL_TICKS;
            entityData.set(HOLE, mark.add(0, HOLE_HEIGHT, 0).toVector3f());
            playSound(SoundEvents.PORTAL_TRIGGER, 1.0F, 0.5F);
        } else if (pullTicks == 0 && distance < arena() && ready(PORTAL, 280 - phase() * 30)) {
            openPortals(level, target);
        } else if (distance < arena() && hasLineOfSight(target) && ready(BOLTS, 100 - phase() * 15)) { // also while his black hole pulls
            volley(level, target, 1 + 2 * phase(), 10, 5 + phase(), 1.2F);
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
    }

    // ---------------------------------------------------------------- Eternal Force
    /** Every hit kills. A raised shield takes one blow and shatters. */
    @Override
    public boolean doHurtTarget(Entity target) {
        return forceTicks > 0 ? target.hurt(damageSources().mobAttack(this), 10000) : super.doHurtTarget(target);
    }

    private void endForce() {
        forceTicks = 0;
        setGlowingTag(false);
        getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(FORCE_SLOW.id());
    }

    // ---------------------------------------------------------------- Multi-Portals
    private void openPortals(ServerLevel level, LivingEntity target) {
        portals.clear();
        double turn = random.nextDouble();
        for (int i = 0; i < PORTALS; i++) {
            double a = (i + turn) * 2 * Math.PI / PORTALS;
            Vec3 eye = target.getEyePosition(), way = new Vec3(Math.cos(a), 0, Math.sin(a));
            double reach = level.clip(new ClipContext(eye, eye.add(way.scale(7)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation().distanceTo(eye) - 1; // never behind a wall
            Vec3 spot = ground(level, target.getX() + way.x * reach, target.getY(), target.getZ() + way.z * reach);
            for (; reach > 1 && level.getBlockState(BlockPos.containing(spot).below()).getCollisionShape(level, BlockPos.containing(spot).below()).isEmpty(); reach--) // nor above nothing
                spot = ground(level, target.getX() + way.x * reach, target.getY(), target.getZ() + way.z * reach);
            portals.add(spot);
        }
        portalTicks = PORTAL_TICKS;
        setInvisible(true);
        level.sendParticles(ModParticles.DUSK.get(), getX(), getY() + 1.5, getZ(), 80, 0.5, 1.2, 0.5, 0.1);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 0.4F);
    }

    /** He is gone; all holes look the same until white sparks give away the real one. The order is random already. */
    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (starfall.tick(level, target)) return true;
        if (portalTicks <= 0) return false;
        portalTicks--;
        for (int i = 0; i < portals.size(); i++) {
            Vec3 p = portals.get(i);
            for (int k = 0; k < 10; k++) {
                double a = (k + portalTicks * 0.3) * Math.PI / 5;
                level.sendParticles(ModParticles.SHADE.get(), p.x + Math.cos(a) * 0.9, p.y + 1.4 + Math.sin(a) * 1.4, p.z, 1, 0, 0, 0, 0);
            }
            if (i == 0 && portalTicks < 14) level.sendParticles(ModParticles.HOLY.get(), p.x, p.y + 1.4, p.z, 3, 0.3, 0.7, 0.3, 0.02);
        }
        if (portalTicks > 0) return true;
        blinkTo(level, portals.get(0));
        setInvisible(false);
        for (LivingEntity foe : foes(level, 3.5)) foe.hurt(damageSources().mobAttack(this), skill(12));
        if (target != null && target.isAlive()) volley(level, target, 5, 12, 5 + phase(), 1.1F);
        return true;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return portalTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    // ---------------------------------------------------------------- Endless Attraction, shield stages
    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (stage < 2 && getHealth() <= getMaxHealth() * 0.1F) {
            stage = 2;
            entityData.set(SHIELDS, -UNBREAKABLE);
            for (LivingEntity foe : foes(level, 32)) if (foe instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.void_shields"), true);
            playSound(SoundEvents.BEACON_ACTIVATE, 2.0F, 0.5F);
        } else if (stage < 1 && getHealth() <= getMaxHealth() * 0.5F) {
            stage = 1;
            shieldLeft = SHIELD_STRENGTH * healthFactor();
            entityData.set(SHIELDS, BREAKABLE);
            playSound(SoundEvents.BEACON_ACTIVATE, 2.0F, 0.8F);
        }
        if (starfall.isActive()) return;
        if (isNoGravity()) setNoGravity(false); // the world was saved in the middle of the game
        if (forceTicks > 0) {
            level.sendParticles(ModParticles.SPORE.get(), getX(), getY() + 1.4, getZ(), 6, 0.6, 1, 0.6, 0);
            if (--forceTicks == 0) endForce();
        }
        if (pullTicks > 0) attract(level);
        entityData.set(PULLING, pullTicks > 0);
        entityData.set(FORCE_SIGN, forceComing ? -1 : Mth.positiveCeilDiv(forceTicks, 20));
    }

    /** A black hole: foes spiral in, faster the closer they are, and are lifted into it at the end. Far out a sprint still gets away. */
    private void attract(ServerLevel level) {
        pullTicks--;
        Vec3 hole = mark.add(0, HOLE_HEIGHT, 0);
        circle(level, ModParticles.SHADE.get(), mark, 4, 12); // whoever is in here when it closes gets hurt
        for (int i = 0; i < 10; i++) { // these particles fly from where the speed points back to the middle
            double a = random.nextDouble() * 2 * Math.PI, far = 4 + random.nextDouble() * 6;
            level.sendParticles(ModParticles.SHADE.get(), hole.x, hole.y - 0.6, hole.z, 0, Math.cos(a) * far, random.nextDouble() * 5 - 2.5, Math.sin(a) * far, 1);
        }
        if (pullTicks % 20 == 0) playSound(SoundEvents.PORTAL_AMBIENT, 2.0F, 0.5F);
        if (pullTicks % 2 == 0 && pullTicks < PULL_TICKS - HOLE_GROWS) for (LivingEntity foe : foes(level, 20)) {
            Vec3 to = hole.subtract(foe.position().add(0, foe.getBbHeight() / 2, 0));
            double flat = Math.hypot(to.x, to.z), far = to.length();
            double pull = Math.min(0.2 + 0.25 * Math.max(0, 1 - far / 16), far * 0.3), swirl = Math.min(flat * 0.06, 0.14);
            Vec3 in = flat < 0.05 ? Vec3.ZERO : new Vec3(to.x / flat, 0, to.z / flat);
            double lift = flat < 5 ? Mth.clamp(to.y * 0.25, -0.2, 0.32) : 0.03;
            foe.setDeltaMovement(in.x * pull - in.z * swirl, lift, in.z * pull + in.x * swirl);
            foe.resetFallDistance();
            foe.hurtMarked = true;
        }
        if (pullTicks == 0) {
            for (LivingEntity foe : foes(level, 24)) if (Math.hypot(foe.getX() - mark.x, foe.getZ() - mark.z) < 4) foe.hurt(ModDamage.of(level, ModDamage.SHADOW, this), skill(10));
            level.sendParticles(ModParticles.BLAST.get(), hole.x, hole.y, hole.z, 6, 1, 0.6, 1, 0);
            level.sendParticles(ModParticles.DUSK.get(), hole.x, hole.y, hole.z, 80, 0.2, 0.2, 0.2, 0.6);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.5F);
        }
    }
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (starfall.isPlaying()) return false;
            if (starfall.isExposed()) return super.hurt(source, amount * LordTrial.EXPOSED_DAMAGE); // shields do not help him now
        }
        if (level().isClientSide || shields() == 0 || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || isInvulnerableTo(source)) return super.hurt(source, amount);
        if (shieldsUnbreakable()) {
            if (source.getDirectEntity() instanceof Projectile projectile) {
                if (!isCovered(projectile.position())) return super.hurt(source, amount);
            } else if (source.getEntity() instanceof Player player) {
                player.displayClientMessage(Component.translatable("message.veilrealms.void_shields"), true);
            }
            playSound(SoundEvents.SHIELD_BLOCK, 1.5F, 0.5F);
            return false;
        }
        playSound(SoundEvents.SHIELD_BLOCK, 1.5F, 0.8F);
        shieldLeft -= amount;
        if (shieldLeft <= 0) {
            shieldLeft = SHIELD_STRENGTH * healthFactor();
            entityData.set(SHIELDS, shields() - 1);
            playSound(SoundEvents.SHIELD_BREAK, 2.0F, 0.6F);
        }
        if (source.getEntity() instanceof LivingEntity attacker && attacker != this) attacker.hurt(damageSources().thorns(this), Math.min(MAX_REFLECT, amount / 2));
        return false;
    }

    /** Three shields of 60 degrees each: half of the circle is open. */
    private boolean isCovered(Vec3 from) {
        double angle = Mth.atan2(from.z - getZ(), from.x - getX()) - shieldAngle(0);
        for (int i = 0; i < shields(); i++) {
            double off = Mth.wrapDegrees((angle - i * 2 * Math.PI / shields()) * Mth.RAD_TO_DEG);
            if (Math.abs(off) < 30) return true;
        }
        return false;
    }

    @Override
    protected void onReset(ServerLevel level) {
        starfall.cancel();
        endForce();
        forceComing = false;
        pullTicks = 0;
        stage = 0;
        entityData.set(SHIELDS, 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Stage", stage);
        tag.putInt("Shields", entityData.get(SHIELDS));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        stage = tag.getInt("Stage");
        entityData.set(SHIELDS, tag.getInt("Shields"));
        if (forceTicks == 0) setGlowingTag(false); // a save during Eternal Force keeps the glow but not the skill
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ENDERMAN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDERMAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDERMAN_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.4F;
    }

    @Override
    protected void forget(net.minecraft.server.level.ServerPlayer player) {
        starfall.forget(player);
    }
}