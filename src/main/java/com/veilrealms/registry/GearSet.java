package com.veilrealms.registry;

import com.veilrealms.Veilrealms;
import com.veilrealms.item.SetArmorItem;
import java.util.EnumMap;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** A gem with five tools and four pieces of armour: diamond and better, a little more with every realm. */
public record GearSet(DeferredItem<Item> gem, DeferredHolder<ArmorMaterial, ArmorMaterial> armor) {
    /**
     * @param damage     of the sword as a whole; diamond has 7
     * @param speed      attack speed of the sword; vanilla swords have -2.4
     * @param durability in tool uses
     * @param points     armour of boots, leggings, chestplate, helmet; diamond has 3, 6, 8, 3
     */
    static GearSet create(String name, int damage, float speed, float digging, int durability, int[] points, float toughness, float knockback, BiFunction<Tier, Item.Properties, SwordItem> sword) {
        DeferredItem<Item> gem = ModItems.ITEMS.registerSimpleItem(name);
        Supplier<Ingredient> repair = () -> Ingredient.of(gem.get());
        Tier tier = new SimpleTier(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, durability, digging, 3.0F, 16, repair);
        ModItems.ITEMS.registerItem(name + "_sword", p -> sword.apply(tier, p.attributes(SwordItem.createAttributes(tier, damage - 4, speed))));
        ModItems.ITEMS.registerItem(name + "_pickaxe", p -> new PickaxeItem(tier, p.attributes(PickaxeItem.createAttributes(tier, 1.0F, -2.8F))));
        ModItems.ITEMS.registerItem(name + "_axe", p -> new AxeItem(tier, p.attributes(AxeItem.createAttributes(tier, 5.0F, -3.0F))));
        ModItems.ITEMS.registerItem(name + "_shovel", p -> new ShovelItem(tier, p.attributes(ShovelItem.createAttributes(tier, 1.5F, -3.0F))));
        ModItems.ITEMS.registerItem(name + "_hoe", p -> new HoeItem(tier, p.attributes(HoeItem.createAttributes(tier, -3.0F, 0.0F))));
        return new GearSet(gem, armor(name, new String[] {"boots", "leggings", "chestplate", "helmet"}, points, toughness, knockback, durability / 47, repair));
    }

    /** Registers a material and its four pieces. Boots, leggings, chest and helmet, in this order everywhere. */
    static DeferredHolder<ArmorMaterial, ArmorMaterial> armor(String name, String[] pieces, int[] points, float toughness, float knockback, int durability, Supplier<Ingredient> repair) {
        ArmorItem.Type[] types = {ArmorItem.Type.BOOTS, ArmorItem.Type.LEGGINGS, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.HELMET};
        DeferredHolder<ArmorMaterial, ArmorMaterial> material = ModItems.ARMOR_MATERIALS.register(name, () -> new ArmorMaterial(Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
            for (int i = 0; i < 4; i++) m.put(types[i], points[i]);
            m.put(ArmorItem.Type.BODY, points[2]);
        }), 18, SoundEvents.ARMOR_EQUIP_DIAMOND, repair, List.of(new ArmorMaterial.Layer(Veilrealms.id(name))), toughness, knockback));
        for (int i = 3; i >= 0; i--) {
            ArmorItem.Type type = types[i];
            ModItems.ITEMS.registerItem(name + "_" + pieces[i], p -> new SetArmorItem(name, material, type, p.durability(type.getDurability(durability))));
        }
        return material;
    }
}
