package com.veilrealms.accessory;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Something worn in an accessory slot. All it does is described by its bonuses, so a new one is a single line in ModItems. */
public class AccessoryItem extends Item {
    public enum Kind {
        AMULET("amulet"), RING("ring"), CHARM("charm");

        public final String id;

        Kind(String id) {
            this.id = id;
        }
    }

    public record Bonus(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        /** Adds a fixed amount: 20 mana, 0.1 = 10% of spell power or magic protection. */
        public static Bonus add(Holder<Attribute> attribute, double amount) {
            return new Bonus(attribute, amount, AttributeModifier.Operation.ADD_VALUE);
        }

        /** Raises the stat by a share of its base value: 0.1 = 10%. */
        public static Bonus percent(Holder<Attribute> attribute, double share) {
            return new Bonus(attribute, share, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        }
    }

    public final Kind kind;
    public final List<Bonus> bonuses;

    public AccessoryItem(Kind kind, List<Bonus> bonuses, Properties properties) {
        super(properties);
        this.kind = kind;
        this.bonuses = bonuses;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!Accessories.equip(player, stack)) {
            player.displayClientMessage(Component.translatable("message.veilrealms.accessory_full"), true);
            return InteractionResultHolder.fail(stack);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.PLAYERS, 1.0F, 1.3F);
        return InteractionResultHolder.success(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("accessory.veilrealms." + kind.id).withStyle(ChatFormatting.GRAY));
        for (Bonus b : bonuses) lines.add(b.attribute().value().toComponent(new AttributeModifier(Accessories.id(0), b.amount(), b.operation()), flag));
    }
}
