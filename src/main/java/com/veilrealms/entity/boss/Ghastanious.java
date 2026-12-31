package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.entity.SkyMissile;
import com.veilrealms.registry.ModItems;
import java.util.HashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Second of the Sky Islands: a ghast that rains fire, and at 30% health a burning man with a dagger, ARMAGEDDON. */
public class Ghastanious extends RealmBoss {
    /** Length of one charge in ticks. */
    static final int CHARGE = 9;
    private static final float CHANGE_AT = 0.3F, HEALED_TO = 0.7F, FURY = 2;
    private static final double RAIN_RADIUS = 20, CHARGE_SPEED = 1.5;
    private static final int GUN = 0, RAIN = 1, HELL = 2, DAGGER = 3, ECHOES = 4;
    private static final int GUN_TICKS = 44, RAIN_TICKS = 110, CHANGE_TICKS = 70, AIM = 13, CHARGES = 3, HIGH_TICKS = 220, LOW_TICKS = 120;
    private static final EntityDataAccessor<Boolean> CHANGED = SynchedEntityData.defineId(Ghastanious.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SHIELDED = SynchedEntityData.defineId(Ghastanious.class, EntityDataSerializers.BOOLEAN);
    /** What gets through the shield. */
    public static final float THROUGH_SHIELD = 0.5F;
    private static final AttributeModifier FURY_DAMAGE = new AttributeModifier(Veilrealms.id("armageddon"), FURY - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private final Set<Integer> struck = new HashSet<>();
    private final CraterTrials trials = new CraterTrials(this);
    private int gunTicks, rainTicks, changeTicks, chargesLeft, step, flight;
    private double angle;
    private Vec3 way = Vec3.ZERO;

    public Ghastanious(EntityType<? extends Ghastanious> type, Level level) {
        super(type, level, 220);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 800).add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHANGED, false).define(SHIELDED, true);
    }

    public boolean isShielded() {
        return entityData.get(SHIELDED) && !isArmageddon();
    }

    public CraterTrials trials() {
        return trials;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!isShielded() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (level() instanceof ServerLevel level && source.getEntity() != null && invulnerableTime <= 10) {
            level.sendParticles(ModParticles.GOLD.get(), getX(), getY() + 2, getZ(), 8, 2, 1.6, 2, 0.2);
            playSound(SoundEvents.SHIELD_BLOCK, 1, 0.6F);
        }
        return super.hurt(source, amount * THROUGH_SHIELD);
    }

