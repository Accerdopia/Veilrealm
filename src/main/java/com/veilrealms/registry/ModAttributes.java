package com.veilrealms.registry;

import com.veilrealms.Veilrealms;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.PercentageAttribute;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The magic stats. Armour, staffs, accessories and commands (/attribute) all change magic through these. */
@EventBusSubscriber(modid = Veilrealms.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ModAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, Veilrealms.MODID);

    public static final DeferredHolder<Attribute, Attribute> MAX_MANA = ATTRIBUTES.register("max_mana",
            () -> new RangedAttribute("attribute.veilrealms.max_mana", 100, 0, 10000).setSyncable(true));
    /** Mana per second. */
    public static final DeferredHolder<Attribute, Attribute> MANA_REGEN = ATTRIBUTES.register("mana_regen",
            () -> new RangedAttribute("attribute.veilrealms.mana_regen", 3, 0, 1000).setSyncable(true));
    /** Multiplies the damage and healing of spells. */
    public static final DeferredHolder<Attribute, Attribute> SPELL_POWER = ATTRIBUTES.register("spell_power",
            () -> new PercentageAttribute("attribute.veilrealms.spell_power", 1, 0, 100).setSyncable(true));
    /** Share of magic damage that is ignored. Every living thing has it, so bosses can use it too. */
    public static final DeferredHolder<Attribute, Attribute> MAGIC_PROTECTION = ATTRIBUTES.register("magic_protection",
            () -> new PercentageAttribute("attribute.veilrealms.magic_protection", 0, 0, 0.8).setSyncable(true));

    @SubscribeEvent
    static void attach(EntityAttributeModificationEvent event) {
        event.add(EntityType.PLAYER, MAX_MANA);
        event.add(EntityType.PLAYER, MANA_REGEN);
        event.add(EntityType.PLAYER, SPELL_POWER);
        for (var type : event.getTypes()) if (!event.has(type, MAGIC_PROTECTION)) event.add(type, MAGIC_PROTECTION);
    }

    private ModAttributes() {}
}
