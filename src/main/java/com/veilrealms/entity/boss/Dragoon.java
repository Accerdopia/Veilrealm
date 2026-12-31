package com.veilrealms.entity.boss;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.registry.ModEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Third of the Sky Islands: a dragon of storm, healed by eight crystals on the pillars around his nest. */
public class Dragoon extends RealmBoss {
    public static final int PILLARS = 8;
    /** Distance of the pillars from the altar; the building uses the same number. */
    public static final double PILLAR_RING = 34;
    /** Health in every second. All eight together heal more than most weapons do: they have to go first. */
    private static final float HEAL_PER_CRYSTAL = 5;
    private static final int END = 0, TAIL = 1, CLAW = 2, WING = 3, BREATH = 4, DIVE = 5;
    private static final int GATHER = 40, STORM = 190, WARNING = 45;
    /** The crystals float this far above the pillars; lower, the edge of the pillar hides them from everybody on the ground. */
    private static final int FLOAT = 3;
    private static final double BEAM = 20, FINALE = 44, FINALE_WIDTH = 4;

    private static final EntityDataAccessor<Boolean> FLAPPING = SynchedEntityData.defineId(Dragoon.class, EntityDataSerializers.BOOLEAN);

    private enum Move { NONE, BREATH, RISE, DIVE, WING, CLAW, TAIL, END }

    private Move move = Move.NONE;
    private int moveTicks, divesLeft;
    private Vec3 aim = new Vec3(0, 0, 1), mark = Vec3.ZERO, line = new Vec3(1, 0, 0);

