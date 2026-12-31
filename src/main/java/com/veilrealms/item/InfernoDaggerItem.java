package com.veilrealms.item;

import com.veilrealms.registry.ModParticles;
import com.veilrealms.entity.MagicCircle;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
import com.veilrealms.registry.ModAttributes;
import com.veilrealms.registry.ModEffects;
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

/** Armageddon's weapon: fast, sets fire to what it hits, and right-click charges through monsters and leaves a trail of fire. */
public class InfernoDaggerItem extends SwordItem {
    public static final int COST = 20;
    private static final int COOLDOWN = 40;
    private static final double REACH = 8;
    private static final float DAMAGE = 12;

    public InfernoDaggerItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.igniteForSeconds(4);
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (ModEffects.isStunned(player)) return InteractionResultHolder.fail(stack);
        MagicData data = Magic.get(player);
        boolean free = player.getAbilities().instabuild;
        if (!free && data.mana() < COST) {
            player.displayClientMessage(Component.translatable("message.veilrealms.no_mana"), true);
            return InteractionResultHolder.fail(stack);
        }
        Vec3 way = Vec3.directionFromRotation(0, player.getYRot());
        player.push(way.x * 1.8, 0.15, way.z * 1.8);
        if (level instanceof ServerLevel server) {
            if (!free) Magic.set(player, data.withMana(data.mana() - COST));
            float power = (float) player.getAttributeValue(ModAttributes.SPELL_POWER);
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().expandTowards(way.scale(REACH)).inflate(0.8), e -> e != player && e instanceof Enemy)) {
                e.hurt(level.damageSources().playerAttack(player), DAMAGE * power);
                e.igniteForSeconds(5);
            }
            for (int i = 1; i <= REACH; i++) {
                Vec3 p = player.position().add(way.scale(i));
                if (i % 2 == 0) MagicCircle.place(server, player, MagicCircle.Kind.FIRE, p, 1.2, 4, 2 * power);
                server.sendParticles(ModParticles.EMBER.get(), p.x, p.y + 0.8, p.z, 8, 0.3, 0.5, 0.3, 0.03);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.2F, 0.8F);
            stack.hurtAndBreak(2, player, LivingEntity.getSlotForHand(hand));
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.inferno_dagger.tip", COST).withStyle(ChatFormatting.GRAY));
    }
}
