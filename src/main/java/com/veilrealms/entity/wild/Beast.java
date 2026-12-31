package com.veilrealms.entity.wild;

import com.veilrealms.entity.boss.RealmBoss;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What all animals and dragons of this mod share: they are tamed with their favourite food, sit when their owner sneaks and clicks,
 * can be petted, and some can be ridden, on the ground or through the air.
 * What is special about each is in {@link Animals} and {@link Drake}.
 */
public abstract class Beast extends TamableAnimal implements PlayerRideableJumping {
    private static final EntityDataAccessor<Boolean> SADDLED = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FLYING = SynchedEntityData.defineId(Beast.class, EntityDataSerializers.BOOLEAN);
    private static final byte PETTED = 70, TRICK = 71;

    /** Counts down, for the picture only. */
    public int petted, trick;
    /** Of whoever holds the reins. Only that player's own game knows them. */
    public boolean reinsUp, reinsDown, reinsFast;
    private boolean riddenFlight;
    private float leap;
    private int fearNote;

    protected Beast(EntityType<? extends Beast> type, Level level) {
        super(type, level);
    }

    // ---------------------------------------------------------------- what each kind decides
    /** What it is tamed, healed and bred with. */
    public abstract Item food();

    /** Mean number of times it has to be fed before it trusts somebody. */
    protected int shyness() {
        return 3;
    }

    /** How many can ride on it, 0 for none. */
    public int seats() {
        return 0;
    }

    /** What has to be put on it before anybody can steer it. Null if it needs nothing. */
    @Nullable
    protected Item saddle() {
        return Items.SADDLE;
    }

    /** Height of the back in blocks, for one that is grown up, and how far the first rider sits in front of the middle. */
    protected Vec3 seat(int index) {
        return new Vec3(0, getBbHeight() * 0.8, -0.6 * index);
    }

    public boolean flies() {
        return false;
    }

    /** Blocks per tick in the air when ridden. */
    protected double flightSpeed() {
        return 0.4;
    }

    /** Height of its jump when ridden, 0 for none. */
    protected double leapPower() {
        return 0;
    }

    /** The very own thing of this animal. PASS lets the common rules decide. */
    protected InteractionResult special(Player player, InteractionHand hand, ItemStack held) {
        return InteractionResult.PASS;
    }

    protected ParticleOptions petParticle() {
        return net.minecraft.core.particles.ParticleTypes.HEART;
    }

