package com.veilrealms.item;

import com.veilrealms.registry.ModParticles;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The boss sword: right-click dashes forward and cuts every monster in the way. */
public class HollowBladeItem extends SwordItem {
    private static final int COOLDOWN = 50;
    private static final double REACH = 6.0;

    public HollowBladeItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Vec3 dir = Vec3.directionFromRotation(Math.max(-25.0F, Math.min(25.0F, player.getXRot())), player.getYRot());
        player.push(dir.x * 1.5, dir.y * 0.6 + 0.2, dir.z * 1.5);
        player.resetFallDistance();
        if (level instanceof ServerLevel server) {
            AABB path = player.getBoundingBox().expandTowards(dir.scale(REACH)).inflate(0.8);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, e -> e != player && e instanceof Enemy)) {
                e.hurt(level.damageSources().playerAttack(player), 9.0F);
            }
            for (int i = 0; i < 12; i++) {
                Vec3 p = player.position().add(dir.scale(i * REACH / 12)).add(0, 1, 0);
                server.sendParticles(ModParticles.DUSK.get(), p.x, p.y, p.z, 4, 0.2, 0.3, 0.2, 0.02);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.7F);
            stack.hurtAndBreak(2, player, LivingEntity.getSlotForHand(hand));
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.hollow_blade.tip").withStyle(ChatFormatting.GRAY));
    }
}