package com.veilrealms.item;

import com.veilrealms.Veilrealms;
import com.veilrealms.registry.ModAttributes;
import com.veilrealms.registry.ModItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;

/** What one piece of each armour adds on top of its armour points. To balance a set, change its line here. */
@EventBusSubscriber(modid = Veilrealms.MODID)
public final class ArmorStats {
    private record Bonus(Holder<Attribute> attribute, double amount) {}

    private static final Map<ResourceKey<ArmorMaterial>, List<Bonus>> PER_PIECE = new HashMap<>();

    static {
        // vanilla armour: magic protection only
        set(ArmorMaterials.LEATHER, 0.01);
        set(ArmorMaterials.CHAIN, 0.02);
        set(ArmorMaterials.IRON, 0.01);
        set(ArmorMaterials.TURTLE, 0.03);
        set(ArmorMaterials.GOLD, 0.04);
        set(ArmorMaterials.DIAMOND, 0.03);
        set(ArmorMaterials.NETHERITE, 0.04);
        // Veilrealms armour
        set(ModItems.MOONSILVER_ARMOR, 0.04, mana(15));
        set(ModItems.FROSTITE.armor(), 0.07, mana(5));
        set(ModItems.STORMITE.armor(), 0.05, mana(10), new Bonus(ModAttributes.SPELL_POWER, 0.05));
        set(ModItems.SPORITE.armor(), 0.06, mana(5), new Bonus(Attributes.MAX_HEALTH, 1));
        // single pieces of the bosses. Jump strength 0.42 and walking speed 0.1 are what everybody has
        set(ModItems.FROSTLEAP_BOOTS, 0.07, new Bonus(Attributes.JUMP_STRENGTH, 0.13), new Bonus(Attributes.SAFE_FALL_DISTANCE, 7), new Bonus(Attributes.MOVEMENT_SPEED, 0.008));
        set(ModItems.BLOODFROST_LEGGINGS, 0.07, mana(10));
        set(ModItems.DRAGONFIRE_CHESTPLATE, 0.08, new Bonus(Attributes.MAX_HEALTH, 2));
        set(ModItems.FALLEN_WINGS, 0.08, mana(20), new Bonus(ModAttributes.SPELL_POWER, 0.05));
        set(ModItems.PANDEAS_MASK, 0.10, mana(40), new Bonus(ModAttributes.SPELL_POWER, 0.10));
        set(ModItems.ARCANE_ARMOR, 0.10, mana(30), new Bonus(ModAttributes.SPELL_POWER, 0.08));
    }

    private static Bonus mana(int amount) {
        return new Bonus(ModAttributes.MAX_MANA, amount);
    }

    private static void set(Holder<ArmorMaterial> material, double magicProtection, Bonus... more) {
        set(material.unwrapKey().orElseThrow(), magicProtection, more);
    }

    private static void set(ResourceKey<ArmorMaterial> material, double magicProtection, Bonus... more) {
        var list = new java.util.ArrayList<>(List.of(more));
        list.add(0, new Bonus(ModAttributes.MAGIC_PROTECTION, magicProtection));
        PER_PIECE.put(material, List.copyOf(list));
    }

    private static void set(net.neoforged.neoforge.registries.DeferredItem<RelicArmor> piece, double magicProtection, Bonus... more) {
        // the items do not exist yet when this is read; a piece and its material have the same name
        set(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ARMOR_MATERIAL, piece.getId()), magicProtection, more);
    }

    @SubscribeEvent
    static void addBonuses(ItemAttributeModifierEvent event) {
        if (!(event.getItemStack().getItem() instanceof ArmorItem armor)) return;
        var bonuses = armor.getMaterial().unwrapKey().map(PER_PIECE::get).orElse(null);
        if (bonuses == null) return;
        // one id per body slot, or the four pieces would replace each other instead of adding up
        var id = Veilrealms.id("armor." + armor.getType().getName());
        for (Bonus b : bonuses) event.addModifier(b.attribute(), new AttributeModifier(id, b.amount(), AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.bySlot(armor.getEquipmentSlot()));
    }

    private ArmorStats() {}
}
