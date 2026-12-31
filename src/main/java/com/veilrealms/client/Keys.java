package com.veilrealms.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.veilrealms.Veilrealms;
import com.veilrealms.magic.Magic;
import com.veilrealms.magic.Magic.Action;
import com.veilrealms.magic.MagicData;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** All of the mod's keys. Players can change them under Options, Controls. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
final class Keys {
    static final KeyMapping SPELLBOOK = key("spellbook", GLFW.GLFW_KEY_K), ACCESSORIES = key("accessories", GLFW.GLFW_KEY_J), NEXT_LOADOUT = key("next_loadout", GLFW.GLFW_KEY_N), ENCYCLOPEDIA = key("encyclopedia", GLFW.GLFW_KEY_H), QUESTS = key("quests", GLFW.GLFW_KEY_O), JOURNAL = key("journal", GLFW.GLFW_KEY_Y), BREATH = key("breath", GLFW.GLFW_KEY_C), DESCEND = key("descend", GLFW.GLFW_KEY_X), MAP = key("map", GLFW.GLFW_KEY_M), STATS = key("stats", GLFW.GLFW_KEY_U);
    static final KeyMapping[] CAST = {key("cast_1", GLFW.GLFW_KEY_R), key("cast_2", GLFW.GLFW_KEY_G), key("cast_3", GLFW.GLFW_KEY_V), key("cast_4", GLFW.GLFW_KEY_B)};

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.veilrealms." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, "key.categories.veilrealms");
    }

    static void send(int kind, int index, String spell) {
        PacketDistributor.sendToServer(new Action(kind, index, spell));
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        while (SPELLBOOK.consumeClick()) if (mc.screen == null) mc.setScreen(new SpellbookScreen());
        while (ENCYCLOPEDIA.consumeClick()) if (mc.screen == null) mc.setScreen(new EncyclopediaScreen());
        while (QUESTS.consumeClick()) if (mc.screen == null) mc.setScreen(new QuestScreen());
        while (STATS.consumeClick()) if (mc.screen == null) mc.setScreen(new StatsScreen());
        while (JOURNAL.consumeClick()) if (mc.screen == null) mc.setScreen(new BeastJournalScreen());
        while (MAP.consumeClick()) if (mc.screen == null) {
            if (com.veilrealms.item.VeilMapItem.carries(mc.player)) mc.setScreen(new MapScreen());
            else mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.veilrealms.no_map"), true);
        }
        while (ACCESSORIES.consumeClick()) send(Action.ACCESSORIES, 0, "");
        while (NEXT_LOADOUT.consumeClick()) send(Action.LOADOUT, (Magic.get(mc.player).loadout() + 1) % MagicData.LOADOUTS, "");
        for (int i = 0; i < CAST.length; i++) while (CAST[i].consumeClick()) send(Action.CAST, i, "");
    }

    @EventBusSubscriber(modid = Veilrealms.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent
        static void register(RegisterKeyMappingsEvent event) {
            event.register(SPELLBOOK);
            event.register(ACCESSORIES);
            event.register(NEXT_LOADOUT);
            event.register(ENCYCLOPEDIA);
            event.register(QUESTS);
            event.register(JOURNAL);
            event.register(BREATH);
            event.register(DESCEND);
            event.register(MAP);
            event.register(STATS);
            for (KeyMapping k : CAST) event.register(k);
        }
    }

    private Keys() {}
}
