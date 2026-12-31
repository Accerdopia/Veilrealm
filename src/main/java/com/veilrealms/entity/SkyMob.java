package com.veilrealms.entity;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.Veilrealms;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** The storm creatures of the Sky Islands. */
public abstract class SkyMob extends Monster {
    private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, Veilrealms.id("sky_ground"));
    private static final int MOST_NEARBY = 4;

    protected SkyMob(EntityType<? extends SkyMob> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** The sun never leaves this realm, so light cannot keep them away. Instead they need wild ground: built floors are safe. */
    public static boolean canSpawn(EntityType<? extends SkyMob> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (reason == MobSpawnType.SPAWNER) return true;
        return level.getBlockState(pos.below()).is(GROUND) && level.getEntitiesOfClass(SkyMob.class, new net.minecraft.world.phys.AABB(pos).inflate(40)).size() < MOST_NEARBY;
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, net.minecraft.world.level.LevelReader level) {
        return 0; // monsters otherwise refuse bright places
    }

    // ---------------------------------------------------------------- flying
    /** Steers straight through the air. There is nothing to walk around up there, so it needs no paths. */
    abstract static class Flyer extends SkyMob {
        @Nullable
        private Vec3 anchor;
        private final double side = random.nextBoolean() ? 1 : -1;

        Flyer(EntityType<? extends Flyer> type, Level level) {
            super(type, level);
            setNoGravity(true);
        }

        /** Where to be now, with a target. */
        protected abstract Vec3 wanted(LivingEntity target);

        protected abstract double speed();

        /** A point on a circle that this creature follows around the middle. */
        protected final Vec3 around(Vec3 middle, double radius, double up, double pace) {
            double a = (tickCount * pace + getId() * 37) * side;
            return middle.add(Math.cos(a) * radius, up + Math.sin(tickCount * 0.05) * 0.8, Math.sin(a) * radius);
        }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            if (anchor == null) anchor = position().add(0, 5, 0);
            LivingEntity target = getTarget();
            boolean fighting = target != null && target.isAlive();
            Vec3 way = (fighting ? wanted(target) : around(anchor, 7, 0, 0.02)).subtract(position());
            double length = way.length(), fast = fighting ? speed() : speed() * 0.45;
            if (length > 0.01) setDeltaMovement(getDeltaMovement().scale(0.86).add(way.scale(Math.min(fast, length * 0.2) / length * 0.14)));
            Vec3 facing = fighting && !facesForward() ? target.position().subtract(position()) : getDeltaMovement();
            if (facing.horizontalDistanceSqr() > 1.0E-4) {
                setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(facing.z, facing.x) * Mth.RAD_TO_DEG) - 90, 14));
                yBodyRot = yHeadRot = getYRot();
            }
        }

        /** Looks where it flies instead of at its target. */
        protected boolean facesForward() {
            return false;
        }

        @Override
        public void travel(Vec3 input) {
            if (isControlledByLocalInstance()) {
                move(MoverType.SELF, getDeltaMovement());
                if (horizontalCollision) setDeltaMovement(getDeltaMovement().add(0, 0.06, 0)); // over the hill
            }
            calculateEntityAnimation(false);
        }

        @Override
        public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
            return false;
        }

        @Override
        protected void checkFallDamage(double y, boolean onGround, net.minecraft.world.level.block.state.BlockState state, BlockPos pos) {}

        @Override
        public boolean onClimbable() {
            return false;
        }

        @Override
        public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            if (anchor != null) tag.put("Anchor", newDoubleList(anchor.x, anchor.y, anchor.z));
        }

        @Override
        public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            var a = tag.getList("Anchor", net.minecraft.nbt.Tag.TAG_DOUBLE);
            if (a.size() == 3) anchor = new Vec3(a.getDouble(0), a.getDouble(1), a.getDouble(2));
        }
    }

    /** A small angry cloud. Its gusts hardly hurt, but they throw you off the island. */
    public static class Zephyr extends Flyer {
        private static final int EVERY = 55;
        private int breath = EVERY;

        public Zephyr(EntityType<? extends Zephyr> type, Level level) {
            super(type, level);
            xpReward = 8;
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 22).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 28);
        }

        @Override
        protected Vec3 wanted(LivingEntity target) {
            return around(target.position(), 9, 4, 0.025);
        }

        @Override
        protected double speed() {
            return 0.32;
        }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive() || distanceTo(target) > 20 || !hasLineOfSight(target)) return;
            if (--breath > 0) return;
            breath = EVERY + random.nextInt(20);
            var gust = EntityType.BREEZE_WIND_CHARGE.create(level());
            if (gust == null) return;
            gust.setOwner(this);
            gust.moveTo(getX(), getY() + 0.4, getZ());
            Vec3 aim = target.position().add(0, target.getBbHeight() * 0.4, 0).subtract(gust.position());
            gust.shoot(aim.x, aim.y, aim.z, 0.9F, 3);
            level().addFreshEntity(gust);
            playSound(SoundEvents.BREEZE_SHOOT, 1.2F, 1.2F);
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide && random.nextInt(4) == 0) level().addParticle(ModParticles.MIST.get(), getRandomX(0.7), getRandomY(), getRandomZ(0.7), 0, -0.02, 0);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.BREEZE_IDLE_AIR;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.BREEZE_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.BREEZE_DEATH;
        }
    }

    /** A thunderbird. It circles above, screams, and dives. Between two dives it is out of reach for a sword. */
    public static class Stormhawk extends Flyer {
        private static final int CIRCLE = 70, DIVE = 45;
        private int clock = CIRCLE;
        private boolean diving;

        public Stormhawk(EntityType<? extends Stormhawk> type, Level level) {
            super(type, level);
            xpReward = 10;
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 32).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 2).add(Attributes.FOLLOW_RANGE, 32);
        }

        @Override
        protected Vec3 wanted(LivingEntity target) {
            return diving ? target.position().add(0, target.getBbHeight() * 0.5, 0) : around(target.position(), 10, 8, 0.05);
        }

        @Override
        protected double speed() {
            return diving ? 0.95 : 0.55;
        }

        @Override
        protected boolean facesForward() {
            return true;
        }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            LivingEntity target = getTarget();
            if (target == null || !target.isAlive()) {
                diving = false;
                clock = CIRCLE;
                return;
            }
            clock--;
            if (diving) {
                boolean hit = getBoundingBox().inflate(0.5).intersects(target.getBoundingBox());
                if (hit) doHurtTarget(target);
                if (hit || clock <= 0) {
                    diving = false;
                    clock = CIRCLE + random.nextInt(40);
                    setDeltaMovement(getDeltaMovement().add(0, 0.35, 0));
                }
            } else if (clock <= 0 && hasLineOfSight(target)) {
                diving = true;
                clock = DIVE;
                playSound(SoundEvents.PHANTOM_SWOOP, 2.0F, 0.8F);
            }
        }

        @Override
        public boolean doHurtTarget(Entity target) {
            boolean hurt = super.doHurtTarget(target);
            if (hurt && level() instanceof ServerLevel server) {
                server.sendParticles(ModParticles.VOLT.get(), target.getX(), target.getY() + 1, target.getZ(), 25, 0.4, 0.6, 0.4, 0.3);
                playSound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 1, 1.6F);
            }
            return hurt;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.PHANTOM_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.PHANTOM_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.PHANTOM_DEATH;
        }
    }

    /** The stone guards of the old temples. They call the lightning onto the spot where you stand: keep moving. */
    public static class TempleSentinel extends SkyMob {
        private static final int EVERY = 130, WARNING = 26;
        private static final double STRIKE = 2.5;
        private static final float DAMAGE = 9;
        private int clock = 60;
        @Nullable
        private Vec3 mark;

        public TempleSentinel(EntityType<? extends TempleSentinel> type, Level level) {
            super(type, level);
            xpReward = 25;
        }

        public static AttributeSupplier.Builder attributes() {
            return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 90).add(Attributes.MOVEMENT_SPEED, 0.24).add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.ARMOR, 10)
                    .add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ATTACK_KNOCKBACK, 0.6).add(Attributes.FOLLOW_RANGE, 22).add(Attributes.STEP_HEIGHT, 1.1);
        }

        @Override
        protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
            goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
            goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        }

        @Override
        protected void customServerAiStep() {
            super.customServerAiStep();
            ServerLevel level = (ServerLevel) level();
            LivingEntity target = getTarget();
            clock--;
            if (mark == null) {
                if (clock > 0 || target == null || !target.isAlive() || distanceTo(target) > 16 || !hasLineOfSight(target)) return;
                mark = target.position();
                clock = WARNING;
                playSound(SoundEvents.TRIDENT_THUNDER.value(), 0.5F, 1.8F);
                return;
            }
            for (int i = 0; i < 8; i++) {
                double a = (i + clock * 0.2) * Math.PI / 4;
                level.sendParticles(ModParticles.VOLT.get(), mark.x + Math.cos(a) * STRIKE, mark.y + 0.15, mark.z + Math.sin(a) * STRIKE, 1, 0, 0, 0, 0);
            }
            if (clock > 0) return;
            var bolt = EntityType.LIGHTNING_BOLT.create(level);
            if (bolt != null) {
                bolt.moveTo(mark);
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
            }
            var area = new net.minecraft.world.phys.AABB(mark, mark).inflate(STRIKE, 2, STRIKE);
            List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && (e instanceof Player || e == target) && Math.hypot(e.getX() - mark.x, e.getZ() - mark.z) < STRIKE);
            for (LivingEntity e : hit) e.hurt(damageSources().source(net.minecraft.world.damagesource.DamageTypes.LIGHTNING_BOLT, bolt == null ? this : bolt, this), DAMAGE);
            mark = null;
            clock = EVERY;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.DEEPSLATE_STEP;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.DEEPSLATE_BRICKS_HIT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.DEEPSLATE_BRICKS_BREAK;
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 0.6F;
        }
    }
}
