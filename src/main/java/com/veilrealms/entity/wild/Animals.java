package com.veilrealms.entity.wild;

import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModItems;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/** The animals, two or three for each world. Every one of them does something that no other does. */
public final class Animals {
    /** Something from a list, for example what a magpie brings. */
    static List<ItemStack> gift(Beast beast, String table) {
        ServerLevel level = (ServerLevel) beast.level();
        LootTable loot = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, table.contains(":") ? net.minecraft.resources.ResourceLocation.parse(table) : Veilrealms.id("gameplay/" + table)));
        LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, beast.position()).withParameter(LootContextParams.THIS_ENTITY, beast);
        if (table.contains("fishing")) return loot.getRandomItems(params.withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD)).create(LootContextParamSets.FISHING));
        return loot.getRandomItems(params.create(LootContextParamSets.GIFT));
    }

    static void sparkle(Beast beast, ParticleOptions particle, int count) {
        ((ServerLevel) beast.level()).sendParticles(particle, beast.getX(), beast.getY() + beast.getBbHeight() * 0.7, beast.getZ(), count, beast.getBbWidth() * 0.4, beast.getBbHeight() * 0.3, beast.getBbWidth() * 0.4, 0.02);
    }

    static boolean ownerNear(Beast beast, double far) {
        return beast.isTame() && beast.getOwner() != null && beast.distanceTo(beast.getOwner()) < far;
    }

    // ================================================================ Overworld
    /** A tortoise with a garden on its back. Shears harvest it, and crops near a tame one grow. */
    public static class Mossback extends Beast {
        private static final EntityDataAccessor<Boolean> GARDEN = SynchedEntityData.defineId(Mossback.class, EntityDataSerializers.BOOLEAN);
        public static final int REGROW = 4800;
        private int regrow;

        public Mossback(EntityType<? extends Mossback> type, Level level) {
            super(type, level);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(GARDEN, true);
        }

        @Override
        public Item food() {
            return Items.MELON_SLICE;
        }

        public boolean hasGarden() {
            return entityData.get(GARDEN) && !isBaby();
        }

        @Override
        protected InteractionResult special(Player player, InteractionHand hand, ItemStack held) {
            boolean harvest = held.is(Items.SHEARS) && hasGarden(), feed = held.is(Items.BONE_MEAL) && !entityData.get(GARDEN);
            if (!harvest && !feed) return InteractionResult.PASS;
            if (!level().isClientSide) {
                entityData.set(GARDEN, feed);
                if (harvest) {
                    regrow = REGROW;
                    gift(this, "mossback_garden").forEach(s -> spawnAtLocation(s, getBbHeight()));
                    held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                    playSound(SoundEvents.SHEEP_SHEAR, 1, 0.8F);
                } else {
                    held.consume(1, player);
                    playSound(SoundEvents.BONE_MEAL_USE, 1, 1);
                }
                sparkle(this, ParticleTypes.HAPPY_VILLAGER, 12);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (!entityData.get(GARDEN) && --regrow <= 0) entityData.set(GARDEN, true);
            if (isTame() && tickCount % 120 == 0) tend((ServerLevel) level());
        }

        private void tend(ServerLevel level) {
            int helped = 0;
            for (BlockPos p : BlockPos.randomBetweenClosed(random, 40, getBlockX() - 5, getBlockY() - 1, getBlockZ() - 5, getBlockX() + 5, getBlockY() + 2, getBlockZ() + 5)) {
                BlockState s = level.getBlockState(p);
                if (!(s.getBlock() instanceof CropBlock crop) || crop.isMaxAge(s) || !(s.getBlock() instanceof BonemealableBlock grows)) continue;
                grows.performBonemeal(level, random, p.immutable(), s);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5, 4, 0.3, 0.2, 0.3, 0);
                if (++helped == 2) return;
            }
        }

        @Override
        protected boolean timid() {
            return false;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.TURTLE_AMBIENT_LAND;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.TURTLE_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.TURTLE_DEATH;
        }

        @Override
        public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            tag.putBoolean("Garden", entityData.get(GARDEN));
            tag.putInt("Regrow", regrow);
        }

        @Override
        public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            if (tag.contains("Garden")) entityData.set(GARDEN, tag.getBoolean("Garden"));
            regrow = tag.getInt("Regrow");
        }
    }

    /** Loves everything that shines. A tame one brings what lies around, and for a gold nugget it goes and finds something. */
    public static class Magpie extends Beast {
        public static final int SEARCH = 160, REST = 1200;
        private int searching, rest;

        public Magpie(EntityType<? extends Magpie> type, Level level) {
            super(type, level);
        }

        @Override
        protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(5, new Fetch(this));
        }

        @Override
        public Item food() {
            return Items.GOLD_NUGGET;
        }

        @Override
        public boolean floats() {
            return true;
        }

        @Override
        protected double flightSpeed() {
            return 0.42;
        }

        @Override
        public double cruise() {
            return 2.4;
        }

        @Override
        protected InteractionResult special(Player player, InteractionHand hand, ItemStack held) {
            if (!isTame() || isBaby() || !isFood(held) || searching > 0 || rest > 0 || getHealth() < getMaxHealth() || !getMainHandItem().isEmpty()) return InteractionResult.PASS;
            if (!level().isClientSide) {
                held.consume(1, player);
                searching = SEARCH;
                playSound(SoundEvents.PARROT_EAT, 1, 1.2F);
                player.displayClientMessage(Component.translatable("message.veilrealms.magpie.searches", getDisplayName()), true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (rest > 0) rest--;
            if (searching > 0 && --searching == 0) {
                rest = REST;
                Entity to = getOwner() != null && distanceTo(getOwner()) < 32 ? getOwner() : this;
                for (ItemStack s : gift(this, "magpie_find")) level().addFreshEntity(new ItemEntity(level(), to.getX(), to.getY() + 0.5, to.getZ(), s));
                sparkle(this, ParticleTypes.WAX_ON, 10);
                playSound(SoundEvents.PARROT_AMBIENT, 1, 1.4F);
            }
        }

        @Override
        protected void dropEquipment() {
            super.dropEquipment();
            spawnAtLocation(getMainHandItem());
            setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.PARROT_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.PARROT_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.PARROT_DEATH;
        }

        /** Picks up one thing after the other and carries it to its owner. */
        private static class Fetch extends Goal {
            private final Magpie bird;
            @Nullable
            private ItemEntity thing;
            private int left;

            Fetch(Magpie bird) {
                this.bird = bird;
                setFlags(EnumSet.of(Flag.MOVE));
            }

            @Override
            public boolean canUse() {
                if (bird.isOrderedToSit() || !ownerNear(bird, 28)) return false;
                if (!bird.getMainHandItem().isEmpty()) return true;
                if (bird.random.nextInt(reducedTickDelay(20)) != 0) return false;
                var things = bird.level().getEntitiesOfClass(ItemEntity.class, bird.getBoundingBox().inflate(14, 7, 14), i -> i.isAlive() && !i.hasPickUpDelay() && i.distanceTo(bird.getOwner()) > 4 && AirGoals.clear(bird, i.position()));
                thing = things.isEmpty() ? null : things.get(bird.random.nextInt(things.size()));
                return thing != null;
            }

            @Override
            public void start() {
                left = 240;
            }

            @Override
            public boolean canContinueToUse() {
                return left > 0 && !bird.isOrderedToSit() && ownerNear(bird, 40) && (!bird.getMainHandItem().isEmpty() || thing != null && thing.isAlive());
            }

            @Override
            public void tick() {
                left--;
                if (bird.getMainHandItem().isEmpty()) {
                    if (thing == null) return;
                    AirGoals.steer(bird, thing.position(), 0.42);
                    if (bird.distanceTo(thing) < 1.3) {
                        bird.setItemInHand(InteractionHand.MAIN_HAND, thing.getItem().copy());
                        bird.playSound(SoundEvents.ITEM_PICKUP, 0.4F, 1.4F);
                        thing.discard();
                        thing = null;
                    }
                    return;
                }
                LivingEntity owner = bird.getOwner();
                if (owner == null) return;
                AirGoals.steer(bird, owner.position().add(0, 1, 0), 0.42);
                if (bird.distanceTo(owner) < 2.6) {
                    ItemEntity gift = new ItemEntity(bird.level(), owner.getX(), owner.getY() + 0.3, owner.getZ(), bird.getMainHandItem());
                    bird.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    bird.level().addFreshEntity(gift);
                }
            }

            @Override
            public boolean requiresUpdateEveryTick() {
                return true;
            }
        }
    }

    /** The mount for the start: fast, jumps over walls, and whoever stands in its way is thrown aside. */
    public static class HighlandElk extends Beast {
        private Vec3 before = Vec3.ZERO;
        private int charge;

        public HighlandElk(EntityType<? extends HighlandElk> type, Level level) {
            super(type, level);
        }

        @Override
        public Item food() {
            return Items.APPLE;
        }

        @Override
        public int seats() {
            return 1;
        }

        @Override
        protected Vec3 seat(int index) {
            return new Vec3(0, 1.42 * getAgeScale(), -0.05);
        }

        @Override
        protected double leapPower() {
            return 1.0;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            Vec3 way = position().subtract(before);
            before = position();
            if (charge > 0) charge--;
            if (!hasControllingPassenger() || charge > 0 || way.horizontalDistance() < 0.22 || way.horizontalDistance() > 3) return;
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(way.scale(3)).inflate(0.5, 0, 0.5), e -> e instanceof Enemy && e.isAlive())) {
                if (!e.hurt(damageSources().mobAttack(getControllingPassenger()), 7)) continue;
                e.knockback(1.6, -way.x, -way.z);
                charge = 16;
                playSound(SoundEvents.GOAT_RAM_IMPACT, 1, 0.8F);
            }
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.CAMEL_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.CAMEL_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.CAMEL_DEATH;
        }
    }

    // ================================================================ Nether
    /** Fights beside its owner, sets its prey on fire, and keeps the fire away from its owner. */
    public static class EmberFox extends Beast {
        public EmberFox(EntityType<? extends EmberFox> type, Level level) {
            super(type, level);
        }

        @Override
        protected void registerGoals() {
            super.registerGoals();
            goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.4, true));
            targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
            targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
            targetSelector.addGoal(3, new HurtByTargetGoal(this));
        }

        @Override
        public Item food() {
            return Items.MAGMA_CREAM;
        }

        @Override
        protected boolean timid() {
            return false;
        }

        @Override
        public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
            return !(target instanceof net.minecraft.world.entity.OwnableEntity pet && pet.getOwnerUUID() != null) && !(target instanceof Player) && !(target instanceof net.minecraft.world.entity.monster.Creeper);
        }

        @Override
        public boolean doHurtTarget(Entity target) {
            boolean hit = super.doHurtTarget(target);
            if (hit) target.igniteForSeconds(4);
            return hit;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextInt(6) == 0) level().addParticle(ParticleTypes.SMALL_FLAME, getRandomX(0.4), getRandomY(), getRandomZ(0.4), 0, 0.01, 0);
            } else if (tickCount % 40 == 0 && ownerNear(this, 10)) getOwner().addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, true));
        }

        @Override
        protected ParticleOptions petParticle() {
            return ParticleTypes.FLAME;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.FOX_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.FOX_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.FOX_DEATH;
        }
    }

    /** A furnace that walks: whatever a tame one is given to eat comes out smelted. */
    public static class MagmaSnail extends Beast {
        private static final EntityDataAccessor<Boolean> WORKING = SynchedEntityData.defineId(MagmaSnail.class, EntityDataSerializers.BOOLEAN);
        public static final int SMELT = 40;
        private ItemStack belly = ItemStack.EMPTY;
        private int cooking;

        public MagmaSnail(EntityType<? extends MagmaSnail> type, Level level) {
            super(type, level);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(WORKING, false);
        }

        @Override
        public Item food() {
            return Items.CRIMSON_FUNGUS;
        }

        public boolean isWorking() {
            return entityData.get(WORKING);
        }

        private Optional<ItemStack> smelted(ItemStack raw) {
            return level().getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(raw), level()).map(r -> r.value().assemble(new SingleRecipeInput(raw), level().registryAccess())).filter(s -> !s.isEmpty());
        }

        @Override
        protected InteractionResult special(Player player, InteractionHand hand, ItemStack held) {
            if (!isTame() || held.isEmpty() || isFood(held) || smelted(held).isEmpty()) return InteractionResult.PASS;
            if (!level().isClientSide) {
                if (!belly.isEmpty() && !ItemStack.isSameItemSameComponents(belly, held) || belly.getCount() >= belly.getMaxStackSize()) {
                    player.displayClientMessage(Component.translatable("message.veilrealms.snail.full", getDisplayName()), true);
                    return InteractionResult.CONSUME;
                }
                int take = Math.min(held.getCount(), held.getMaxStackSize() - belly.getCount());
                if (belly.isEmpty()) belly = held.copyWithCount(take);
                else belly.grow(take);
                held.shrink(take);
                entityData.set(WORKING, true);
                munch();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (isWorking() && random.nextInt(3) == 0) level().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY() + getBbHeight() * 1.05, getZ(), 0, 0.05, 0);
                return;
            }
            if (belly.isEmpty()) {
                if (isWorking()) entityData.set(WORKING, false);
                return;
            }
            if (++cooking < SMELT) return;
            cooking = 0;
            smelted(belly).ifPresent(s -> spawnAtLocation(s, 0.4F));
            belly.shrink(1);
            if (random.nextInt(4) == 0) net.minecraft.world.entity.ExperienceOrb.award((ServerLevel) level(), position(), 1);
            playSound(SoundEvents.FURNACE_FIRE_CRACKLE, 1, 1);
            sparkle(this, ParticleTypes.FLAME, 4);
        }

        @Override
        protected void dropEquipment() {
            super.dropEquipment();
            spawnAtLocation(belly);
            belly = ItemStack.EMPTY;
        }

        @Override
        protected boolean timid() {
            return false;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.MAGMA_CUBE_SQUISH_SMALL;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.MAGMA_CUBE_HURT_SMALL;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.MAGMA_CUBE_DEATH_SMALL;
        }

        @Override
        public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            if (!belly.isEmpty()) tag.put("Belly", belly.save(registryAccess()));
        }

        @Override
        public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            belly = ItemStack.parseOptional(registryAccess(), tag.getCompound("Belly"));
            entityData.set(WORKING, !belly.isEmpty());
        }
    }

    // ================================================================ End
    /** Sails over the void with three on its back, and catches its owner who falls into it. */
    public static class VoidRay extends Beast {
        public VoidRay(EntityType<? extends VoidRay> type, Level level) {
            super(type, level);
        }

        @Override
        public Item food() {
            return Items.CHORUS_FRUIT;
        }

        @Override
        protected int shyness() {
            return 5;
        }

        @Override
        public int seats() {
            return 3;
        }

        @Override
        protected Item saddle() {
            return null;
        }

        @Override
        protected Vec3 seat(int index) {
            return new Vec3(0, 0.62 * getAgeScale(), 0.55 - index * 0.75);
        }

        @Override
        public boolean flies() {
            return true;
        }

        @Override
        public boolean floats() {
            return true;
        }

        @Override
        protected double flightSpeed() {
            return 0.42;
        }

        @Override
        protected float turnSpeed() {
            return 6;
        }

        @Override
        public double cruise() {
            return 5;
        }

        @Override
        protected boolean perches() {
            return false;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !isTame() || isBaby() || isVehicle() || isOrderedToSit()) return;
            LivingEntity owner = getOwner();
            if (owner == null || owner.isPassenger() || owner.isSpectator() || owner.onGround() || owner instanceof Player p && (p.isFallFlying() || p.getAbilities().flying)) return;
            boolean lost = owner.fallDistance > 12 && Double.isNaN(AirGoals.ground(this, owner.position())) || owner.getY() < level().getMinBuildHeight() + 4 && owner.getDeltaMovement().y < 0;
            if (!lost) return;
            Vec3 speed = owner.getDeltaMovement();
            moveTo(owner.getX(), owner.getY() - 1.2 + Math.max(-2, speed.y), owner.getZ(), owner.getYRot(), 0);
            setDeltaMovement(0, speed.y * 0.3, 0);
            owner.resetFallDistance();
            owner.startRiding(this, true);
            playSound(SoundEvents.ENDERMAN_TELEPORT, 1, 0.7F);
            sparkle(this, ParticleTypes.PORTAL, 40);
            if (owner instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.ray.caught", getDisplayName()), true);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.PHANTOM_FLAP;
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

    /** Is suddenly somewhere else. A tame one takes its owner along when things get bad, and leaves a pearl when petted. */
    public static class BlinkGecko extends Beast {
        public static final int PEARL = 6000, RESCUE = 1200;
        private int pearl, rescue;

        public BlinkGecko(EntityType<? extends BlinkGecko> type, Level level) {
            super(type, level);
        }

        @Override
        public Item food() {
            return Items.POPPED_CHORUS_FRUIT;
        }

        @Override
        protected void pet(Player player) {
            if (!level().isClientSide && isTame() && pearl == 0 && petted == 0) {
                pearl = PEARL;
                spawnAtLocation(Items.ENDER_PEARL);
            }
            super.pet(player);
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            boolean hit = super.hurt(source, amount);
            if (hit && isAlive() && !level().isClientSide && !isVehicle()) blink(this, 8);
            return hit;
        }

        /** Whether it found a place. */
        private boolean blink(LivingEntity who, int far) {
            for (int i = 0; i < 24; i++) {
                double x = getX() + (random.nextDouble() - 0.5) * 2 * far, z = getZ() + (random.nextDouble() - 0.5) * 2 * far;
                Vec3 from = who.position();
                if (new Vec3(x - from.x, 0, z - from.z).length() < far * 0.5) continue;
                if (!who.randomTeleport(x, Mth.clamp(getY() + random.nextInt(7) - 3, level().getMinBuildHeight(), level().getMaxBuildHeight()), z, true)) continue;
                level().playSound(null, from.x, from.y, from.z, SoundEvents.CHORUS_FRUIT_TELEPORT, getSoundSource(), 1, 1.2F);
                who.resetFallDistance();
                return true;
            }
            return false;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (random.nextInt(5) == 0) level().addParticle(ParticleTypes.PORTAL, getRandomX(0.6), getRandomY(), getRandomZ(0.6), (random.nextDouble() - 0.5), -random.nextDouble() * 0.5, (random.nextDouble() - 0.5));
                return;
            }
            if (pearl > 0) pearl--;
            if (rescue > 0) rescue--;
            if (rescue > 0 || isOrderedToSit() || !ownerNear(this, 16)) return;
            LivingEntity owner = getOwner();
            if (owner.getHealth() > owner.getMaxHealth() * 0.3F || owner.hurtTime == 0 || owner.isPassenger()) return;
            if (!blink(owner, 9)) return;
            rescue = RESCUE;
            owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            moveTo(owner.position());
            if (owner instanceof Player player) player.displayClientMessage(Component.translatable("message.veilrealms.gecko.rescue", getDisplayName()), true);
        }

        @Override
        protected ParticleOptions petParticle() {
            return ParticleTypes.WITCH;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.ENDERMITE_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.ENDERMITE_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.ENDERMITE_DEATH;
        }
    }

    // ================================================================ Moonlit Realm
    /** Digs. Now and then a tame one finds something in the ground. */
    public static class MoonHare extends Beast {
        public static final int DIG = 3600;
        private int next = 600, digging;

        public MoonHare(EntityType<? extends MoonHare> type, Level level) {
            super(type, level);
        }

        @Override
        public Item food() {
            return ModBlocks.NIGHTBLOOM.asItem();
        }

        /** For the tests. */
        public void digSoon() {
            next = 1;
        }

        @Override
        public boolean isImmobile() {
            return super.isImmobile() || digging > 0;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (onGround() && getDeltaMovement().horizontalDistanceSqr() > 0.002 && digging == 0 && !isInWater()) { // it hops
                setDeltaMovement(getDeltaMovement().add(0, 0.24, 0));
                hasImpulse = true;
            }
            if (digging > 0) {
                BlockState ground = getBlockStateOn();
                if (!ground.isAir()) ((ServerLevel) level()).sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, ground), getX(), getY() + 0.1, getZ(), 4, 0.2, 0.05, 0.2, 0.05);
                if (tickCount % 6 == 0) playSound(ground.getSoundType().getHitSound(), 0.6F, 1);
                if (--digging == 0) {
                    gift(this, "moon_hare_dig").forEach(this::spawnAtLocation);
                    playSound(SoundEvents.ITEM_PICKUP, 0.6F, 1.4F);
                }
            } else if (isTame() && !isBaby() && onGround() && --next <= 0) {
                next = DIG;
                digging = 40;
                showTrick();
            }
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.RABBIT_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.RABBIT_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.RABBIT_DEATH;
        }
    }

    /** Sees every monster, even behind walls, and lets its owner see them too. */
    public static class LunarOwl extends Beast {
        public static final double SIGHT = 22;

        public LunarOwl(EntityType<? extends LunarOwl> type, Level level) {
            super(type, level);
        }

        @Override
        public Item food() {
            return Items.RABBIT;
        }

        @Override
        public boolean floats() {
            return true;
        }

        @Override
        protected double flightSpeed() {
            return 0.36;
        }

        @Override
        public double cruise() {
            return 3.4;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide || tickCount % 40 != 0 || !ownerNear(this, 24)) return;
            boolean seen = false;
            for (Monster m : level().getEntitiesOfClass(Monster.class, getBoundingBox().inflate(SIGHT), LivingEntity::isAlive)) {
                seen |= !m.hasEffect(MobEffects.GLOWING);
                m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false));
            }
            if (seen) {
                showTrick();
                playSound(SoundEvents.PARROT_IMITATE_VEX, 0.7F, 0.6F);
            }
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.PARROT_IMITATE_PHANTOM;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.PARROT_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.PARROT_DEATH;
        }
    }

    // ================================================================ Frozen Underworld
    /** The caravan: three riders, a chest, warm wool. */
    public static class FrostMammoth extends Beast {
        private static final EntityDataAccessor<Boolean> CHEST = SynchedEntityData.defineId(FrostMammoth.class, EntityDataSerializers.BOOLEAN);
        public static final int WOOL = 6000;
        private final SimpleContainer load = new SimpleContainer(27) {
            @Override
            public boolean stillValid(Player player) {
                return FrostMammoth.this.isAlive() && player.distanceTo(FrostMammoth.this) < 10;
            }
        };
        private int wool;

        public FrostMammoth(EntityType<? extends FrostMammoth> type, Level level) {
            super(type, level);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(CHEST, false);
        }

        @Override
        public Item food() {
            return ModBlocks.RIME_FERN.asItem();
        }

        @Override
        protected int shyness() {
            return 5;
        }

        @Override
        public int seats() {
            return 3;
        }

        @Override
        protected Vec3 seat(int index) {
            return new Vec3(0, 3.05 * getAgeScale(), 0.75 - index * 0.85);
        }

        @Override
        protected float turnSpeed() {
            return 6;
        }

        public boolean hasChest() {
            return entityData.get(CHEST);
        }

        public SimpleContainer load() {
            return load;
        }

        @Override
        protected InteractionResult special(Player player, InteractionHand hand, ItemStack held) {
            boolean client = level().isClientSide;
            if (held.is(Items.SHEARS) && wool == 0 && !isBaby() && !(player.isSecondaryUseActive() && isSaddled())) {
                if (!client) {
                    wool = WOOL;
                    spawnAtLocation(new ItemStack(Items.BROWN_WOOL, 3 + random.nextInt(4)), 1.5F);
                    held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                    playSound(SoundEvents.SHEEP_SHEAR, 1, 0.7F);
                }
                return InteractionResult.sidedSuccess(client);
            }
            if (!isTame() || !isOwnedBy(player) || isBaby()) return InteractionResult.PASS;
            if (held.is(Items.CHEST) && !hasChest()) {
                if (!client) {
                    held.consume(1, player);
                    entityData.set(CHEST, true);
                    playSound(SoundEvents.DONKEY_CHEST, 1, 0.8F);
                }
                return InteractionResult.sidedSuccess(client);
            }
            if (hasChest() && held.isEmpty() && player.isSecondaryUseActive()) {
                if (!client) player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, load), getDisplayName()));
                return InteractionResult.sidedSuccess(client);
            }
            return InteractionResult.PASS;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (wool > 0) wool--;
        }

        @Override
        protected boolean timid() {
            return false;
        }

        @Override
        public boolean canFreeze() {
            return false;
        }

        @Override
        protected void dropEquipment() {
            super.dropEquipment();
            if (!hasChest()) return;
            spawnAtLocation(Items.CHEST);
            load.removeAllItems().forEach(this::spawnAtLocation);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.RAVAGER_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.RAVAGER_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.RAVAGER_DEATH;
        }

        @Override
        protected float getSoundVolume() {
            return 0.5F;
        }

        @Override
        public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            tag.putInt("Wool", wool);
            tag.putBoolean("Chest", hasChest());
            if (hasChest()) tag.put("Load", load.createTag(registryAccess()));
        }

        @Override
        public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            wool = tag.getInt("Wool");
            entityData.set(CHEST, tag.getBoolean("Chest"));
            if (hasChest()) load.fromTag(tag.getList("Load", net.minecraft.nbt.Tag.TAG_COMPOUND), registryAccess());
        }
    }

    /** Clumsy on land, quick in the water: whoever swims beside a tame one swims like a dolphin. It goes fishing for its owner. */
    public static class Penguin extends Beast {
        public static final int FISH = 2400;
        private int next = 400;

        public Penguin(EntityType<? extends Penguin> type, Level level) {
            super(type, level);
            setPathfindingMalus(net.minecraft.world.level.pathfinder.PathType.WATER, 0);
        }

        @Override
        public Item food() {
            return Items.COD;
        }

        /** For the tests. */
        public void fishSoon() {
            next = 1;
        }

        /** On its belly. */
        public boolean isSliding() {
            return onGround() && getBlockStateOn().getFriction(level(), getOnPos(), this) > 0.7F || isInWater();
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide || !ownerNear(this, 24)) return;
            LivingEntity owner = getOwner();
            if (tickCount % 20 == 0 && owner.isInWater() && distanceTo(owner) < 14) owner.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, true));
            if (isBaby() || --next > 0) return;
            next = FISH;
            boolean water = false;
            for (BlockPos p : BlockPos.betweenClosed(blockPosition().offset(-5, -3, -5), blockPosition().offset(5, 1, 5))) if (level().getFluidState(p).is(net.minecraft.tags.FluidTags.WATER) || level().getBlockState(p).is(net.minecraft.tags.BlockTags.ICE)) {
                water = true;
                break;
            }
            if (!water) return;
            gift(this, "minecraft:gameplay/fishing/fish").forEach(this::spawnAtLocation);
            showTrick();
            playSound(SoundEvents.FISHING_BOBBER_SPLASH, 0.5F, 1);
        }

        @Override
        public boolean canFreeze() {
            return false;
        }

        @Override
        protected int increaseAirSupply(int air) {
            return getMaxAirSupply();
        }

        @Override
        public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) {
            return false;
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.PARROT_IMITATE_DROWNED;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.CHICKEN_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.CHICKEN_DEATH;
        }
    }

    // ================================================================ Sky Islands
    /** Hangs in the air like a balloon. Whoever holds one on a lead sinks slowly instead of falling. */
    public static class CloudSheep extends Beast {
        private static final EntityDataAccessor<Boolean> SHEARED = SynchedEntityData.defineId(CloudSheep.class, EntityDataSerializers.BOOLEAN);
        public static final int REGROW = 4800;
        private int regrow;

        public CloudSheep(EntityType<? extends CloudSheep> type, Level level) {
            super(type, level);
        }

        @Override
        protected void defineSynchedData(SynchedEntityData.Builder builder) {
            super.defineSynchedData(builder);
            builder.define(SHEARED, false);
        }

        @Override
        public Item food() {
            return ModBlocks.WIND_REED.asItem();
        }

        @Override
        public boolean floats() {
            return true;
        }

        @Override
        protected double flightSpeed() {
            return 0.22;
        }

        @Override
        public double cruise() {
            return 2.6;
        }

        @Override
        protected boolean perches() {
            return false;
        }

        public boolean isSheared() {
            return entityData.get(SHEARED);
        }

        @Override
        protected InteractionResult special(Player player, InteractionHand hand, ItemStack held) {
            if (!held.is(Items.SHEARS) || isSheared() || isBaby()) return InteractionResult.PASS;
            if (!level().isClientSide) {
                entityData.set(SHEARED, true);
                regrow = REGROW;
                spawnAtLocation(new ItemStack(ModBlocks.CLOUD.get(), 2 + random.nextInt(3)));
                spawnAtLocation(new ItemStack(Items.WHITE_WOOL, 1 + random.nextInt(2)));
                held.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
                playSound(SoundEvents.SHEEP_SHEAR, 1, 1.2F);
                sparkle(this, ParticleTypes.CLOUD, 12);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (isSheared() && --regrow <= 0) entityData.set(SHEARED, false);
            if (getLeashHolder() instanceof LivingEntity holder && !holder.onGround() && holder.getDeltaMovement().y < -0.2) {
                holder.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, true, false, true));
                holder.resetFallDistance();
            }
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.SHEEP_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.SHEEP_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.SHEEP_DEATH;
        }

        @Override
        public float getVoicePitch() {
            return super.getVoicePitch() * 1.3F;
        }

        @Override
        public void addAdditionalSaveData(CompoundTag tag) {
            super.addAdditionalSaveData(tag);
            tag.putInt("Regrow", isSheared() ? Math.max(1, regrow) : 0);
        }

        @Override
        public void readAdditionalSaveData(CompoundTag tag) {
            super.readAdditionalSaveData(tag);
            regrow = tag.getInt("Regrow");
            entityData.set(SHEARED, regrow > 0);
        }
    }

    /** A ship that is alive: room for five, and everybody on board gets well. */
    public static class SkyWhale extends Beast {
        public SkyWhale(EntityType<? extends SkyWhale> type, Level level) {
            super(type, level);
        }

        @Override
        public Item food() {
            return ModBlocks.SUNPETAL.asItem();
        }

        @Override
        protected int shyness() {
            return 8;
        }

        @Override
        public int seats() {
            return 5;
        }

        @Override
        protected Item saddle() {
            return null;
        }

        @Override
        protected Vec3 seat(int index) {
            double size = getAgeScale();
            return index == 0 ? new Vec3(0, 3.15 * size, 1.0 * size) : new Vec3((index % 2 == 1 ? 0.55 : -0.55) * size, 3.15 * size, (index < 3 ? 0.1 : -0.8) * size);
        }

        @Override
        public boolean flies() {
            return true;
        }

        @Override
        public boolean floats() {
            return true;
        }

        @Override
        protected double flightSpeed() {
            return 0.34;
        }

        @Override
        protected float turnSpeed() {
            return 3;
        }

        @Override
        public double cruise() {
            return 9;
        }

        @Override
        protected boolean perches() {
            return false;
        }

        @Override
        protected boolean timid() {
            return false;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) {
                if (trick > 8) for (int i = 0; i < 3; i++) {
                    Vec3 hole = position().add(Vec3.directionFromRotation(0, getYRot()).scale(3 * getAgeScale())).add(0, 3.2 * getAgeScale(), 0);
                    level().addParticle(ParticleTypes.SPLASH, hole.x, hole.y, hole.z, (random.nextDouble() - 0.5) * 0.3, 0.5, (random.nextDouble() - 0.5) * 0.3);
                    level().addParticle(ParticleTypes.CLOUD, hole.x, hole.y, hole.z, (random.nextDouble() - 0.5) * 0.1, 0.35, (random.nextDouble() - 0.5) * 0.1);
                }
                return;
            }
            if (tickCount % 60 == 0) for (Entity rider : getPassengers()) if (rider instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, true, false, true));
            if (random.nextInt(500) == 0) {
                showTrick();
                playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.6F, 0.6F);
            }
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.CONDUIT_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.DOLPHIN_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.DOLPHIN_DEATH;
        }

        @Override
        public float getVoicePitch() {
            return 0.5F;
        }
    }

    // ================================================================ Fungal Forest
    /** Jumps as high as a house with its rider, and pulls monsters off their feet with its tongue. */
    public static class BounceToad extends Beast {
        public static final int TONGUE = 60;
        private int tongue = 40;

        public BounceToad(EntityType<? extends BounceToad> type, Level level) {
            super(type, level);
        }

        @Override
        public Item food() {
            return Items.SLIME_BALL;
        }

        @Override
        public int seats() {
            return 1;
        }

        @Override
        protected Vec3 seat(int index) {
            return new Vec3(0, 1.32 * getAgeScale(), -0.1);
        }

        @Override
        protected double leapPower() {
            return 1.45;
        }

        @Override
        protected boolean timid() {
            return false;
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide) return;
            if (tongue > 0) tongue--;
            if (tongue > 0 || !isTame() || isBaby()) return;
            Monster prey = level().getNearestEntity(Monster.class, net.minecraft.world.entity.ai.targeting.TargetingConditions.forCombat().range(9), this, getX(), getY(), getZ(), getBoundingBox().inflate(9, 5, 9));
            if (prey == null || prey.getBbWidth() > 1.6F || prey instanceof com.veilrealms.entity.boss.RealmBoss) return;
            tongue = TONGUE;
            showTrick();
            LivingEntity rider = getControllingPassenger(), master = rider != null ? rider : getOwner();
            prey.hurt(damageSources().mobAttack(master != null ? master : this), 7);
            Vec3 pull = position().subtract(prey.position());
            prey.setDeltaMovement(pull.normalize().scale(Math.min(1.1, pull.length() * 0.18)).add(0, 0.25, 0));
            prey.hurtMarked = true;
            Vec3 a = position().add(0, getBbHeight() * 0.6, 0), b = prey.getBoundingBox().getCenter();
            for (int i = 0; i <= 8; i++) {
                Vec3 p = a.lerp(b, i / 8.0);
                ((ServerLevel) level()).sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.PINK_WOOL.defaultBlockState()), p.x, p.y, p.z, 2, 0.05, 0.05, 0.05, 0);
            }
            playSound(SoundEvents.FROG_TONGUE, 1.2F, 0.7F);
        }

        @Override
        protected SoundEvent getAmbientSound() {
            return SoundEvents.FROG_AMBIENT;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.FROG_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.FROG_DEATH;
        }

        @Override
        public float getVoicePitch() {
            return 0.55F;
        }
    }

    /** A living light. It fits into a bottle. */
    public static class Glimmerfly extends Beast {
        public Glimmerfly(EntityType<? extends Glimmerfly> type, Level level) {
            super(type, level);
        }

        @Override
        public Item food() {
            return ModBlocks.GLOWSHROOM.asItem();
        }

        @Override
        public boolean floats() {
            return true;
        }

        @Override
        protected double flightSpeed() {
            return 0.24;
        }

        @Override
        public double cruise() {
            return 2;
        }

        @Override
        protected InteractionResult special(Player player, InteractionHand hand, ItemStack held) {
            if (!held.is(Items.GLASS_BOTTLE)) return InteractionResult.PASS;
            if (!level().isClientSide) {
                player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(ModItems.GLIMMER_BOTTLE.get())));
                playSound(SoundEvents.BOTTLE_FILL, 1, 1.4F);
                discard();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }

        @Override
        public void aiStep() {
            super.aiStep();
            if (level().isClientSide && random.nextInt(12) == 0) level().addParticle(ParticleTypes.GLOW, getX(), getY() + 0.1, getZ(), 0, 0, 0);
        }

        @Nullable
        @Override
        protected SoundEvent getAmbientSound() {
            return null;
        }

        @Override
        protected SoundEvent getHurtSound(DamageSource source) {
            return SoundEvents.BEE_HURT;
        }

        @Override
        protected SoundEvent getDeathSound() {
            return SoundEvents.BEE_DEATH;
        }
    }

    private Animals() {}
}
