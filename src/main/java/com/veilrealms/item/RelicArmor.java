package com.veilrealms.item;

import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModParticles;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** A single piece of armour that a boss leaves behind. It belongs to no set; what it adds is in ArmorStats, what it does is here. */
@EventBusSubscriber(modid = Veilrealms.MODID)
public class RelicArmor extends ArmorItem {
    public enum Gift {
        /** Only what ArmorStats adds. */
        STATS,
        /** Blows of its wearer heal. */
        DRAIN,
        /** Holds back half of all fire and burns whoever strikes its wearer. */
        FIRE,
        /** Glides like an elytra. */
        WINGS,
        /** Every few seconds one blow hits only a shadow. */
        SHADOW
    }

    private static final int SHADOW_REST = 300;
    private static final float DRAIN = 0.12F, MOST_DRAIN = 2, SMALL = 2;

    private final Gift gift;

    public RelicArmor(Gift gift, Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
        this.gift = gift;
    }

    private static boolean wears(LivingEntity who, EquipmentSlot slot, Gift gift) {
        return who.getItemBySlot(slot).getItem() instanceof RelicArmor armor && armor.gift == gift;
    }

    // ---------------------------------------------------------------- wings
    @Override
    public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
        return gift == Gift.WINGS && stack.getDamageValue() < stack.getMaxDamage() - 1;
    }

    @Override
    public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
        if (gift != Gift.WINGS) return false;
        if (!entity.level().isClientSide && (flightTicks + 1) % 10 == 0) {
            if ((flightTicks + 1) % 20 == 0) stack.hurtAndBreak(1, entity, EquipmentSlot.CHEST);
            entity.gameEvent(GameEvent.ELYTRA_GLIDE);
        }
        return true;
    }

    // ---------------------------------------------------------------- blows
    /** Last, so that a blow that another rule already stopped does not use up the shadow. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onIncoming(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (!(victim.level() instanceof ServerLevel level) || victim.invulnerableTime > 10 && event.getAmount() <= SMALL) return;
        if ((source.is(DamageTypeTags.IS_FIRE) || source.is(ModDamage.HELLFIRE)) && wears(victim, EquipmentSlot.CHEST, Gift.FIRE)) event.setAmount(event.getAmount() * 0.5F);
        if (victim instanceof Player player && event.getAmount() > SMALL && source.getEntity() != null && source.getEntity() != player && !source.is(ModDamage.TRUE) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && wears(player, EquipmentSlot.HEAD, Gift.SHADOW)) {
            var mask = player.getItemBySlot(EquipmentSlot.HEAD);
            if (player.getCooldowns().isOnCooldown(mask.getItem())) return;
            event.setCanceled(true);
            player.getCooldowns().addCooldown(mask.getItem(), SHADOW_REST);
            level.sendParticles(ModParticles.SHADE.get(), player.getX(), player.getY() + 1, player.getZ(), 30, 0.3, 0.6, 0.3, 0.04);
            level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.PLAYERS, 1, 1.3F);
            player.displayClientMessage(Component.translatable("message.veilrealms.shadow_took_it"), true);
        }
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getNewDamage() <= 0 || !(event.getSource().getDirectEntity() instanceof LivingEntity attacker) || attacker == victim) return;
        if (wears(victim, EquipmentSlot.CHEST, Gift.FIRE)) attacker.igniteForSeconds(4);
        if (victim instanceof Enemy && wears(attacker, EquipmentSlot.LEGS, Gift.DRAIN)) attacker.heal(Math.min(MOST_DRAIN, event.getNewDamage() * DRAIN));
    }

}