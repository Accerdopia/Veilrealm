package com.veilrealms.item;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;

/** A sword that leaves an effect on whatever it hits. */
public class ElementSwordItem extends SwordItem {
    private final Supplier<MobEffectInstance> onHit;

    public ElementSwordItem(Tier tier, Supplier<MobEffectInstance> onHit, Properties properties) {
        super(tier, properties);
        this.onHit = onHit;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.addEffect(onHit.get(), attacker);
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.element_sword.tip", Component.translatable(onHit.get().getDescriptionId())).withStyle(ChatFormatting.GRAY));
    }
}
