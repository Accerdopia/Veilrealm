package com.veilrealms.item;

import com.veilrealms.magic.Magic;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Drink it to get mana back. */
public class ManaFlaskItem extends Item {
    public static final int MANA = 60;
    private static final int PAUSE = 100;

    public ManaFlaskItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (Magic.get(player).mana() >= Magic.maxMana(player)) return InteractionResultHolder.fail(player.getItemInHand(hand));
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        if (!(drinker instanceof Player player)) return stack;
        if (player instanceof ServerPlayer) {
            var data = Magic.get(player);
            Magic.set(player, data.withMana(Math.min(Magic.maxMana(player), data.mana() + MANA)));
            player.getCooldowns().addCooldown(this, PAUSE);
        }
        return ItemUtils.createFilledResult(stack, player, Items.GLASS_BOTTLE.getDefaultInstance());
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity drinker) {
        return 24;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.mana_flask.tip", MANA).withStyle(ChatFormatting.GRAY));
    }
}