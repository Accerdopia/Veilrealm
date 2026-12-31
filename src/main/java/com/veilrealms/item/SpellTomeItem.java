package com.veilrealms.item;

import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
import com.veilrealms.magic.Spell;
import java.util.List;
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

/** Teaches one spell and is used up. */
public class SpellTomeItem extends Item {
    private final Spell spell;

    public SpellTomeItem(Spell spell, Properties properties) {
        super(properties);
        this.spell = spell;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            MagicData data = Magic.get(player);
            if (data.known().contains(spell)) {
                player.displayClientMessage(Component.translatable("message.veilrealms.spell_known"), true);
                return InteractionResultHolder.fail(stack);
            }
            Magic.set(player, data.learn(spell));
            stack.consume(1, player);
            player.displayClientMessage(Component.translatable("message.veilrealms.spell_learned", spell.displayName()), true);
            level.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.2F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(spell.displayName());
        lines.add(spell.description());
        lines.add(Component.translatable("item.veilrealms.tome.cost", spell.cost).withStyle(net.minecraft.ChatFormatting.BLUE));
    }
}