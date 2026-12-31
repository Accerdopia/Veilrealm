package com.veilrealms.item;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/** Armour with a bonus for wearing all four pieces. The bonuses themselves are in {@link com.veilrealms.magic.SetBonuses}. */
public class SetArmorItem extends ArmorItem {
    private final String set;

    public SetArmorItem(String set, Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
        this.set = set;
    }

    public static boolean full(LivingEntity entity, Holder<ArmorMaterial> material) {
        for (ItemStack stack : entity.getArmorSlots()) {
            if (!(stack.getItem() instanceof ArmorItem armor) || !armor.getMaterial().is(material.unwrapKey().orElseThrow())) return false;
        }
        return true;
    }

    /** The name of the set. The description is written by the client, in ArmorTooltip. */
    public String set() {
        return set;
    }
}
