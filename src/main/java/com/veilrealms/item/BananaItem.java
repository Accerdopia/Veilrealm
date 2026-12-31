package com.veilrealms.item;

import com.veilrealms.entity.IceMissile;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** What the Icy Monkey throws. Thrown back, it hurts the monkey far more than anybody else. */
public class BananaItem extends Item {
    private static final float DAMAGE = 3;

    public BananaItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.blockPosition(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.8F, 0.7F);
        if (!level.isClientSide) level.addFreshEntity(new IceMissile(player, IceMissile.Kind.BANANA, 0.5F, DAMAGE).fly(player.getLookAngle(), 1.6F));
        player.getCooldowns().addCooldown(this, 8);
        stack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.banana.tip").withStyle(ChatFormatting.GRAY));
    }
}