    public boolean isArmageddon() {
        return entityData.get(CHANGED);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CHANGED.equals(key)) refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return isArmageddon() ? EntityDimensions.scalable(0.8F, 2.4F).withEyeHeight(2.1F) : super.getDefaultDimensions(pose);
    }

    @Override
    protected boolean mayMelee() {
        return isArmageddon();
    }

    /** Without the bonus of the real one: his strength is set by his own numbers. */
    static ItemStack dagger() {
        ItemStack dagger = new ItemStack(ModItems.INFERNO_DAGGER.get());
        dagger.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        return dagger;
    }

    /** Twice as strong once he has changed. */
    private float power(float damage) {
        return skill(damage) * (isArmageddon() ? FURY : 1);
    }

    @Override
    protected double arena() {
        return 57;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        // bombs that cover the whole crater are enough at one time
        boolean bombs = trials.current() == CraterTrials.Trial.BOMBS, busy = trials.current() != null;
        if (isArmageddon()) {
            if (bombs) return;
            if (distance < 24 && ready(ECHOES, 300)) {
                int copies = 2 + party();
                for (int i = 0; i < copies; i++) {
                    double a = (i + random.nextDouble() * 0.5) * 2 * Math.PI / copies;
                    Vec3 at = ground(level, target.getX() + Math.cos(a) * 7, target.getY(), target.getZ() + Math.sin(a) * 7);
                    if (stands(level, at)) BossEcho.leave(level, this, at, power(3));
                }
                playSound(SoundEvents.BLAZE_AMBIENT, 3, 0.5F);
            } else if (distance < 20 && ready(DAGGER, 100 - phase() * 15)) {
                chargesLeft = CHARGES;
                step = 0;
                playSound(SoundEvents.BLAZE_SHOOT, 2, 0.6F);
            }
            return;
        }
        fly(level, target);
        if (bombs) return;
        if (!busy && phase() >= 2 && distance < 34 && ready(HELL, 760)) {
            startWindup(30);
            playSound(SoundEvents.GHAST_WARN, 4, 0.6F);
        } else if (!busy && rainTicks == 0 && distance < 34 && ready(RAIN, 420)) {
            rainTicks = RAIN_TICKS;
            playSound(SoundEvents.GHAST_SCREAM, 4, 0.6F);
        } else if (distance < 34 && hasLineOfSight(target) && ready(GUN, 130 - phase() * 15)) {
            gunTicks = GUN_TICKS;
            playSound(SoundEvents.GHAST_WARN, 4, 1);
        }
    }

    // ---------------------------------------------------------------- the ghast in the air
    /** High up most of the time; now and then he comes down to where a sword can reach him. */
    private void fly(ServerLevel level, LivingEntity target) {
        flight = (flight + 1) % (HIGH_TICKS + LOW_TICKS);
        boolean low = flight > HIGH_TICKS || trials.shieldBroken();
        angle += 0.012;
        double far = low ? 3.5 : 10;
        Vec3 goal = target.position().add(Math.cos(angle) * far, 0, Math.sin(angle) * far);
        if (home() != null) {
            Vec3 middle = Vec3.atBottomCenterOf(home()), out = goal.subtract(middle).multiply(1, 0, 1);
            if (out.length() > 34) goal = middle.add(out.normalize().scale(34));
        }
        goal = goal.add(0, low ? 0.4 : 7, 0);
        Vec3 to = goal.subtract(position()), speed = getDeltaMovement().scale(0.85).add(to.scale(Math.min(1, 0.05 / Math.max(0.01, to.length()))));
        setDeltaMovement(speed.length() > 0.32 ? speed.normalize().scale(0.32) : speed);
        hasImpulse = true;
        face(this, target.position().subtract(position()));
    }

    static void face(Mob mob, Vec3 way) {
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        mob.setYRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
    }

    // ---------------------------------------------------------------- Hellfire Judgement
    @Override
    protected void telegraph(ServerLevel level) {
        setDeltaMovement(getDeltaMovement().scale(0.8));
        ring(level, ModParticles.EMBER.get(), 3);
    }

    /** Four circles for every player, and three servants for every player out of each circle. */
    @Override
    protected void release(ServerLevel level) {
        LivingEntity target = getTarget();
        Vec3 middle = target == null ? position() : target.position();
        int circles = 4 * party();
        for (int i = 0; i < circles; i++) {
            double a = (i + random.nextDouble() * 0.4) * 2 * Math.PI / circles, r = 6 + i % 3 * 3.5;
            Vec3 at = ground(level, middle.x + Math.cos(a) * r, middle.y, middle.z + Math.sin(a) * r);
            if (!stands(level, at)) at = ground(level, middle.x, middle.y, middle.z);
            MagicCircle.place(level, this, MagicCircle.Kind.SUMMON, at, 2, 24, 0).servants(3 * party());
        }
        playSound(SoundEvents.EVOKER_PREPARE_SUMMON, 4, 0.5F);
    }

    static boolean stands(ServerLevel level, Vec3 at) {
        BlockPos below = BlockPos.containing(at).below();
        return !level.getBlockState(below).getCollisionShape(level, below).isEmpty();
    }

    // ---------------------------------------------------------------- everything that lasts
    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        if (changeTicks > 0) {
            change(level);
            return true;
        }
        if (target == null || !target.isAlive()) {
            gunTicks = chargesLeft = 0;
            return false;
        }
        if (gunTicks > 0) {
            machinegun(level, target);
            return true;
        }
        if (chargesLeft > 0) {
            daggerCharge(level, target);
            return true;
        }
        return false;
    }

    /** Fireball machinegun: twenty balls in two seconds. */
    private void machinegun(ServerLevel level, LivingEntity target) {
        gunTicks--;
        setDeltaMovement(getDeltaMovement().scale(0.85));
        Vec3 aim = target.getBoundingBox().getCenter().add(target.getDeltaMovement().multiply(5, 0, 5)).subtract(mouth());
        face(this, aim);
        if (gunTicks > GUN_TICKS - 8 || gunTicks % 2 != 0) return;
        Vec3 spread = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(0.05);
        level.addFreshEntity(new SkyMissile(this, SkyMissile.Kind.FIREBALL, power(2.5F), mouth(), aim.normalize().add(spread), 1.5F));
        playSound(SoundEvents.GHAST_SHOOT, 1.2F, 1.4F);
    }

    private Vec3 mouth() {
        Vec3 front = Vec3.directionFromRotation(0, getYRot());
        return position().add(0, getBbHeight() * 0.45, 0).add(front.scale(getBbWidth() / 2 + 0.3));
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (!isArmageddon() && changeTicks == 0 && getHealth() <= getMaxHealth() * CHANGE_AT) beginChange();
        if (changeTicks == 0) trials.tick(level, target);
        entityData.set(SHIELDED, !isArmageddon() && !trials.shieldBroken());
        if (rainTicks <= 0) return;
        rainTicks--;
        if (target == null) return;
        // Meteor rain: most fall around the players, some anywhere within twenty blocks
        if (rainTicks % 5 == 0) {
            boolean anywhere = random.nextInt(3) == 0;
            LivingEntity foe = foes(level, 40).stream().skip(random.nextInt(Math.max(1, foes(level, 40).size()))).findFirst().orElse(target);
            double a = random.nextDouble() * 2 * Math.PI, r = anywhere ? Math.sqrt(random.nextDouble()) * RAIN_RADIUS : random.nextDouble() * 5;
            Vec3 at = ground(level, (anywhere ? getX() : foe.getX()) + Math.cos(a) * r, foe.getY(), (anywhere ? getZ() : foe.getZ()) + Math.sin(a) * r);
            MagicCircle.place(level, this, MagicCircle.Kind.METEOR, at, 3, 30, power(12));
        }
    }

    // ---------------------------------------------------------------- Inferno Calamity
    private void beginChange() {
        changeTicks = CHANGE_TICKS;
        gunTicks = rainTicks = chargesLeft = 0;
        trials.cancel();
        playSound(SoundEvents.GHAST_DEATH, 5, 0.5F);
    }

    /** He cannot die before he has changed, no matter how hard the last blow was. */
    @Override
    public void die(DamageSource source) {
        if (isArmageddon() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || level().isClientSide) {
            super.die(source);
            return;
        }
        setHealth(1);
        if (changeTicks == 0) beginChange();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return changeTicks > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    private void change(ServerLevel level) {
        changeTicks--;
        Vec3 floor = ground(level, getX(), getY(), getZ());
        if (!stands(level, floor) && home() != null) floor = Vec3.atBottomCenterOf(home());
        for (int i = 0; i < 6 && !stands(level, floor); i++) floor = ground(level, getX(), getY() - 6 * i, getZ());
        Vec3 down = floor.subtract(position());
        setDeltaMovement(down.scale(0.08));
        double share = 1 - changeTicks / (double) CHANGE_TICKS;
        level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 1.5, getZ(), 20, 1.6 - share, 1.6 - share, 1.6 - share, 0.05 + share * 0.2);
        circle(level, ModParticles.MAGMA.get(), position(), 4 * (1 - share) + 0.5, 6);
        setHealth(Math.max(getHealth(), (float) (getMaxHealth() * HEALED_TO * share)));
        if (changeTicks > 0) return;
        become(true);
        setPos(floor.x, floor.y + 0.1, floor.z);
        setDeltaMovement(Vec3.ZERO);
        setHealth(getMaxHealth() * HEALED_TO);
        restartPhases();
        level.sendParticles(ModParticles.GREAT_BLAST.get(), getX(), getY() + 1, getZ(), 3, 1, 1, 1, 0);
        level.sendParticles(ModParticles.EMBER.get(), getX(), getY() + 1, getZ(), 200, 1, 1, 1, 0.4);
        playSound(SoundEvents.WITHER_SPAWN, 2, 0.7F);
    }

    /** Shape, name and strength. */
    private void become(boolean armageddon) {
        entityData.set(CHANGED, armageddon);
        refreshDimensions();
        setNoGravity(!armageddon);
        setItemSlot(EquipmentSlot.MAINHAND, armageddon ? dagger() : ItemStack.EMPTY);
        setDropChance(EquipmentSlot.MAINHAND, 0);
        rename(armageddon ? Component.translatable("entity.veilrealms.armageddon") : null);
        var strength = getAttribute(Attributes.ATTACK_DAMAGE);
        strength.removeModifier(FURY_DAMAGE.id());
        if (armageddon) strength.addPermanentModifier(FURY_DAMAGE);
    }

    // ---------------------------------------------------------------- Inferno Dagger
    private void daggerCharge(ServerLevel level, LivingEntity target) {
        step++;
        if (step < AIM) {
            way = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            face(this, way);
            setDeltaMovement(0, getDeltaMovement().y, 0);
            for (int i = 1; i < 12; i += 2) level.sendParticles(ModParticles.EMBER.get(), getX() + way.x * i, getY() + 0.2, getZ() + way.z * i, 1, 0.1, 0, 0.1, 0);
            if (step == 1) struck.clear();
        } else if (step >= AIM + CHARGE || !charge(level, this, way, power(6), struck, step)) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            chargesLeft--;
            step = 4; // the next one comes faster
            struck.clear();
        }
    }

    /** One tick of a charge that cuts everybody on the way once and leaves fire behind. False when it has to end. */
    static boolean charge(ServerLevel level, Mob mob, Vec3 way, float damage, Set<Integer> struck, int step) {
        Vec3 next = mob.position().add(way.scale(CHARGE_SPEED * 1.4));
        if (!stands(level, ground(level, next.x, next.y, next.z)) || mob.horizontalCollision && step > AIM + 2) return false;
        mob.setDeltaMovement(way.x * CHARGE_SPEED, Math.min(0, mob.getDeltaMovement().y), way.z * CHARGE_SPEED);
        mob.hasImpulse = true;
        level.sendParticles(ModParticles.EMBER.get(), mob.getX(), mob.getY() + 1, mob.getZ(), 8, 0.3, 0.6, 0.3, 0.03);
        if (step % 2 == 0) MagicCircle.place(level, mob, MagicCircle.Kind.FIRE, ground(level, mob.getX(), mob.getY(), mob.getZ()), 1.3, 4, damage * 0.2F);
        if (step % 4 == 0) mob.playSound(SoundEvents.FIRECHARGE_USE, 1, 1.4F);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().expandTowards(way.scale(CHARGE_SPEED)).inflate(0.7), e -> e.isAlive() && MagicCircle.isEnemy(mob, e))) {
            if (!struck.add(e.getId())) continue;
            if (mob instanceof Ghastanious) e.invulnerableTime = 0; // a copy that was faster must not take the force out of the real blow
            e.hurt(mob.damageSources().mobAttack(mob), damage);
            e.igniteForSeconds(4);
            mob.swing(InteractionHand.MAIN_HAND);
        }
        return true;
    }

    // ---------------------------------------------------------------- housekeeping
    @Override
    protected void onReset(ServerLevel level) {
        gunTicks = rainTicks = changeTicks = chargesLeft = 0;
        trials.reset();
        become(false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Armageddon", isArmageddon());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        become(tag.getBoolean("Armageddon"));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isArmageddon() ? SoundEvents.BLAZE_AMBIENT : SoundEvents.GHAST_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return isArmageddon() ? SoundEvents.BLAZE_HURT : SoundEvents.GHAST_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BLAZE_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }
}
