package com.veilrealms.item;

import com.veilrealms.Veilrealms;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;

/** Fits every dragon that is grown up. It never breaks. */
public class DragonArmorItem extends Item {
    /** The colour of the metal on the dragon. */
    public final int color;

    public DragonArmorItem(int color, double armor, double toughness, Properties properties) {
        super(properties.stacksTo(1).attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, new AttributeModifier(Veilrealms.id("dragon_armor"), armor, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.BODY)
                .add(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(Veilrealms.id("dragon_armor"), toughness, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.BODY).build()));
        this.color = color;
    }
}