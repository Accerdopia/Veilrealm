package com.veilrealms.item;

import com.veilrealms.magic.Blows;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What Astra leaves behind: right-click lets a star fall on the nearest enemies in front of the player. */
public class AstralBladeItem extends SwordItem {
    private static final int COOLDOWN = 80, STARS = 4;
    private static final double REACH = 14;
    private static final float DAMAGE = 14;

    public AstralBladeItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            Vec3 look = player.getLookAngle();
            List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(REACH), e -> e != player && e instanceof Enemy && e.isAlive() && player.hasLineOfSight(e)
                    && e.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize().dot(look) > 0.6);
            if (foes.isEmpty()) return InteractionResultHolder.fail(stack);
            foes.sort(Comparator.comparingDouble(player::distanceToSqr));
            for (LivingEntity foe : foes.subList(0, Math.min(STARS, foes.size()))) {
                for (int i = 0; i < 16; i++) server.sendParticles(ParticleTypes.END_ROD, foe.getX(), foe.getY(0.5) + i * 0.5, foe.getZ(), 1, 0.03, 0, 0.03, 0);
                server.sendParticles(ParticleTypes.FIREWORK, foe.getX(), foe.getY(0.5), foe.getZ(), 12, 0.2, 0.2, 0.2, 0.12);
                Blows.item(player, foe, "astral_blade");
                foe.hurt(level.damageSources().indirectMagic(player, player), DAMAGE);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.5F, 0.7F);
            stack.hurtAndBreak(2, player, LivingEntity.getSlotForHand(hand));
            player.getCooldowns().addCooldown(this, COOLDOWN);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.astral_blade.tip").withStyle(ChatFormatting.GRAY));
    }
}