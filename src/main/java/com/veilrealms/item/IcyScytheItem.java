package com.veilrealms.item;

import com.veilrealms.entity.IceMissile;
import com.veilrealms.entity.IceSpike;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.MagicData;
import com.veilrealms.registry.ModAttributes;
import com.veilrealms.registry.ModEffects;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Frozen Sorcerer's weapon. Left-click shoots ice crystals for free, right-click raises ice spikes for mana. */
public class IcyScytheItem extends Item {
    public static final int SPIKE_COST = 20;
    private static final int SHOT_INTERVAL = 11, SPIKE_COOLDOWN = 40;
    private static final float CRYSTAL_DAMAGE = 8, SPIKE_DAMAGE = 10;
    private static final String NEXT_SHOT = "veilrealms:next_crystal";

    public IcyScytheItem(Properties properties) {
        super(properties);
    }

    /** Every left-click swings the arm, whether it points at the air, a block or a monster. Mining swings every tick, hence the interval. */
    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity holder, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && holder instanceof ServerPlayer player && !player.isSpectator() && !ModEffects.isStunned(player)) {
            long now = player.level().getGameTime(), next = player.getPersistentData().getLong(NEXT_SHOT);
            if (now >= next || next - now > SHOT_INTERVAL) {
                player.getPersistentData().putLong(NEXT_SHOT, now + SHOT_INTERVAL);
                Vec3 look = player.getLookAngle();
                float power = (float) player.getAttributeValue(ModAttributes.SPELL_POWER);
                player.level().addFreshEntity(new IceMissile(player, IceMissile.Kind.CRYSTAL, 0.5F, CRYSTAL_DAMAGE * power)
                        .from(player.getEyePosition().add(look.scale(0.6)).subtract(0, 0.35, 0)).fly(look, 1.7F));
                player.level().playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.7F);
            }
        }
        return false;
    }

    /** The crystal does the damage, also at arm's length. */
    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (ModEffects.isStunned(player)) return InteractionResultHolder.fail(stack);
        MagicData data = Magic.get(player);
        boolean free = player.getAbilities().instabuild;
        if (!free && data.mana() < SPIKE_COST) {
            player.displayClientMessage(Component.translatable("message.veilrealms.no_mana"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (level instanceof ServerLevel server) {
            if (!free) Magic.set(player, data.withMana(data.mana() - SPIKE_COST));
            Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
            IceSpike.line(server, player, ahead, SPIKE_DAMAGE * (float) player.getAttributeValue(ModAttributes.SPELL_POWER), 0);
        }
        player.getCooldowns().addCooldown(this, SPIKE_COOLDOWN);
        return InteractionResultHolder.consume(stack); // without a swing, which would shoot a crystal as well
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.veilrealms.icy_scythe.tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("item.veilrealms.icy_scythe.tip2", SPIKE_COST).withStyle(ChatFormatting.GRAY));
    }
}