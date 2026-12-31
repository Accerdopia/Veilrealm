package com.veilrealms.entity.wild;

import com.veilrealms.item.DragonArmorItem;
import com.veilrealms.registry.ModItems;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A dragon that can become a friend. It is raised from an egg, or beaten until it is exhausted and then fed.
 * Grown up and saddled, it carries two through the air and breathes what its breed breathes.
 */
public class Drake extends Beast {
    private static final EntityDataAccessor<Float> GROWTH = SynchedEntityData.defineId(Drake.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> BREATHING = SynchedEntityData.defineId(Drake.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> BREATH = SynchedEntityData.defineId(Drake.class, EntityDataSerializers.INT);

    /** Ticks from the egg to a grown dragon, without feeding. */
    public static final int CHILDHOOD = 36000;
    public static final int REACH = 14;
    /** How much of its size shows on the model, see the renderer. */
    public static final float SIZE = 1.6F;
    private static final float HATCHLING = 0.24F, TIRED = 0.3F;
    private static final int REST = 700, SHED = 6000, FULL = 100;

    public final DragonBreed breed;
    private float breath = FULL;
    private boolean holdsBreath, holdsFast;
    /** Of the mind of a dragon that nobody rides. */
    private boolean wantsBreath;
    private int exhausted, shed;
    @Nullable
    private BlockPos nest;

    public Drake(EntityType<? extends Drake> type, Level level, DragonBreed breed) {
        super(type, level);
        this.breed = breed;
        xpReward = 30;
        getNavigation().setCanFloat(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GROWTH, 1F);
        builder.define(BREATHING, false);
        builder.define(BREATH, FULL);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(3, new Breathe());
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.35, true));
        goalSelector.addGoal(5, new AirGoals.Soar(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this));
    }

    // ---------------------------------------------------------------- what makes it a dragon
    @Override
    public Item food() {
        return breed.food();
    }

    @Override
    public int seats() {
        return 2;
    }

    @Override
    protected Item saddle() {
        return ModItems.DRAGON_SADDLE.get();
    }

    @Override
    public boolean flies() {
        return true;
    }

    @Override
    protected boolean timid() {
        return false;
    }

    @Override
    protected double flightSpeed() {
        return breed.speed;
    }

    @Override
    protected float turnSpeed() {
        return isFlying() ? 7 : 10;
    }

    @Override
    protected boolean canHurry() {
        return entityData.get(BREATH) > 4;
    }

    @Override
    protected Vec3 seat(int index) {
        return new Vec3(0, breed.back * SIZE * getAgeScale(), 0.15 - index * 0.95);
    }

    /** Grows without steps, not from small to big at once. */
    @Override
    public float getAgeScale() {
        return entityData.get(GROWTH);
    }

    private void updateGrowth() {
        float grown = getAge() >= 0 ? 1 : Mth.clamp(HATCHLING + (1 - HATCHLING) * (1 + getAge() / (float) CHILDHOOD), HATCHLING, 1);
        if (Math.abs(grown - entityData.get(GROWTH)) > 0.004F || grown == 1 && entityData.get(GROWTH) != 1) entityData.set(GROWTH, grown);
    }

    @Override
    public void setBaby(boolean baby) {
        setAge(baby ? -CHILDHOOD : 0);
        updateGrowth();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (GROWTH.equals(key)) refreshDimensions();
    }

    // ---------------------------------------------------------------- wild ones
    @Nullable
    public BlockPos nest() {
        return nest;
    }

    /** Stays near this place and watches over it. */
    public void guard(BlockPos nest) {
        this.nest = nest;
        restrictTo(nest, 20);
        setPersistenceRequired();
    }

    public boolean isExhausted() {
        return level().isClientSide ? !isTame() && isInSittingPose() : exhausted > 0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // a wild one gives up before it dies, so that nobody kills it by accident
        if (!level().isClientSide && !isTame() && !isBaby() && exhausted == 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            boolean hit = super.hurt(source, Math.min(amount, Math.max(0.5F, getHealth() - getMaxHealth() * 0.12F)));
            if (isAlive() && getHealth() < getMaxHealth() * TIRED) exhaust();
            return hit;
        }
        return super.hurt(source, amount);
    }