    public Dragoon(EntityType<? extends Dragoon> type, Level level) {
        super(type, level, 260);
        setCooldown(END, 0);
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 900).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.ATTACK_DAMAGE, 16).add(Attributes.ARMOR, 7).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 44).add(Attributes.STEP_HEIGHT, 1.6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLAPPING, false);
    }

    public boolean isFlapping() {
        return entityData.get(FLAPPING);
    }

    // ---------------------------------------------------------------- the crystals
    private List<StormCrystal> crystals(ServerLevel level) {
        BlockPos middle = home() == null ? blockPosition() : home();
        return level.getEntitiesOfClass(StormCrystal.class, new AABB(middle).inflate(StormCrystal.REACH), LivingEntity::isAlive);
    }

    @Override
    public void beginAwakening(BlockPos home) {
        super.beginAwakening(home);
        if (level() instanceof ServerLevel level) raiseCrystals(level);
    }

    /** One on top of every pillar around home; places without a pillar stay empty. */
    private void raiseCrystals(ServerLevel level) {
        crystals(level).forEach(StormCrystal::discard);
        if (home() == null) return;
        for (int i = 0; i < PILLARS; i++) {
            double a = (i + 0.5) * 2 * Math.PI / PILLARS;
            BlockPos p = BlockPos.containing(home().getX() + 0.5 + Math.cos(a) * PILLAR_RING, home().getY() + 34, home().getZ() + 0.5 + Math.sin(a) * PILLAR_RING);
            while (p.getY() > home().getY() + 6 && level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) p = p.below();
            if (p.getY() <= home().getY() + 6) continue;
            StormCrystal crystal = ModEntities.STORM_CRYSTAL.get().create(level);
            if (crystal == null) continue;
            crystal.moveTo(p.getX() + 0.5, p.getY() + FLOAT, p.getZ() + 0.5, 0, 0);
            level.addFreshEntity(crystal);
        }
    }

    @Override
    protected void upkeep(ServerLevel level, @Nullable LivingEntity target) {
        if (move == Move.NONE && isNoGravity()) setNoGravity(false); // the world was saved in the middle of a flight
        if (tickCount % 20 == 0 && getHealth() < getMaxHealth()) heal(crystals(level).size() * HEAL_PER_CRYSTAL * healthFactor());
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && dead) crystals(level).forEach(StormCrystal::discard);
    }

    // ---------------------------------------------------------------- choosing
    @Override
    protected double arena() {
        return 64;
    }

    @Override
    protected void fight(ServerLevel level, LivingEntity target, double distance) {
        if (phase() == 3 && distance < 36 && ready(END, 1000)) {
            begin(Move.END, target);
            mark = home() == null ? position() : Vec3.atBottomCenterOf(home());
            setNoGravity(true);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.6F);
        } else if (distance < 6 && ready(TAIL, 190)) {
            begin(Move.TAIL, target);
        } else if (distance < 7 && ready(CLAW, 120)) {
            begin(Move.CLAW, target);
        } else if (distance < 14 && ready(WING, 280)) {
            begin(Move.WING, target);
            playSound(SoundEvents.BREEZE_INHALE, 4, 0.5F);
        } else if (distance < BEAM && hasLineOfSight(target) && ready(BREATH, 210 - phase() * 15)) {
            begin(Move.BREATH, target);
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3, 1.6F);
        } else if (distance < 34 && ready(DIVE, 240 - phase() * 20)) {
            divesLeft = 2;
            takeOff(target);
        }
    }

    private void begin(Move next, LivingEntity target) {
        move = next;
        moveTicks = 0;
        aim = towards(target);
    }

    private Vec3 towards(LivingEntity target) {
        return target.getBoundingBox().getCenter().subtract(getEyePosition()).normalize();
    }

    private void face(Vec3 way) {
        Ghastanious.face(this, way);
    }

    private DamageSource lightning() {
        return level().damageSources().source(DamageTypes.LIGHTNING_BOLT, this);
    }

    private void strike(LivingEntity foe, DamageSource source, float damage) {
        foe.invulnerableTime = 0;
        foe.hurt(source, skill(damage));
    }

    @Override
    protected boolean act(ServerLevel level, @Nullable LivingEntity target) {
        entityData.set(FLAPPING, move == Move.WING);
        if (move == Move.NONE) return false;
        moveTicks++;
        switch (move) {
            case BREATH -> thunderBreath(level, target);
            case RISE -> rise(level, target);
            case DIVE -> dive(level, target);
            case WING -> tempestWing(level);
            case CLAW -> voltageClaw(level, target);
            case TAIL -> stormTail(level);
            case END -> endOfTempest(level, target);
            default -> {}
        }
        return true;
    }

    // ---------------------------------------------------------------- Thunder Breath
    /** The beam turns slowly after its victim and leaves the ground under current. */
    private void thunderBreath(ServerLevel level, @Nullable LivingEntity target) {
        if (target != null && target.isAlive()) aim = aim.lerp(towards(target), moveTicks < 14 ? 0.2 : 0.055).normalize();
        face(aim);
        Vec3 mouth = getEyePosition().add(new Vec3(aim.x, 0, aim.z).normalize().scale(3.2));
        if (moveTicks < 14) {
            level.sendParticles(ModParticles.VOLT.get(), mouth.x, mouth.y, mouth.z, 6, 0.4, 0.4, 0.4, 0.1);
            return;
        }
        for (double d = 0; d < BEAM; d += 0.6) {
            Vec3 p = mouth.add(aim.scale(d));
            double wide = 0.12 + d * 0.035;
            level.sendParticles(ModParticles.VOLT.get(), p.x, p.y, p.z, 2, wide, wide, wide, 0.02);
            if (moveTicks % 3 == 0 && d % 1.8 < 0.6) level.sendParticles(ModParticles.HOLY.get(), p.x, p.y, p.z, 1, wide, wide, wide, 0);
        }
        if (moveTicks % 6 == 0) {
            playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1, 1.7F);
            double far = 6 + moveTicks % 18 / 2.0;
            Vec3 at = ground(level, mouth.x + aim.x * far, getY(), mouth.z + aim.z * far);
            if (Ghastanious.stands(level, at)) MagicCircle.place(level, this, MagicCircle.Kind.FIELD, at, 1.8, 6, skill(1.5F));
        }
        if (moveTicks % 8 == 0) for (LivingEntity foe : foes(level, BEAM + 4)) {
            Vec3 to = foe.getBoundingBox().getCenter().subtract(getEyePosition());
            if (to.normalize().dot(aim) > (to.length() < 5 ? 0.8 : 0.95) && hasLineOfSight(foe)) strike(foe, lightning(), 3.5F);
        }
        if (moveTicks >= 78) move = Move.NONE;
    }

    // ---------------------------------------------------------------- Flash Dive
    private void takeOff(LivingEntity target) {
        begin(Move.RISE, target);
        setNoGravity(true);
        double side = random.nextBoolean() ? 1.3 : -1.3;
        Vec3 away = position().subtract(target.position()).multiply(1, 0, 1).normalize().yRot((float) side);
        mark = target.position().add(away.scale(13)).add(0, 9, 0);
        playSound(SoundEvents.ENDER_DRAGON_FLAP, 4, 1.2F);
    }

    private void rise(ServerLevel level, @Nullable LivingEntity target) {
        Vec3 way = mark.subtract(position());
        setDeltaMovement(way.scale(0.16));
        hasImpulse = true;
        if (target != null) face(target.position().subtract(position()));
        level.sendParticles(ModParticles.VOLT.get(), getX(), getY() + 1.5, getZ(), 6, 1, 1, 1, 0.1);
        if (moveTicks < 20 || target == null) {
            if (target == null && moveTicks > 40) land();
            return;
        }
        mark = ground(level, target.getX(), target.getY(), target.getZ());
        move = Move.DIVE;
        moveTicks = 0;
        playSound(SoundEvents.PHANTOM_SWOOP, 4, 0.7F);
    }

    /** Straight at the place where the victim was; the trail of sparks stays for a moment. */
    private void dive(ServerLevel level, @Nullable LivingEntity target) {
        Vec3 way = mark.subtract(position());
        setDeltaMovement(way.normalize().scale(Math.min(1.7, way.length())));
        hasImpulse = true;
        face(way);
        level.sendParticles(ModParticles.VOLT.get(), getX(), getY() + 1.5, getZ(), 24, 0.8, 0.8, 0.8, 0.05);
        level.sendParticles(ModParticles.HOLY.get(), getX(), getY() + 1.5, getZ(), 5, 0.4, 0.4, 0.4, 0);
        if (way.length() > 2 && moveTicks < 24 && !(onGround() && moveTicks > 4) && !(horizontalCollision && moveTicks > 4)) return;
        MagicCircle.flash(level, position());
        level.sendParticles(ModParticles.BLAST.get(), getX(), getY() + 0.5, getZ(), 8, 2, 0.3, 2, 0);
        ring(level, ModParticles.VOLT.get(), 4.5);
        for (LivingEntity foe : foes(level, 5.5)) {
            strike(foe, damageSources().mobAttack(this), 9);
            push(foe, 1.0, 0.5);
        }
        if (--divesLeft > 0 && target != null && target.isAlive()) takeOff(target);
        else land();
    }

    private void land() {
        move = Move.NONE;
        setNoGravity(false);
        setDeltaMovement(Vec3.ZERO);
    }

    private void push(LivingEntity foe, double flat, double up) {
        Vec3 away = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
        foe.setDeltaMovement(away.x * flat, up, away.z * flat);
        foe.hurtMarked = true;
    }

    // ---------------------------------------------------------------- Tempest Wing
    /** More than a second of storm. Whoever flies or jumps is blown away just the same. */
    private void tempestWing(ServerLevel level) {
        if (moveTicks < 14) {
            face(aim);
            ring(level, ModParticles.MIST.get(), 5);
            return;
        }
        if (moveTicks % 8 == 6) playSound(SoundEvents.ENDER_DRAGON_FLAP, 5, 0.6F);
        for (int i = 0; i < 10; i++) {
            double a = random.nextDouble() * 2 * Math.PI, r = 2 + random.nextDouble() * 6;
            level.sendParticles(ModParticles.MIST.get(), getX() + Math.cos(a) * r, getY() + 0.3 + random.nextDouble() * 2.5, getZ() + Math.sin(a) * r, 0, Math.cos(a), 0.05, Math.sin(a), 0.9);
        }
        if (moveTicks % 2 == 0) for (LivingEntity foe : foes(level, 17)) {
            if (moveTicks == 14) {
                strike(foe, damageSources().mobAttack(this), 4);
                foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
            }
            push(foe, 0.75 - distanceTo(foe) * 0.02, foe.onGround() ? 0.16 : 0.05);
        }
        if (moveTicks >= 40) move = Move.NONE;
    }

    // ---------------------------------------------------------------- Voltage Claw
    private void voltageClaw(ServerLevel level, @Nullable LivingEntity target) {
        if (target != null && moveTicks < 20) {
            aim = aim.lerp(towards(target), 0.3).normalize();
            Vec3 step = distanceTo(target) > 4 ? new Vec3(aim.x, 0, aim.z).normalize().scale(0.3) : Vec3.ZERO;
            setDeltaMovement(step.x, getDeltaMovement().y, step.z);
        }
        face(aim);
        if (moveTicks == 6 || moveTicks == 14) {
            boolean first = moveTicks == 6;
            swinging = false;
            swing(first ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
            for (int i = -6; i <= 6; i++) {
                Vec3 p = getEyePosition().add(aim.yRot(i * 0.12F * (first ? 1 : -1)).scale(4.2));
                level.sendParticles(ModParticles.VOLT.get(), p.x, p.y - 1.4 + i * (first ? 0.15 : -0.15), p.z, 3, 0.1, 0.1, 0.1, 0.05);
            }
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 2, first ? 0.7F : 0.9F);
            for (LivingEntity foe : foes(level, 7.5)) {
                Vec3 to = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
                if (to.dot(new Vec3(aim.x, 0, aim.z).normalize()) > 0.35) strike(foe, damageSources().mobAttack(this), 5);
            }
        } else if (moveTicks == 26) {
            wave(level, 7, 8);
        }
        if (moveTicks >= 32) move = Move.NONE;
    }

    /** A ring of lightning around him. */
    private void wave(ServerLevel level, double radius, float damage) {
        for (double r = 2; r <= radius; r += 1.2) circle(level, ModParticles.VOLT.get(), position(), r, (int) (r * 8));
        level.sendParticles(ModParticles.BLAST.get(), getX(), getY() + 0.3, getZ(), 8, radius / 2, 0.1, radius / 2, 0);
        playSound(SoundEvents.LIGHTNING_BOLT_IMPACT, 3, 0.8F);
        for (LivingEntity foe : foes(level, radius + 1)) {
            if (Math.abs(foe.getY() - getY()) > 3) continue;
            strike(foe, lightning(), damage);
            push(foe, 0.9, 0.4);
        }
    }

    // ---------------------------------------------------------------- Storm Tail
    private void stormTail(ServerLevel level) {
        if (moveTicks <= 9) {
            ring(level, ModParticles.GOLD.get(), 6.5);
            return;
        }
        if (moveTicks <= 19) { // once around
            float yaw = getYRot() + 36;
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
        if (moveTicks == 13) {
            playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.5F);
            for (LivingEntity foe : foes(level, 7.5)) {
                strike(foe, damageSources().mobAttack(this), 7);
                push(foe, 1.3, 0.45);
            }
            for (int i = 0; i < 7; i++) {
                double a = i * 2 * Math.PI / 7;
                thunder(level, position().add(Math.cos(a) * 8, 0, Math.sin(a) * 8), 6);
            }
        }
        if (moveTicks >= 24) move = Move.NONE;
    }

    private void thunder(ServerLevel level, Vec3 at, float damage) {
        MagicCircle.place(level, this, MagicCircle.Kind.THUNDER, ground(level, at.x, at.y, at.z), 2.3, 20, skill(damage));
    }

    // ---------------------------------------------------------------- End of Tempest
    /** Up into the eye of a storm, lightning and whirlwinds everywhere, and at last one stroke through the whole arena. */
    private void endOfTempest(ServerLevel level, @Nullable LivingEntity target) {
        Vec3 way = mark.add(0, 13, 0).subtract(position());
        setDeltaMovement(way.scale(0.12));
        hasImpulse = true;
        if (target != null) face(target.position().subtract(position()));
        if (moveTicks % 14 == 0) playSound(SoundEvents.ENDER_DRAGON_FLAP, 5, 0.7F);
        if (moveTicks == 5) MagicCircle.place(level, this, MagicCircle.Kind.SEAL, mark.add(0, 21, 0), 15, 0, 0).lasting(STORM + WARNING + 20).tint(0x9DB4FF);
        if (moveTicks == GATHER) for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + 0.7;
            MagicCircle storm = MagicCircle.place(level, this, MagicCircle.Kind.TORNADO, ground(level, mark.x + Math.cos(a) * 12, mark.y, mark.z + Math.sin(a) * 12), 1.9, 10, skill(5)).lasting(STORM - GATHER);
            if (target != null) storm.chase(target);
        }
        if (moveTicks > GATHER && moveTicks < STORM && moveTicks % 10 == 0) {
            for (LivingEntity foe : foes(level, 40)) thunder(level, foe.position().add(random.nextGaussian(), 0, random.nextGaussian()), 7);
            for (int i = 0; i < 3; i++) thunder(level, mark.add(random.nextGaussian() * 9, 0, random.nextGaussian() * 9), 7);
        }
        if (moveTicks == STORM) {
            if (target != null) {
                Vec3 to = target.position().subtract(mark).multiply(1, 0, 1);
                if (to.length() > 1) line = to.normalize();
            }
            playSound(SoundEvents.WARDEN_SONIC_CHARGE, 6, 0.5F);
        }
        if (moveTicks > STORM && moveTicks < STORM + WARNING) { // the lane that is about to be struck
            for (double d = -FINALE; d <= FINALE; d += 1.6) for (int side = -1; side <= 1; side += 2) {
                Vec3 p = mark.add(line.scale(d)).add(line.yRot(Mth.HALF_PI).scale(side * FINALE_WIDTH));
                level.sendParticles(ModParticles.HOLY.get(), p.x, p.y + 0.3, p.z, 1, 0, 0, 0, 0);
                if (moveTicks % 3 == 0) level.sendParticles(ModParticles.VOLT.get(), mark.x + line.x * d, mark.y + 0.3, mark.z + line.z * d, 2, FINALE_WIDTH / 2, 0.1, FINALE_WIDTH / 2, 0);
            }
        }
        if (moveTicks == STORM + WARNING) {
            for (double d = -FINALE; d <= FINALE; d += 4) {
                Vec3 p = mark.add(line.scale(d));
                MagicCircle.flash(level, p);
                level.sendParticles(ModParticles.GREAT_BLAST.get(), p.x, p.y + 1, p.z, 1, 0, 0, 0, 0);
                level.sendParticles(ModParticles.VOLT.get(), p.x, p.y + 2, p.z, 60, 2, 2, 2, 0.5);
            }
            for (LivingEntity foe : foes(level, 60)) {
                Vec3 to = foe.position().subtract(mark).multiply(1, 0, 1);
                if (Math.abs(to.dot(line)) < FINALE + 1 && Math.abs(to.dot(line.yRot(Mth.HALF_PI))) < FINALE_WIDTH + 0.4) strike(foe, lightning(), 20);
            }
        }
        if (moveTicks >= STORM + WARNING + 15) land();
    }

    // ---------------------------------------------------------------- housekeeping
    @Override
    protected void onReset(ServerLevel level) {
        land();
        raiseCrystals(level);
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
        return 1.1F;
    }
}
