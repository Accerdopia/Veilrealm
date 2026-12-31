package com.veilrealms.magic;

import com.veilrealms.Veilrealms;
import com.veilrealms.item.SetArmorItem;
import com.veilrealms.realm.Realm;
import com.veilrealms.registry.ModAttributes;
import com.veilrealms.registry.ModDamage;
import com.veilrealms.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Magic protection, and what a full set of each armour does. */
@EventBusSubscriber(modid = Veilrealms.MODID)
public final class SetBonuses {
    private static final int INTERVAL = 10;
    private static final float ELEMENT_RESISTANCE = 0.4F;

    public static float extraRegen(Player player) {
        return SetArmorItem.full(player, ModItems.MOONSILVER_ARMOR) || SetArmorItem.full(player, ModItems.ARCANE_ARMOR) ? 3 : 0;
    }

    public static float costFactor(Player player) {
        return SetArmorItem.full(player, ModItems.ARCANE_ARMOR) ? 0.75F : 1;
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % INTERVAL != 0) return;
        if (SetArmorItem.full(player, ModItems.MOONSILVER_ARMOR) && (player.level().dimension() == Realm.MOONLIT.dimension || player.level().isNight())) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, true, false));
        }
        if (SetArmorItem.full(player, ModItems.FROSTITE.armor())) player.setTicksFrozen(0);
        if (SetArmorItem.full(player, ModItems.STORMITE.armor())) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.JUMP, 40, 0, true, false));
        }
        if (SetArmorItem.full(player, ModItems.SPORITE.armor())) {
            player.removeEffect(MobEffects.POISON);
            if (player.tickCount % (INTERVAL * 8) == 0) player.heal(1);
        }
    }

    @SubscribeEvent
    static void onFall(LivingFallEvent event) {
        if (SetArmorItem.full(event.getEntity(), ModItems.STORMITE.armor())) event.setDamageMultiplier(0);
        else if (SetArmorItem.full(event.getEntity(), ModItems.MOONSILVER_ARMOR)) event.setDamageMultiplier(event.getDamageMultiplier() * 0.4F);
    }

    /** Runs after armour and enchantments. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        float damage = event.getNewDamage();
        if (source.is(ModDamage.IS_MAGIC) && victim.getAttribute(ModAttributes.MAGIC_PROTECTION) != null) damage *= 1 - (float) victim.getAttributeValue(ModAttributes.MAGIC_PROTECTION);
        if ((source.is(DamageTypeTags.IS_FIRE) || source.is(ModDamage.HELLFIRE)) && SetArmorItem.full(victim, ModItems.FROSTITE.armor())) damage *= 1 - ELEMENT_RESISTANCE;
        if (source.is(ModDamage.SHADOW) && SetArmorItem.full(victim, ModItems.SPORITE.armor())) damage *= 1 - ELEMENT_RESISTANCE;
        event.setNewDamage(damage);
    }

    /** Frostite chills whoever strikes its wearer. */
    @SubscribeEvent
    static void onHit(LivingDamageEvent.Post event) {
        if (event.getSource().getDirectEntity() instanceof LivingEntity attacker && attacker != event.getEntity() && SetArmorItem.full(event.getEntity(), ModItems.FROSTITE.armor())) {
            attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), event.getEntity());
        }
    }

    private SetBonuses() {}
}
