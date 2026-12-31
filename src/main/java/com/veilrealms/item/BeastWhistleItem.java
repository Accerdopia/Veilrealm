package com.veilrealms.item;

import com.veilrealms.entity.wild.Beast;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Takes one tame animal along, also through portals: used on it, the animal goes in, used anywhere else, it comes out. */
public class BeastWhistleItem extends Item {
    private static final String BEAST = "Beast";

    public BeastWhistleItem(Properties properties) {
        super(properties);
    }

    public static boolean isFull(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(BEAST);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Beast beast) || !beast.isAlive()) return InteractionResult.PASS;
        if (isFull(stack)) return InteractionResult.PASS;
        if (!beast.isTame() || !beast.isOwnedBy(player)) {
            if (!player.level().isClientSide) player.displayClientMessage(Component.translatable("message.veilrealms.whistle.stranger"), true);
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
        if (player.level() instanceof ServerLevel level) {
            beast.ejectPassengers();
            beast.stopRiding();
            beast.dropLeash(true, true);
            beast.setFlying(false);
            CompoundTag saved = new CompoundTag();
            if (!beast.saveAsPassenger(saved)) return InteractionResult.FAIL;
            ItemStack full = player.getItemInHand(hand); // in creative mode the other one is only a copy
            CompoundTag all = new CompoundTag();
            all.put(BEAST, saved);
            all.putString("Name", Component.Serializer.toJson(beast.getDisplayName(), level.registryAccess()));
            full.set(DataComponents.CUSTOM_DATA, CustomData.of(all));
            level.sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY(0.5), beast.getZ(), 20, beast.getBbWidth() * 0.4, beast.getBbHeight() * 0.3, beast.getBbWidth() * 0.4, 0.02);
            beast.playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 1, 1.2F);
            beast.discard();
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!isFull(context.getItemInHand())) return InteractionResult.PASS;
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() != null) release(level, context.getPlayer(), context.getItemInHand(), Vec3.atBottomCenterOf(new BlockPlaceContext(context).getClickedPos()));
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isFull(stack)) return InteractionResultHolder.pass(stack);
        if (level instanceof ServerLevel server) release(server, player, stack, player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(2.5)));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static void release(ServerLevel level, Player player, ItemStack stack, Vec3 at) {
        CompoundTag saved = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(BEAST);
        Entity entity = EntityType.create(saved, level).orElse(null);
        if (!(entity instanceof Beast beast)) return;
        // big ones need some room: a little higher or closer to the player
        for (Vec3 spot : List.of(at, at.add(0, 1, 0), at.add(0, 2, 0), player.position(), player.position().add(0, 1, 0))) {
            beast.moveTo(spot.x, spot.y, spot.z, player.getYRot(), 0);
            if (!level.noCollision(beast)) continue;
            if (level.getEntity(beast.getUUID()) != null) beast.setUUID(java.util.UUID.randomUUID()); // a copy made in creative mode
            beast.setOrderedToSit(false);
            beast.setInSittingPose(false);
            beast.setDeltaMovement(Vec3.ZERO);
            beast.resetFallDistance();
            level.addFreshEntity(beast);
            stack.remove(DataComponents.CUSTOM_DATA);
            level.sendParticles(ParticleTypes.POOF, beast.getX(), beast.getY(0.5), beast.getZ(), 20, beast.getBbWidth() * 0.4, beast.getBbHeight() * 0.3, beast.getBbWidth() * 0.4, 0.02);
            beast.playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 1, 0.9F);
            return;
        }
        player.displayClientMessage(Component.translatable("message.veilrealms.whistle.no_room"), true);
    }

    @Nullable
    private static Component name(ItemStack stack, TooltipContext context) {
        if (!isFull(stack) || context.registries() == null) return null;
        return Component.Serializer.fromJson(stack.get(DataComponents.CUSTOM_DATA).copyTag().getString("Name"), context.registries());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isFull(stack) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Component name = name(stack, context);
        if (name != null) lines.add(name.copy().withStyle(ChatFormatting.GREEN));
        lines.add(Component.translatable(name == null ? "item.veilrealms.beast_whistle.tip" : "item.veilrealms.beast_whistle.full").withStyle(ChatFormatting.GRAY));
    }
}