    private void exhaust() {
        exhausted = REST;
        invulnerableTime = 40;
        setTarget(null);
        wantsBreath = false;
        setFlying(false);
        getNavigation().stop();
        setInSittingPose(true);
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 0.8F, 0.6F);
        for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(24))) player.displayClientMessage(Component.translatable("message.veilrealms.dragon.tired", getDisplayName(), new ItemStack(food()).getHoverName()), true);
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || exhausted > 0;
    }

    @Override
    protected InteractionResult feedStranger(Player player, InteractionHand hand, ItemStack held) {
        if (!isBaby() && !isExhausted()) {
            if (!level().isClientSide) player.displayClientMessage(Component.translatable("message.veilrealms.dragon.proud", getDisplayName()), true);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.feedStranger(player, hand, held);
    }

    @Override
    public void befriend(Player player) {
        super.befriend(player);
        exhausted = 0;
        nest = null;
        clearRestriction();
        setInSittingPose(false);
        setHealth(Math.max(getHealth(), getMaxHealth() * 0.6F));
    }

    // ---------------------------------------------------------------- things it wears, and its scales
    @Override
    public boolean canUseSlot(EquipmentSlot slot) {
        return true;
    }

    @Override
    public boolean isBodyArmorItem(ItemStack stack) {
        return stack.getItem() instanceof DragonArmorItem;
    }

    @Override
    protected InteractionResult special(Player player, InteractionHand hand, ItemStack held) {
        if (!isTame()) return InteractionResult.PASS;
        boolean client = level().isClientSide, owner = isOwnedBy(player);
        if (owner && isBodyArmorItem(held) && !isBaby() && !isWearingBodyArmor()) {
            if (!client) {
                setBodyArmorItem(held.copyWithCount(1));
                held.consume(1, player);
                playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1, 0.8F);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (owner && held.is(Items.SHEARS) && isWearingBodyArmor() && !isVehicle()) {
            if (!client) {
                spawnAtLocation(getBodyArmorItem());
                setBodyArmorItem(ItemStack.EMPTY);
                playSound(SoundEvents.ARMOR_UNEQUIP_WOLF, 1, 0.8F);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.is(Items.BRUSH)) {
            if (client) return InteractionResult.SUCCESS;
            playSound(SoundEvents.BRUSH_GENERIC, 1, 1);
            if (shed > 0) player.displayClientMessage(Component.translatable("message.veilrealms.dragon.no_scales", getDisplayName()), true);
            else {
                shed = SHED;
                spawnAtLocation(new ItemStack(ModItems.DRAGON_SCALE.get(), 1 + random.nextInt(2)));
                held.hurtAndBreak(2, player, LivingEntity.getSlotForHand(hand));
                pet(player);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    // ---------------------------------------------------------------- eggs
    /** Two dragons do not get a young one but an egg. */
    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal mate) {
        DragonEgg egg = DragonEgg.lay(level, position(), breed);
        egg.setOwner(getOwnerUUID());
        finalizeSpawnChildFromBreeding(level, mate, null);
        setAge(24000);
        mate.setAge(24000);
        playSound(SoundEvents.CHICKEN_EGG, 1.2F, 0.5F);
    }

    // ---------------------------------------------------------------- the breath
    /** What the rider presses. */
    public void hold(boolean breath, boolean fast) {
        holdsBreath = breath;
        holdsFast = fast;
    }

    public boolean isBreathing() {
        return entityData.get(BREATHING);
    }

    /** 0 to 100. */
    public int breath() {
        return entityData.get(BREATH);
    }

    public Vec3 mouth() {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        double size = getAgeScale() * SIZE;
        return position().add(ahead.scale(1.9 * size)).add(0, (breed.back + 0.3) * size, 0);
    }

    public Vec3 breathWay() {
        LivingEntity rider = getControllingPassenger();
        if (rider != null) return rider.getLookAngle();
        LivingEntity target = getTarget();
        return target != null ? target.position().add(0, target.getBbHeight() * 0.5, 0).subtract(mouth()).normalize() : calculateViewVector(getXRot(), yHeadRot);
    }

    private void breathe(ServerLevel level) {
        Vec3 from = mouth(), way = breathWay();
        LivingEntity master = getControllingPassenger() != null ? getControllingPassenger() : getOwner();
        double reach = REACH * Mth.lerp(getAgeScale(), 0.4, 1);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach + 2), LivingEntity::isAlive)) {
            if (e == this || hasPassenger(e)) continue;
            Vec3 to = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(from);
            double far = to.length();
            if (far > reach + e.getBbWidth() || far > 1.5 && to.scale(1 / far).dot(way) < 0.84 || !hasLineOfSight(e)) continue;
            if (isFriend(e)) {
                if (breed == DragonBreed.VERDANT) {
                    e.heal(1.5F);
                    if (level.random.nextInt(3) == 0) level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY(1), e.getZ(), 1, 0.3, 0.2, 0.3, 0);
                }
                continue;
            }
            if (!isTame() && !(e instanceof Player) && e != getTarget()) continue;
            float damage = breed.breath * Mth.lerp(getAgeScale(), 0.25F, 1);
            if (!e.hurt(damageSources().indirectMagic(this, master == null ? this : master), damage)) continue;
            switch (breed) {
                case VERDANT -> effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 1);
                case EMBER -> e.igniteForSeconds(5);
                case ASTRAL -> {
                    if (e.getMaxHealth() <= 100) effect(e, MobEffects.LEVITATION, 15, 1);
                }
                case LUNAR -> {
                    effect(e, MobEffects.WEAKNESS, 80, 0);
                    effect(e, MobEffects.GLOWING, 100, 0);
                }
                case RIME -> {
                    effect(e, MobEffects.MOVEMENT_SLOWDOWN, 60, 3);
                    if (e.canFreeze()) e.setTicksFrozen(Math.min(e.getTicksFrozen() + 60, e.getTicksRequiredToFreeze() + 40));
                }
                case STORM -> jump(level, e, damage * 0.6F, master);
                case SPORE -> effect(e, MobEffects.POISON, 100, 1);
            }
        }
        for (int i = 0; i < 3; i++) touch(level, from, way.add((random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.4, (random.nextDouble() - 0.5) * 0.5).normalize(), reach);
    }

    private static void effect(LivingEntity e, net.minecraft.core.Holder<MobEffect> effect, int ticks, int level) {
        e.addEffect(new MobEffectInstance(effect, ticks, level));
    }

    /** The lightning goes on to the two nearest others. */
    private void jump(ServerLevel level, LivingEntity from, float damage, @Nullable LivingEntity master) {
        List<LivingEntity> next = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(5), e -> e != from && e != this && e.isAlive() && !isFriend(e) && !hasPassenger(e) && e instanceof net.minecraft.world.entity.monster.Enemy));
        next.sort(java.util.Comparator.comparingDouble(from::distanceToSqr));
        for (LivingEntity e : next.subList(0, Math.min(2, next.size()))) {
            e.hurt(damageSources().indirectMagic(this, master == null ? this : master), damage);
            Vec3 a = from.getBoundingBox().getCenter(), b = e.getBoundingBox().getCenter();
            for (int i = 0; i <= 6; i++) {
                Vec3 p = a.lerp(b, i / 6.0);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0);
            }
        }
    }

    /** What the breath does to the ground it reaches. Only things that harm no building. */
    private void touch(ServerLevel level, Vec3 from, Vec3 way, double reach) {
        if (!isTame()) return;
        var hit = level.clip(new net.minecraft.world.level.ClipContext(from, from.add(way.scale(reach)), net.minecraft.world.level.ClipContext.Block.OUTLINE, breed == DragonBreed.RIME ? net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY : net.minecraft.world.level.ClipContext.Fluid.NONE, this));
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        BlockPos p = hit.getBlockPos();
        BlockState state = level.getBlockState(p);
        if (breed == DragonBreed.VERDANT) {
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                BlockState s = level.getBlockState(q);
                if (s.getBlock() instanceof CropBlock crop && !crop.isMaxAge(s) && s.getBlock() instanceof BonemealableBlock grows && random.nextInt(6) == 0) {
                    grows.performBonemeal(level, random, q.immutable(), s);
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, q.getX() + 0.5, q.getY() + 0.4, q.getZ() + 0.5, 3, 0.3, 0.2, 0.3, 0);
                }
            }
        } else if (breed == DragonBreed.RIME && state.is(Blocks.WATER) && level.getBlockState(p.above()).isAir()) {
            level.setBlockAndUpdate(p, Blocks.FROSTED_ICE.defaultBlockState());
            level.scheduleTick(p, Blocks.FROSTED_ICE, 60 + random.nextInt(60));
        }
    }

    /** Whom it never harms: its owner, everybody's animals, and other players unless they started it. */
    private boolean isFriend(LivingEntity e) {
        if (!isTame()) return e instanceof Drake other && other.breed == breed;
        if (e == getOwner() || isAlliedTo(e)) return true;
        if (e instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return true;
        if (e == getTarget()) return false;
        return e instanceof Player || !(e instanceof net.minecraft.world.entity.monster.Enemy);
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return !(target instanceof OwnableEntity pet && pet.getOwnerUUID() != null) && !(target instanceof Player player && owner instanceof Player other && !other.canHarmPlayer(player)) && !(target instanceof net.minecraft.world.entity.decoration.ArmorStand);
    }

    /** How the breath looks: small square things of the game itself. */
    private void show() {
        Vec3 from = mouth(), way = breathWay();
        double size = getAgeScale();
        for (int i = 0; i < 4; i++) {
            Vec3 v = way.add((random.nextDouble() - 0.5) * 0.22, (random.nextDouble() - 0.5) * 0.22, (random.nextDouble() - 0.5) * 0.22).scale((0.5 + random.nextDouble() * 0.35) * Mth.lerp(size, 0.4, 1)).add(getDeltaMovement());
            ParticleOptions p = switch (breed) {
                case VERDANT -> i == 0 ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.CHERRY_LEAVES;
                case EMBER -> i == 0 ? ParticleTypes.LAVA : i == 1 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME;
                case ASTRAL -> i < 2 ? ParticleTypes.DRAGON_BREATH : ParticleTypes.REVERSE_PORTAL;
                case LUNAR -> i < 2 ? ParticleTypes.END_ROD : ParticleTypes.FIREWORK;
                case RIME -> i == 0 ? new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()) : ParticleTypes.SNOWFLAKE;
                case STORM -> i == 0 ? ParticleTypes.GLOW : ParticleTypes.ELECTRIC_SPARK;
                case SPORE -> i == 0 ? ParticleTypes.ITEM_SLIME : i == 1 ? ParticleTypes.WARPED_SPORE : ParticleTypes.SNEEZE;
            };
            level().addParticle(p, from.x, from.y, from.z, v.x, v.y, v.z);
        }
    }

    private SoundEvent breathSound() {
        return switch (breed) {
            case VERDANT -> SoundEvents.AZALEA_LEAVES_PLACE;
            case EMBER -> SoundEvents.FIRECHARGE_USE;
            case ASTRAL -> SoundEvents.ENDER_DRAGON_SHOOT;
            case LUNAR -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case RIME -> SoundEvents.PLAYER_HURT_FREEZE;
            case STORM -> SoundEvents.TRIDENT_RETURN;
            case SPORE -> SoundEvents.SLIME_ATTACK;
        };
    }

    // ---------------------------------------------------------------- what the rider gets
    private void bless(LivingEntity rider) {
        switch (breed) {
            case VERDANT -> give(rider, MobEffects.REGENERATION, 0);
            case EMBER -> give(rider, MobEffects.FIRE_RESISTANCE, 0);
            case ASTRAL -> give(rider, MobEffects.SLOW_FALLING, 0);
            case LUNAR -> give(rider, MobEffects.NIGHT_VISION, 0);
            case RIME -> give(rider, MobEffects.DAMAGE_RESISTANCE, 0);
            case STORM -> give(rider, MobEffects.DIG_SPEED, 1);
            case SPORE -> {
                rider.removeEffect(MobEffects.POISON);
                give(rider, MobEffects.ABSORPTION, 0);
            }
        }
    }

    private static void give(LivingEntity rider, net.minecraft.core.Holder<MobEffect> effect, int level) {
        if (effect == MobEffects.ABSORPTION && rider.hasEffect(effect)) return; // it would fill up again and again
        rider.addEffect(new MobEffectInstance(effect, effect == MobEffects.ABSORPTION ? 600 : 300, level, true, false, true));
    }

    // ---------------------------------------------------------------- every tick
    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            if (isBreathing()) show();
            return;
        }
        ServerLevel level = (ServerLevel) level();
        if (tickCount % 20 == 0) updateGrowth();
        if (shed > 0) shed--;
        if (isTame() && isFlying() && !isVehicle()) comeDown();
        if (exhausted > 0 && --exhausted == 0 && !isTame()) { // it gets up and flies off
            setInSittingPose(false);
            heal(getMaxHealth() * 0.4F);
        }
        boolean ridden = hasControllingPassenger();
        if (!ridden) holdsBreath = holdsFast = false;
        boolean blows = (ridden ? holdsBreath : wantsBreath) && breath > 0 && !isBaby() && (isBreathing() || breath > 12);
        if (blows != isBreathing()) entityData.set(BREATHING, blows);
        if (blows) {
            breath = Math.max(0, breath - 1.5F);
            if (tickCount % 6 == 0) breathe(level);
            if (tickCount % 5 == 0) playSound(breathSound(), 0.8F, 0.6F + random.nextFloat() * 0.3F);
        } else if (ridden && holdsFast && isFlying()) breath = Math.max(0, breath - 0.35F);
        else breath = Math.min(FULL, breath + 0.6F);
        if (tickCount % 5 == 0) entityData.set(BREATH, Math.round(breath));
        if (tickCount % 40 == 0) for (Entity rider : getPassengers()) if (rider instanceof LivingEntity living) bless(living);
        if (isFlying() && tickCount % 14 == 0) playSound(SoundEvents.ENDER_DRAGON_FLAP, 0.45F, 1.1F + random.nextFloat() * 0.2F);
        if (breed == DragonBreed.EMBER && isInLava() && ridden) setDeltaMovement(getDeltaMovement().add(0, 0.05, 0));
    }

    /** Its rider got off in the air: it flies to its owner and lands there. It never lands in the void. */
    private void comeDown() {
        LivingEntity owner = getOwner();
        if (onGround()) {
            setFlying(false);
            return;
        }
        boolean far = owner != null && !isOrderedToSit() && distanceTo(owner) < 64 && position().subtract(owner.position()).horizontalDistance() > 6;
        double ground = AirGoals.ground(this, position());
        if (far) AirGoals.steer(this, owner.position().add(0, 4, 0), flightSpeed());
        else if (!Double.isNaN(ground)) AirGoals.steer(this, new Vec3(getX(), ground - 1, getZ()), 0.35);
    }

    /** Blows at what it fights while that is in front of it and not too close. */
    private class Breathe extends Goal {
        private int left, pause = 60;

        Breathe() {
            setFlags(EnumSet.of(Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            if (pause > 0) pause--;
            return pause == 0 && target != null && target.isAlive() && !isBaby() && !isVehicle() && breath > 60 && distanceTo(target) < REACH - 2 && hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            return left > 0 && getTarget() != null && getTarget().isAlive();
        }

        @Override
        public void start() {
            left = 34;
            wantsBreath = true;
        }

        @Override
        public void tick() {
            left--;
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            Vec3 to = target.position().subtract(position());
            setYRot(Mth.approachDegrees(getYRot(), (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90, 12));
            yBodyRot = getYRot();
        }

        @Override
        public void stop() {
            wantsBreath = false;
            pause = 60;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    // ---------------------------------------------------------------- sounds and saving
    @Override
    protected SoundEvent getAmbientSound() {
        return isBaby() ? SoundEvents.PARROT_IMITATE_ENDER_DRAGON : SoundEvents.ENDER_DRAGON_AMBIENT;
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
    public int getAmbientSoundInterval() {
        return 320;
    }

    @Override
    protected float getSoundVolume() {
        return 0.5F;
    }

    @Override
    public float getVoicePitch() {
        return (isBaby() ? 1.5F : 1.15F) + (random.nextFloat() - 0.5F) * 0.15F;
    }

    @Override
    public boolean isAffectedByPotions() {
        return true;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return !(breed == DragonBreed.SPORE && effect.is(MobEffects.POISON)) && super.canBeAffected(effect);
    }

    @Override
    public boolean canFreeze() {
        return breed != DragonBreed.RIME && super.canFreeze();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Shed", shed);
        tag.putInt("Exhausted", exhausted);
        if (nest != null) tag.put("Nest", NbtUtils.writeBlockPos(nest));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        shed = tag.getInt("Shed");
        exhausted = tag.getInt("Exhausted");
        if (exhausted > 0) setInSittingPose(true);
        NbtUtils.readBlockPos(tag, "Nest").ifPresent(this::guard);
        updateGrowth();
    }
}
