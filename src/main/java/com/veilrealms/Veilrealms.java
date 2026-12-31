package com.veilrealms;

import com.veilrealms.accessory.Accessories;
import com.veilrealms.accessory.AccessoryMenu;
import com.veilrealms.entity.boss.BossProgress;
import com.veilrealms.magic.Magic;
import com.veilrealms.registry.ModAttributes;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEffects;
import com.veilrealms.registry.ModEntities;
import com.veilrealms.registry.ModItems;
import com.veilrealms.registry.ModWorldgen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.util.ObfuscationReflectionHelper;

@Mod(Veilrealms.MODID)
public class Veilrealms {
    public static final String MODID = "veilrealms";

    public Veilrealms(IEventBus bus) {
        ModAttributes.ATTRIBUTES.register(bus);
        ModBlocks.BLOCKS.register(bus);
        ModItems.ARMOR_MATERIALS.register(bus);
        com.veilrealms.item.VeilMapItem.COMPONENTS.register(bus);
        ModItems.ITEMS.register(bus);
        ModItems.TABS.register(bus);
        com.veilrealms.registry.ModParticles.PARTICLES.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModEffects.EFFECTS.register(bus);
        ModWorldgen.STRUCTURE_TYPES.register(bus);
        ModWorldgen.PLACEMENTS.register(bus);
        ModWorldgen.PIECE_TYPES.register(bus);
        ModWorldgen.FEATURES.register(bus);
        AccessoryMenu.MENUS.register(bus);
        BossProgress.init();
        com.veilrealms.quest.Quests.init();
        com.veilrealms.entity.wild.BeastFriends.init();
        Accessories.init();
        Magic.ATTACHMENTS.register(bus);
        bus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(Veilrealms::raiseHealthLimit));
        // the game keeps these two to the server; the stats screen shows them
        Attributes.ATTACK_DAMAGE.value().setSyncable(true);
        Attributes.KNOCKBACK_RESISTANCE.value().setSyncable(true);
    }

    /** The game caps health at 1024. Bosses that fight a whole group need more. */
    private static void raiseHealthLimit() {
        if (Attributes.MAX_HEALTH.value() instanceof RangedAttribute health && health.getMaxValue() < 100000) {
            ObfuscationReflectionHelper.setPrivateValue(RangedAttribute.class, health, 100000.0, "maxValue");
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}