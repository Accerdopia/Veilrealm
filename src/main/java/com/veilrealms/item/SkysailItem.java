package com.veilrealms.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Glides while it is held in either hand: about four and a half blocks forward for each one down. Sneak to drop. */
public class SkysailItem extends Item {
    private static final double SINK = 0.11, PUSH = 0.045;

    public SkysailItem(Properties properties) {
        super(properties);
    }

    /** Runs on both sides: the client moves the player, the server forgets the fall. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!(entity instanceof Player player) || player.getMainHandItem() != stack && player.getOffhandItem() != stack) return;
        Vec3 speed = player.getDeltaMovement();
        if (player.onGround() || player.isInWater() || player.isInLava() || player.isPassenger() || player.isFallFlying() || player.getAbilities().flying || player.isShiftKeyDown() || speed.y >= 0) return;
        Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot()).scale(PUSH);
        player.setDeltaMovement(speed.x + ahead.x, Math.max(speed.y, -SINK), speed.z + ahead.z);
        player.resetFallDistance();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.skysail.tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.veilrealms.skysail.tip2").withStyle(ChatFormatting.GRAY));
    }
}
