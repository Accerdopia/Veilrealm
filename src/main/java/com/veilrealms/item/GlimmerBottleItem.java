package com.veilrealms.item;

import com.veilrealms.entity.wild.Animals;
import com.veilrealms.registry.ModEntities;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A glimmerfly in a bottle. Let go, it thanks with its light. */
public class GlimmerBottleItem extends Item {
    public static final int LIGHT = 3600;

    public GlimmerBottleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        Animals.Glimmerfly fly = ModEntities.GLIMMERFLY.get().create(level);
        if (fly == null) return InteractionResultHolder.fail(stack);
        Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(0.8));
        fly.moveTo(at.x, at.y, at.z, player.getYRot(), 0);
        level.addFreshEntity(fly);
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, LIGHT, 0, false, false, true));
        fly.playSound(SoundEvents.BOTTLE_EMPTY, 1, 1.5F);
        return InteractionResultHolder.consume(ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.glimmer_bottle.tip").withStyle(ChatFormatting.GRAY));
    }
}