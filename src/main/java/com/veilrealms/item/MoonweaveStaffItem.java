package com.veilrealms.item;

import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Every staff: right-click casts the selected spell, sneak + right-click selects the next one of the loadout. */
public class MoonweaveStaffItem extends Item {
    public MoonweaveStaffItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        MagicData data = Magic.get(player);
        if (player.isSecondaryUseActive()) {
            if (!level.isClientSide) {
                MagicData next = data.next();
                Magic.set(player, next);
                next.selected().ifPresent(s -> player.displayClientMessage(s.displayName(), true));
            }
            return InteractionResultHolder.consume(stack);
        }
        // the button is held down: wait without swinging the arm
        if (data.selected().map(s -> data.cooldown(s, level.getGameTime()) > 0).orElse(false)) return InteractionResultHolder.fail(stack);
        if (player instanceof ServerPlayer server) Magic.cast(server, data.slot());
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public int getEnchantmentValue() {
        return 15;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.moonweave_staff.tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.veilrealms.moonweave_staff.tip2").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.veilrealms.moonweave_staff.tip3").withStyle(ChatFormatting.GRAY));
    }
}