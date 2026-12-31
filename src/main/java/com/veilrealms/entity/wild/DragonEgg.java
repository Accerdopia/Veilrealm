package com.veilrealms.entity.wild;

import com.veilrealms.registry.ModEntities;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The egg of a dragon. In a wild nest it sleeps. Once a player has put it down, it hatches, four times as fast where it feels well. */
public class DragonEgg extends Entity {
    private static final EntityDataAccessor<Integer> BREED = SynchedEntityData.defineId(DragonEgg.class, EntityDataSerializers.INT);
    /** 0 to 100 */
    private static final EntityDataAccessor<Integer> READY = SynchedEntityData.defineId(DragonEgg.class, EntityDataSerializers.INT);
    /** One point a second, four where it is comfortable: five minutes there, twenty anywhere else. */
    public static final int NEEDED = 1200, COMFORT = 4;

    private int warmth;
    private boolean placed;
    @Nullable
    private UUID owner;

    public DragonEgg(EntityType<? extends DragonEgg> type, Level level) {
        super(type, level);
        blocksBuilding = true;
    }

    public static DragonEgg lay(net.minecraft.world.level.ServerLevelAccessor level, Vec3 at, DragonBreed breed) {
        DragonEgg egg = new DragonEgg(ModEntities.DRAGON_EGG.get(), level.getLevel());
        egg.setBreed(breed);
        egg.moveTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360, 0);
        level.addFreshEntity(egg);
        return egg;
    }

    /** From now on it wants to hatch, and what comes out belongs to this player. */
    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        placed = true;
    }

    public DragonBreed breed() {
        return DragonBreed.values()[Math.floorMod(entityData.get(BREED), DragonBreed.values().length)];
    }

    public void setBreed(DragonBreed breed) {
        entityData.set(BREED, breed.ordinal());
    }

    /** 0 to 100 */
    public int ready() {
        return entityData.get(READY);
    }

    public void warm(int points) {
        warmth += points;
        entityData.set(READY, Math.min(100, warmth * 100 / NEEDED));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(BREED, 0);
        builder.define(READY, 0);
    }

    public boolean isComfortable() {
        for (BlockPos p : BlockPos.betweenClosed(blockPosition().offset(-2, -1, -2), blockPosition().offset(2, 2, 2))) if (level().getBlockState(p).is(breed().comfort)) return true;
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isNoGravity()) setDeltaMovement(getDeltaMovement().add(0, -0.04, 0));
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().multiply(onGround() ? 0.6 : 0.98, 0.98, onGround() ? 0.6 : 0.98));
        if (!(level() instanceof ServerLevel level) || !placed || tickCount % 20 != 0) return;
        boolean well = isComfortable();
        warm(well ? COMFORT : 1);
        if (well && tickCount % 60 == 0) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 0.7, getZ(), 2, 0.4, 0.3, 0.4, 0);
        if (ready() > 75 && random.nextInt(4) == 0) playSound(SoundEvents.TURTLE_EGG_CRACK, 0.8F, 0.6F + random.nextFloat() * 0.3F);
        if (warmth >= NEEDED) hatch(level);
    }

    public void hatch(ServerLevel level) {
        Drake young = breed().type().create(level);
        if (young == null) return;
        young.moveTo(getX(), getY() + 0.1, getZ(), getYRot(), 0);
        young.setBaby(true);
        young.setPersistenceRequired();
        Player friend = owner == null ? null : level.getPlayerByUUID(owner);
        if (friend == null && owner == null) friend = level.getNearestPlayer(this, 24);
        if (friend != null) young.befriend(friend);
        else if (owner != null) {
            young.setOwnerUUID(owner);
            young.setTame(true, true);
        }
        level.addFreshEntity(young);
        playSound(SoundEvents.TURTLE_EGG_HATCH, 1.2F, 0.8F);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(breed().egg())), getX(), getY() + 0.5, getZ(), 30, 0.3, 0.3, 0.3, 0.1);
        discard();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(level() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (placed && !player.isSecondaryUseActive()) { // a look at how it is doing
            player.displayClientMessage(Component.translatable(isComfortable() ? "message.veilrealms.egg.well" : "message.veilrealms.egg.cold", ready(), Component.translatable("egg.veilrealms." + breed().getSerializedName() + ".needs")), true);
            return InteractionResult.SUCCESS;
        }
        // whoever takes an egg out of a nest has to reckon with its mother
        for (Drake mother : level.getEntitiesOfClass(Drake.class, getBoundingBox().inflate(40), d -> !d.isTame() && !d.isBaby() && !d.isExhausted() && d.nest() != null && d.nest().closerThan(blockPosition(), 12))) {
            if (player.hasInfiniteMaterials()) continue;
            mother.setTarget(player);
            mother.playSound(SoundEvents.ENDER_DRAGON_GROWL, 2, 1);
            player.displayClientMessage(Component.translatable("message.veilrealms.egg.mother", mother.getDisplayName()), true);
        }
        ItemStack stack = new ItemStack(breed().egg());
        if (!player.addItem(stack)) spawnAtLocation(stack);
        playSound(SoundEvents.ITEM_PICKUP, 0.5F, 0.8F);
        discard();
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return new ItemStack(breed().egg());
    }

    /** Hard as stone: only what kills everything breaks it. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(BREED, tag.getInt("Breed"));
        placed = tag.getBoolean("Placed");
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        warmth = 0;
        warm(tag.getInt("Warmth"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Breed", entityData.get(BREED));
        tag.putBoolean("Placed", placed);
        tag.putInt("Warmth", warmth);
        if (owner != null) tag.putUUID("Owner", owner);
    }
}
