package com.veilrealms.client;

import com.veilrealms.Veilrealms;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Where a material is found and what it is for. An item has a hint as soon as there is a text "(its name).hint1". */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class Hints {
    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        if (!BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem()).getNamespace().equals(Veilrealms.MODID)) return;
        if (ArmorTooltip.isOurs(event.getItemStack())) return; // has its own place for it
        String name = event.getItemStack().getDescriptionId() + ".hint";
        for (int i = 1; I18n.exists(name + i); i++) event.getToolTip().add(Math.min(i, event.getToolTip().size()), Component.translatable(name + i).withStyle(ChatFormatting.GRAY));
    }

    private Hints() {}
}