package com.veilrealms.item;

import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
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

/** Crafting material that can also be used directly to restore mana. */
public class MoonDustItem extends Item {
    private static final float RESTORED = 30.0F;

    public MoonDustItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        MagicData data = Magic.get(player);
        float max = Magic.maxMana(player);
        if (data.mana() >= max) return InteractionResultHolder.pass(stack);
        if (!level.isClientSide) {
            Magic.set(player, data.withMana(Math.min(max, data.mana() + RESTORED)));
            stack.consume(1, player);
            player.getCooldowns().addCooldown(this, 20);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0F, 1.4F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.moon_dust.tip", (int) RESTORED).withStyle(ChatFormatting.GRAY));
    }
}