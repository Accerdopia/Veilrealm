package com.veilrealms.item;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** The weapon of a boss: an edge that works on every hit, a power on right-click, or both. Either may be null. */
public class RelicSword extends SwordItem {
    private final Relics.Edge edge;
    private final Relics.Power power;

    public RelicSword(Tier tier, Relics.Edge edge, Relics.Power power, Properties properties) {
        super(tier, properties);
        this.edge = edge;
        this.power = power;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (edge != null && attacker instanceof Player player && target.level() instanceof ServerLevel level) edge.hit(level, target, player);
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return Relics.use(level, player, hand, power);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Relics.describe(stack, edge, power, lines);
    }
}