    // ---------------------------------------------------------------- basics
    public static AttributeSupplier.Builder stats(double health, double speed, double damage) {
        return createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.ATTACK_DAMAGE, damage).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.STEP_HEIGHT, 1.0);
    }

    /** Any solid ground with room above it, in every world. */
    public static boolean canSpawn(EntityType<? extends Beast> type, LevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        BlockState ground = level.getBlockState(pos.below());
        return ground.isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP) && level.getFluidState(pos).isEmpty() && !ground.is(net.minecraft.world.level.block.Blocks.BEDROCK);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SADDLED, false);
        builder.define(FLYING, false);
    }

    /** Goals 0 to 9 are taken here; the individual animals add theirs in between. */
    @Override
    protected void registerGoals() {
        if (!floats()) {
            goalSelector.addGoal(0, new FloatGoal(this));
            goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.2, 8, 3));
            goalSelector.addGoal(7, new FollowParentGoal(this, 1.1));
            goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.9));
        } else {
            goalSelector.addGoal(6, new AirGoals.Follow(this));
            goalSelector.addGoal(8, new AirGoals.Wander(this));
        }
        goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        if (timid()) goalSelector.addGoal(1, new TamableAnimalPanicGoal(1.5));
        goalSelector.addGoal(3, new BreedGoal(this, 1.0));
        goalSelector.addGoal(4, new TemptGoal(this, 1.1, s -> isFood(s), false));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    protected boolean timid() {
        return true;
    }

    /** Lives in the air and never touches the ground by itself. Dragons fly too, but walk as well. */
    public boolean floats() {
        return false;
    }

    /** Sits down on the ground when told to, instead of standing still in the air. */
    protected boolean perches() {
        return true;
    }

    /** How high above the ground it likes to be, if it {@link #floats}. */
    public double cruise() {
        return 3;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(food());
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        Beast child = (Beast) getType().create(level);
        if (child != null && isTame()) {
            child.setOwnerUUID(getOwnerUUID());
            child.setTame(true, true);
        }
        return child;
    }

    @Override
    public boolean canMate(net.minecraft.world.entity.animal.Animal other) {
        return other != this && other.getType() == getType() && isTame() && ((Beast) other).isTame() && isInLove() && other.isInLove();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    public boolean isSaddled() {
        return entityData.get(SADDLED);
    }

    public void setSaddled(boolean on) {
        entityData.set(SADDLED, on);
    }

    /** In the air right now, whoever steers. */
    public boolean isFlying() {
        return hasControllingPassenger() && isControlledByLocalInstance() ? riddenFlight : entityData.get(FLYING);
    }

    public void setFlying(boolean on) {
        entityData.set(FLYING, on);
        riddenFlight = on;
    }

    /** Dragons are guarded by nobody, animals neither: only the owner tells one to sit. */
    @Override
    public void tame(Player player) {
        super.tame(player);
        if (!level().isClientSide) {
            setPersistenceRequired();
            BeastFriends.add(player, getType());
        }
    }

    // ---------------------------------------------------------------- touching it
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof com.veilrealms.item.BeastWhistleItem) return InteractionResult.PASS; // the whistle does it
        InteractionResult own = special(player, hand, held);
        if (own != InteractionResult.PASS) return own;
        boolean client = level().isClientSide;
        if (isFood(held)) {
            if (!isTame()) return feedStranger(player, hand, held);
            if (getHealth() < getMaxHealth()) {
                if (!client) {
                    usePlayerItem(player, hand, held);
                    heal(Math.max(4, getMaxHealth() * 0.15F));
                    munch();
                }
                return InteractionResult.sidedSuccess(client);
            }
            return super.mobInteract(player, hand); // breeding, or growing up
        }
        if (!isTame() || hand != InteractionHand.MAIN_HAND) return super.mobInteract(player, hand);
        boolean owner = isOwnedBy(player);
        if (seats() > 0 && saddle() != null && held.is(saddle()) && !isSaddled() && !isBaby() && owner) {
            if (!client) {
                held.consume(1, player);
                setSaddled(true);
                playSound(SoundEvents.HORSE_SADDLE, 0.7F, 1);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (owner && isSaddled() && saddle() != null && held.is(Items.SHEARS) && !isVehicle()) {
            if (!client) {
                setSaddled(false);
                spawnAtLocation(saddle());
                playSound(SoundEvents.SHEEP_SHEAR, 1, 1);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (player.isSecondaryUseActive()) {
            if (!owner) return InteractionResult.PASS;
            if (!client) order(player, !isOrderedToSit());
            return InteractionResult.sidedSuccess(client);
        }
        if (mayMount(player)) {
            if (!client) {
                setOrderedToSit(false);
                setInSittingPose(false);
                player.setYRot(getYRot());
                player.startRiding(this);
            }
            return InteractionResult.sidedSuccess(client);
        }
        if (held.isEmpty()) {
            pet(player);
            return InteractionResult.sidedSuccess(client);
        }
        return super.mobInteract(player, hand);
    }

    protected InteractionResult feedStranger(Player player, InteractionHand hand, ItemStack held) {
        if (!level().isClientSide) {
            usePlayerItem(player, hand, held);
            munch();
            boolean trusts = random.nextInt(shyness()) == 0 && !net.neoforged.neoforge.event.EventHooks.onAnimalTame(this, player);
            if (trusts) befriend(player);
            else level().broadcastEntityEvent(this, (byte) 6);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public void befriend(Player player) {
        tame(player);
        setTarget(null);
        navigation.stop();
        level().broadcastEntityEvent(this, (byte) 7);
        player.displayClientMessage(Component.translatable("message.veilrealms.beast.tamed", getDisplayName()), true);
    }

    protected void munch() {
        playSound(SoundEvents.GENERIC_EAT, 0.8F, 0.8F + random.nextFloat() * 0.4F);
    }

    public void order(Player player, boolean sit) {
        setOrderedToSit(sit);
        jumping = false;
        navigation.stop();
        setTarget(null);
        player.displayClientMessage(Component.translatable(sit ? "message.veilrealms.beast.stays" : "message.veilrealms.beast.follows", getDisplayName()), true);
    }

    protected void pet(Player player) {
        if (level().isClientSide || petted > 0) return;
        petted = 30;
        heal(1);
        level().broadcastEntityEvent(this, PETTED);
        playAmbientSound();
    }

    /** Lets everybody around see its little trick. */
    protected void showTrick() {
        level().broadcastEntityEvent(this, TRICK);
        trick = 30;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == PETTED) {
            petted = 30;
            for (int i = 0; i < 5; i++) level().addParticle(petParticle(), getRandomX(0.8), getY() + getBbHeight() * (0.8 + random.nextDouble() * 0.4), getRandomZ(0.8), 0, 0.04, 0);
        } else if (id == TRICK) trick = 30;
        else super.handleEntityEvent(id);
    }

    // ---------------------------------------------------------------- riding
    public boolean mayMount(Player player) {
        return seats() > 0 && isTame() && !isBaby() && (saddle() == null || isSaddled()) && getPassengers().size() < seats() && !player.isPassenger();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < Math.max(1, seats());
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        if (seats() > 0 && (saddle() == null || isSaddled()) && getFirstPassenger() instanceof Player player) return player;
        return super.getControllingPassenger();
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || hasControllingPassenger();
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return seat(Math.max(0, getPassengers().indexOf(passenger))).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        if (passenger instanceof LivingEntity rider && !(passenger instanceof Player)) rider.yBodyRot = yBodyRot;
    }

    /** Turns the body towards where the rider looks, heavy ones slowly. */
    protected float turnSpeed() {
        return 20;
    }

    @Override
    protected void tickRidden(Player player, Vec3 input) {
        super.tickRidden(player, input);
        float yaw = Mth.approachDegrees(getYRot(), player.getYRot(), turnSpeed());
        setRot(yaw, Mth.clamp(player.getXRot() * (isFlying() ? 0.8F : 0.4F), -50, 50));
        yRotO = yBodyRot = yHeadRot = getYRot();
        if (!isControlledByLocalInstance()) return;
        if (flies()) {
            if (reinsUp && !riddenFlight) {
                riddenFlight = true;
                setDeltaMovement(getDeltaMovement().add(0, 0.5, 0));
                hasImpulse = true;
            } else if (!riddenFlight && !onGround() && fallDistance > 1.5) riddenFlight = true;
            else if (riddenFlight && onGround() && !reinsUp) riddenFlight = false;
        }
        if (onGround() && leap > 0) {
            Vec3 speed = getDeltaMovement(), way = Vec3.directionFromRotation(0, getYRot());
            double far = input.z > 0 ? 0.6 * leap : 0;
            setDeltaMovement(speed.x + way.x * far, leapPower() * leap, speed.z + way.z * far);
            hasImpulse = true;
        }
        if (onGround() || leap > 0) leap = 0;
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travel) {
        float ahead = player.zza;
        return new Vec3(player.xxa * 0.5F, 0, ahead <= 0 ? ahead * 0.35F : ahead);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED) * (reinsFast ? 1.35F : 1);
    }

    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance() && isFlying() && getControllingPassenger() instanceof Player rider) {
            Vec3 look = Vec3.directionFromRotation(rider.getXRot() * 0.9F, getYRot()), side = Vec3.directionFromRotation(0, getYRot() - 90);
            double speed = flightSpeed() * (reinsFast && canHurry() ? 1.6 : 1) * (isInWater() ? 0.4 : 1);
            Vec3 want = look.scale(input.z * speed).add(side.scale(input.x * speed)).add(0, (reinsUp ? 0.6 : 0) * speed - (reinsDown ? 0.7 : 0) * speed, 0);
            setDeltaMovement(getDeltaMovement().lerp(want, 0.13));
            move(MoverType.SELF, getDeltaMovement());
            resetFallDistance();
            calculateEntityAnimation(false);
            return;
        }
        if (isEffectiveAi() && !hasControllingPassenger() && (floats() || isFlying())) {
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.91));
            resetFallDistance();
            calculateEntityAnimation(false);
            return;
        }
        super.travel(input);
    }

    /** Whether it has the breath to fly faster. */
    protected boolean canHurry() {
        return true;
    }

    /** The server would take a hovering rider for a cheater if the animal weighed anything. */
    @Override
    public boolean isNoGravity() {
        return super.isNoGravity() || floats() || isFlying() || !level().isClientSide && flies() && hasControllingPassenger();
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        if (flies() || leapPower() > 0) return false;
        return super.causeFallDamage(distance, multiplier, source);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 side = getCollisionHorizontalEscapeVector(getBbWidth(), passenger.getBbWidth(), passenger.getYRot() + 90);
        for (double turn = 0; turn < 360; turn += 45) {
            Vec3 at = position().add(side.yRot((float) Math.toRadians(turn)));
            for (int y = 1; y >= -2; y--) {
                BlockPos p = BlockPos.containing(at.x, at.y + y, at.z);
                double floor = level().getBlockFloorHeight(p);
                Vec3 spot = new Vec3(at.x, p.getY() + floor, at.z);
                if (net.minecraft.world.entity.vehicle.DismountHelper.isBlockFloorValid(floor) && level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(spot))) return spot;
            }
        }
        return new Vec3(getX(), getBoundingBox().maxY, getZ());
    }

    // ---------------------------------------------------------------- the jump bar of ridden jumpers
    @Override
    public boolean canJump() {
        return leapPower() > 0 && (saddle() == null || isSaddled());
    }

    @Override
    public void onPlayerJump(int power) {
        if (canJump()) leap = power >= 90 ? 1 : 0.4F + 0.4F * power / 90;
    }

    @Override
    public void handleStartJump(int power) {
        playSound(SoundEvents.HORSE_JUMP, 0.5F, 0.9F);
    }

    @Override
    public void handleStopJump() {}

    // ---------------------------------------------------------------- every tick
    @Override
    public void aiStep() {
        super.aiStep();
        if (petted > 0) petted--;
        if (trick > 0) trick--;
        if (level().isClientSide) {
            animate();
            return;
        }
        if (flies() && !floats()) {
            if (hasControllingPassenger()) entityData.set(FLYING, !onGround() && level().noCollision(this, getBoundingBox().move(0, -0.6, 0)));
        }
        if (floats() && !hasControllingPassenger() && isInSittingPose()) setDeltaMovement(getDeltaMovement().scale(0.8).add(0, perches() && !onGround() ? -0.05 : 0, 0));
        if (isVehicle() && tickCount % 10 == 0) fear((ServerLevel) level());
        if (fearNote > 0) fearNote--;
    }

    /** For the picture: how much it is in the air, the beat of its wings, and how it leans into a turn. */
    public float air, airO, flap, flapO, bank, bankO;

    public void animate() {
        airO = air;
        flapO = flap;
        bankO = bank;
        boolean up = floats() ? !onGround() : isFlying();
        air = Mth.approach(air, up ? 1 : 0, 0.12F);
        double rise = getY() - yo;
        flap += !up ? 0.04F : rise < -0.12 ? 0.08F : 0.3F + (float) Math.min(0.25, Math.max(0, rise));
        bank = Mth.lerp(0.15F, bank, up ? Mth.clamp(Mth.wrapDegrees(yBodyRot - yBodyRotO) * 5, -32, 32) : 0);
    }

    /** No animal goes near a boss that is awake: those fights are fought on foot. */
    private void fear(ServerLevel level) {
        for (RealmBoss boss : level.getEntitiesOfClass(RealmBoss.class, getBoundingBox().inflate(72))) {
            if (!boss.scares(this)) continue;
            for (Entity rider : List.copyOf(getPassengers())) {
                rider.stopRiding();
                if (!(rider instanceof LivingEntity living)) continue;
                living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0, false, false));
                if (living instanceof ServerPlayer player) player.displayClientMessage(Component.translatable("message.veilrealms.beast.afraid", getDisplayName(), boss.getDisplayName()), true);
            }
            setFlying(false);
            return;
        }
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        if (isSaddled() && saddle() != null) spawnAtLocation(saddle());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Saddled", isSaddled());
        tag.putBoolean("Aloft", entityData.get(FLYING));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setSaddled(tag.getBoolean("Saddled"));
        setFlying(tag.getBoolean("Aloft") && flies());
    }
}
