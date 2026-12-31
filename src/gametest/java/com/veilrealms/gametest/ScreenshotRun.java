package com.veilrealms.gametest;

import com.veilrealms.Veilrealms;
import com.veilrealms.block.BossAltarBlock;
import com.veilrealms.realm.Realm;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Dev tool: with -Pshots the client opens a fresh world, photographs a list of scenes and quits. */
@EventBusSubscriber(modid = Veilrealms.MODID, value = Dist.CLIENT)
public final class ScreenshotRun {
    /** What a text would be in English, so that "#button Mastery" works in every language. */
    private static String english(net.minecraft.network.chat.Component text) {
        if (!(text.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t)) return null;
        try (var in = com.veilrealms.Veilrealms.class.getResourceAsStream("/assets/veilrealms/lang/en_us.json")) {
            var word = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().get(t.getKey());
            return word == null ? null : word.getAsString();
        } catch (java.io.IOException e) {
            return null;
        }
    }

    private record Scene(String name, int ticks, boolean hud, CameraType camera, List<String> commands) {}

    static final String IN = "execute in veilrealms:moonlit run ";
    private static final String OVER = "execute in minecraft:overworld run ";
    private static final List<Scene> ALL = List.of(
            new Scene("1_landscape", 130, false, CameraType.FIRST_PERSON, List.of("gamerule doMobSpawning false", "gamerule sendCommandFeedback false", IN + "tp @p 190 92 54 90 22")),
            new Scene("2_tower", 40, false, CameraType.FIRST_PERSON, List.of(IN + "tp @p 166 72 57 100 8")),
            new Scene("3_stairs", 40, false, CameraType.FIRST_PERSON, List.of(IN + "tp @p 146.5 21 47.5 -45 -5")),
            new Scene("4_gate", 30, false, CameraType.FIRST_PERSON, List.of(IN + "tp @p 192.5 21 54.5 -90 0")),
            new Scene("5_arena", 40, false, CameraType.FIRST_PERSON, List.of(IN + "tp @p 206.5 21 54.5 -90 0", IN + "summon veilrealms:hollow_king 219.5 22 54.5 {NoAI:1b,Rotation:[90f,0f]}")),
            new Scene("6_king", 20, false, CameraType.FIRST_PERSON, List.of(IN + "tp @p 214.5 21 54.5 -90 -12")),
            new Scene("7_mobs", 30, false, CameraType.FIRST_PERSON, List.of(IN + "tp @p 210.5 21 48.5 180 5", IN + "summon veilrealms:shade 209.3 21 45", IN + "summon veilrealms:gravebound_knight 211.7 21 45",
                    "execute as @e[type=veilrealms:shade] run data merge entity @s {NoAI:1b,Rotation:[0f,0f]}", "execute as @e[type=veilrealms:gravebound_knight] run data merge entity @s {NoAI:1b,Rotation:[0f,0f]}")),
            new Scene("8_staff_hud", 30, true, CameraType.FIRST_PERSON, List.of("gamemode survival @p", "effect give @p minecraft:resistance 100 5 true", IN + "tp @p 207.5 21 60.5 -120 0",
                    "item replace entity @p weapon.mainhand with veilrealms:moonweave_staff", "item replace entity @p hotbar.1 with veilrealms:hollow_blade", "item replace entity @p hotbar.2 with veilrealms:moonsilver_pickaxe",
                    "item replace entity @p hotbar.3 with veilrealms:moonlit_key", "item replace entity @p hotbar.4 with veilrealms:crypt_sigil", "item replace entity @p hotbar.5 with veilrealms:tome_shadow_step",
                    "item replace entity @p hotbar.6 with veilrealms:moonsilver_block", "item replace entity @p hotbar.7 with veilrealms:moonstone_brick_stairs", "item replace entity @p hotbar.8 with veilrealms:moonstone_brick_wall")),
            new Scene("9_armor", 30, false, CameraType.THIRD_PERSON_FRONT, List.of("item replace entity @p armor.head with veilrealms:moonsilver_helmet", "item replace entity @p armor.chest with veilrealms:moonsilver_chestplate",
                    "item replace entity @p armor.legs with veilrealms:moonsilver_leggings", "item replace entity @p armor.feet with veilrealms:moonsilver_boots")),
            new Scene("21_loadout_hud", 30, true, CameraType.FIRST_PERSON, List.of("clear @p", "#learn", "item replace entity @p weapon.mainhand with veilrealms:stormite_staff", "item replace entity @p hotbar.1 with veilrealms:frostite_sword", "item replace entity @p hotbar.2 with veilrealms:sporite_pickaxe",
                    "item replace entity @p hotbar.3 with veilrealms:hollow_heart", "item replace entity @p hotbar.4 with veilrealms:stormite_ring", "item replace entity @p hotbar.5 with veilrealms:tome_life_bloom", "item replace entity @p hotbar.6 with veilrealms:frostite_block", "item replace entity @p hotbar.7 with veilrealms:deepslate_sporite_ore", "item replace entity @p hotbar.8 with veilrealms:stormite")),
            new Scene("22_spellbook", 20, true, CameraType.FIRST_PERSON, List.of("#key K")),
            new Scene("22b_life_bloom_in_first_slot", 15, true, CameraType.FIRST_PERSON, List.of("#click 234 155", "#click 258 213")),
            new Scene("22c_cast_by_key", 5, true, CameraType.FIRST_PERSON, List.of("#close", "#key R", "#key V")),
            new Scene("22d_second_loadout", 10, true, CameraType.FIRST_PERSON, List.of("#key N")),
            new Scene("23_accessories", 20, true, CameraType.FIRST_PERSON, List.of("#key J")),
            new Scene("24_gear_sets", 50, false, CameraType.FIRST_PERSON, List.of("#close", "time set noon", OVER + "tp @p 200.5 -59.5 0.5 0 5", stand(197, "frostite", "helmet", "chestplate"), stand(199, "stormite", "helmet", "chestplate"), stand(202, "sporite", "helmet", "chestplate"), stand(204, "arcane", "hood", "robe"))),
            new Scene("24b_all_armor", 60, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", OVER + "tp @p 300.5 -59.7 1.2 0 9", armed(304, "moonsilver", "helmet", "chestplate", "moonsilver_sword"), armed(302, "frostite", "helmet", "chestplate", "frostite_sword"),
                    armed(300, "stormite", "helmet", "chestplate", "stormite_sword"), armed(298, "sporite", "helmet", "chestplate", "sporite_sword"), armed(296, "arcane", "hood", "robe", "moonweave_staff"))),
            new Scene("25_ores", 50, false, CameraType.FIRST_PERSON, List.of(OVER + "fill 236 -60 4 245 -56 5 stone", OVER + "fill 236 -60 4 245 -59 4 deepslate", OVER + "setblock 237 -58 4 veilrealms:frostite_ore", OVER + "setblock 237 -60 4 veilrealms:deepslate_frostite_ore", OVER + "setblock 239 -58 4 veilrealms:stormite_ore",
                    OVER + "setblock 239 -60 4 veilrealms:deepslate_stormite_ore", OVER + "setblock 241 -58 4 veilrealms:sporite_ore", OVER + "setblock 241 -60 4 veilrealms:deepslate_sporite_ore", OVER + "setblock 243 -60 4 veilrealms:frostite_block", OVER + "setblock 243 -59 4 veilrealms:stormite_block", OVER + "setblock 243 -58 4 veilrealms:sporite_block", OVER + "tp @p 240.5 -60 0 0 0")),
            new Scene("11_den_mouth", 110, false, CameraType.FIRST_PERSON, List.of("gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamemode creative @p", "effect clear @p", "clear @p", "#view 0 - 88 D+7 5 93 8")),
            new Scene("11b_den_hall", 40, false, CameraType.FIRST_PERSON, List.of("#boss 0", "#view 0 - 19 8 3 95 12")),
            new Scene("11c_den_back", 30, false, CameraType.FIRST_PERSON, List.of("#view 0 - -8 5 -17 -20 2")),
            new Scene("11d_den_side", 30, false, CameraType.FIRST_PERSON, List.of("#view 0 - 1 5 27 0 20")),
            new Scene("12_silk_mouth", 110, false, CameraType.FIRST_PERSON, List.of("#view 1 - 88 D+7 5 93 8")),
            new Scene("12b_silk_hall", 40, false, CameraType.FIRST_PERSON, List.of("#boss 1", "#view 1 - 19 8 3 95 12")),
            new Scene("12c_silk_side", 30, false, CameraType.FIRST_PERSON, List.of("#view 1 - 1 4 28 0 15")),
            new Scene("13_halls_ruin", 110, false, CameraType.FIRST_PERSON, List.of("#view 2 START -16 D+16 -16 -45 25")),
            new Scene("13b_halls_well", 30, false, CameraType.FIRST_PERSON, List.of("#view 2 START 8.5 D+4 8.5 -90 65")),
            new Scene("13c_halls_bedroom", 30, false, CameraType.FIRST_PERSON, List.of("#view 2 BEDROOM 2 7 15 -145 25")),
            new Scene("13d_halls_statues", 30, false, CameraType.FIRST_PERSON, List.of("#view 2 STATUES 8 5 8 -45 10")),
            new Scene("13e_halls_table", 30, false, CameraType.FIRST_PERSON, List.of("#view 2 TABLE 1.5 8 1.5 -45 20")),
            new Scene("13f_halls_arena", 50, false, CameraType.FIRST_PERSON, List.of("#boss 2", "#view 2 ARENA 6 6 25 -90 5")),
            new Scene("14_castle_load", 110, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 3 - 78 34 50 122 0")),
            new Scene("14a_castle", 100, false, CameraType.FIRST_PERSON, List.of("#view 3 - 66 44 42 122 2")),
            new Scene("14b_castle_gate", 30, false, CameraType.FIRST_PERSON, List.of("#view 3 - 50 8 3 92 -18")),
            new Scene("14c_castle_yard", 30, false, CameraType.FIRST_PERSON, List.of("#view 3 - 24 6 -20 60 -15")),
            new Scene("14d_castle_stairs", 30, false, CameraType.FIRST_PERSON, List.of("#view 3 - 8 4 4 125 -35")),
            new Scene("14e_castle_library", 30, false, CameraType.FIRST_PERSON, List.of("#view 3 - -9 22 20 0 15")),
            new Scene("14f_castle_top", 50, false, CameraType.FIRST_PERSON, List.of("#boss 3", "#view 3 - 15 71 10 122 5")),
            new Scene("30_frostpine", 130, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#biome frostpine_hollow 14 40 2")),
            new Scene("30b_frostpine_back", 30, false, CameraType.FIRST_PERSON, List.of("#biome frostpine_hollow 6 220 -8")),
            new Scene("31_glacier", 110, false, CameraType.FIRST_PERSON, List.of("#biome glacier_fields 16 40 5")),
            new Scene("32_soul", 110, false, CameraType.FIRST_PERSON, List.of("#biome soul_barrens 14 40 5")),
            new Scene("33_crystal", 110, false, CameraType.FIRST_PERSON, List.of("#biome crystal_gardens 14 40 2")),
            // leaving the game while chunks are still being made can hang it: the same jumps in the plain Nether, and with a pause at the end
            new Scene("33z_pause", 200, false, CameraType.FIRST_PERSON, List.of()),
            new Scene("50a_nether", 130, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "#nether -71 -71")),
            new Scene("50b_nether", 110, false, CameraType.FIRST_PERSON, List.of("#nether -327 -295")),
            new Scene("50c_nether", 110, false, CameraType.FIRST_PERSON, List.of("#nether 56 -775")),
            new Scene("50d_nether", 110, false, CameraType.FIRST_PERSON, List.of("#nether 216 -359")),
            new Scene("50e_nether", 25, false, CameraType.FIRST_PERSON, List.of("#nether 900 640")),
            new Scene("34_frozen_mobs", 40, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 0.5 -59 0.5 0 -8", "time set noon", OVER + "summon veilrealms:rimebound 3.5 -60 5.5 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon veilrealms:frost_wraith 1.2 -60 5.5 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon veilrealms:frost_giant -3.5 -60 7.5 {NoAI:1b,Rotation:[180f,0f]}")),
            new Scene("40_keep_load", 130, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 9 - 74 34 30 114 14")),
            new Scene("40a_keep", 60, false, CameraType.FIRST_PERSON, List.of("#view 9 - 68 28 28 114 14")),
            new Scene("40b_keep_gate", 30, false, CameraType.FIRST_PERSON, List.of("#view 9 - 56 7 2 92 -8")),
            new Scene("40c_keep_arena", 40, false, CameraType.FIRST_PERSON, List.of("#view 9 - -21 8 6 -75 18")),
            new Scene("40d_keep_forge", 30, false, CameraType.FIRST_PERSON, List.of("#view 9 - 9 5 35 90 12")),
            new Scene("40e_keep_hoard", 30, false, CameraType.FIRST_PERSON, List.of("#view 9 - 9 5 -32 90 12")),
            new Scene("43_exile_load", 130, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 9 exile -56 26 34 -121 24")),
            new Scene("43a_exile", 30, false, CameraType.FIRST_PERSON, List.of("#view 9 exile -56 26 34 -121 24")),
            new Scene("43b_exile_balcony", 30, false, CameraType.FIRST_PERSON, List.of("#view 9 exile 50 1 0 90 0")),
            new Scene("43c_exile_boss", 50, false, CameraType.FIRST_PERSON, List.of("#boss 9", "#view 9 exile 30 6 -10 60 5")),
            new Scene("43d_exile_shaft", 40, false, CameraType.FIRST_PERSON, List.of("#view 9 exile 57 60 -5 -40 50")),
            new Scene("43e_exile_top", 40, false, CameraType.FIRST_PERSON, List.of("#view 9 exile 40 24 -46 41 22")),
            new Scene("60_canopy_load", 130, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 5 - 44 22 16 110 18")),
            new Scene("60a_canopy", 40, false, CameraType.FIRST_PERSON, List.of("#view 5 - 44 22 16 110 18")),
            new Scene("60b_canopy_boss", 50, false, CameraType.FIRST_PERSON, List.of("#boss 5", "#view 5 - 9 3 3 108 0")),
            new Scene("60c_canopy_inside", 30, false, CameraType.FIRST_PERSON, List.of("#view 5 - 20 6 9 114 -8")),
            new Scene("61_sanctum_load", 260, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 6 - 56 26 26 115 14")),
            new Scene("61a_sanctum", 40, false, CameraType.FIRST_PERSON, List.of("#view 6 - 56 26 26 115 14")),
            new Scene("61b_sanctum_hall", 50, false, CameraType.FIRST_PERSON, List.of("#boss 6", "#view 6 - 19 6 7 110 2")),
            new Scene("61c_sanctum_corridor", 30, false, CameraType.FIRST_PERSON, List.of("#view 6 - 2 4 28 70 5")),
            new Scene("62_hollow_load", 130, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 7 - 48 24 18 110 18")),
            new Scene("62a_hollow", 40, false, CameraType.FIRST_PERSON, List.of("#view 7 - 48 24 18 110 18")),
            new Scene("62b_hollow_boss", 50, false, CameraType.FIRST_PERSON, List.of("#boss 7", "#view 7 - 13 4 5 110 0")),
            new Scene("62c_hollow_cave", 30, false, CameraType.FIRST_PERSON, List.of("#view 7 - 0 3 18 0 5")),
            new Scene("63_graves_load", 130, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 8 - 42 20 18 113 20")),
            new Scene("63a_graves", 40, false, CameraType.FIRST_PERSON, List.of("#view 8 - 42 20 18 113 20")),
            new Scene("63b_graves_boss", 50, false, CameraType.FIRST_PERSON, List.of("#boss 8", "#view 8 - 8 3 3 110 0")),
            new Scene("63c_graves_tomb", 30, false, CameraType.FIRST_PERSON, List.of("#view 8 - 0 3 12 0 5")),
            new Scene("64_frost_bosses", 80, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", OVER + "tp @p 0.5 -59 0.5 0 0", OVER + "summon veilrealms:icy_monkey 4.5 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[160f,0f]}",
                    OVER + "summon veilrealms:frozen_sorcerer 1.5 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[180f,0f]}", OVER + "summon veilrealms:yeti -2.5 -60 8.5 {NoAI:1b,OnGround:1b,Rotation:[190f,0f]}")),
            new Scene("64b_vech", 50, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 40.5 -59 0.5 0 0", OVER + "summon veilrealms:vech 42.5 -60 5 {NoAI:1b,OnGround:1b,Rotation:[180f,0f]}", OVER + "summon veilrealms:vech 39 -60 5 {NoAI:1b,OnGround:1b,Rotation:[180f,0f],Second:1b}")),
            new Scene("64c_barrier_ghost", 50, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 80.5 -59 0.5 0 0", OVER + "summon veilrealms:frozen_sorcerer 82 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[180f,0f],Walls:5,BarrierTicks:9999}", OVER + "summon veilrealms:frost_ghost 78.5 -60 4.5 {NoAI:1b,OnGround:1b,Rotation:[180f,0f]}")),
            new Scene("64d_items", 40, true, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 120.5 -60 0.5 0 5", "gamemode survival @p", "clear @p", "item replace entity @p weapon.mainhand with veilrealms:icy_scythe", "item replace entity @p hotbar.1 with veilrealms:banana 7", "item replace entity @p hotbar.2 with veilrealms:banana_idol", "item replace entity @p hotbar.3 with veilrealms:rime_altar",
                    "item replace entity @p hotbar.4 with veilrealms:yeti_cairn", "item replace entity @p hotbar.5 with veilrealms:bloodfrost_altar", "item replace entity @p hotbar.6 with veilrealms:icy_monkey_spawn_egg", "item replace entity @p hotbar.7 with veilrealms:yeti_spawn_egg", "item replace entity @p hotbar.8 with veilrealms:vech_spawn_egg",
                    "effect give @p veilrealms:frostbite 30", "effect give @p veilrealms:frozen 30", "effect give @p veilrealms:rime_grip 30", "effect give @p veilrealms:dizzy 30", OVER + "setblock 119 -60 4 veilrealms:banana_idol", OVER + "setblock 120 -60 4 veilrealms:rime_altar", OVER + "setblock 121 -60 4 veilrealms:yeti_cairn", OVER + "setblock 122 -60 4 veilrealms:bloodfrost_altar")),
            new Scene("70_meadows", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#biome sunlit_meadows 22 90 14 sky")),
            new Scene("70b_meadows_back", 40, false, CameraType.FIRST_PERSON, List.of("#biome sunlit_meadows 6 250 0 sky")),
            new Scene("71_groves", 130, false, CameraType.FIRST_PERSON, List.of("#biome golden_groves 24 200 32 sky")),
            new Scene("72_cloudfields", 130, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#biome cloudfields 14 60 12 sky")),
            new Scene("73_stormreach", 130, false, CameraType.FIRST_PERSON, List.of("#biome stormreach 14 60 10 sky")),
            new Scene("74_rift_load", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 14 - 46 34 -44 48 18")),
            new Scene("74a_rift", 40, false, CameraType.FIRST_PERSON, List.of("#view 14 - 46 34 -44 48 18")),
            new Scene("74b_rift_boss", 50, false, CameraType.FIRST_PERSON, List.of("#boss 14", "#view 14 - 22 4 6 105 -12")),
            new Scene("74c_rift_bridge", 60, false, CameraType.FIRST_PERSON, List.of("#view 14 - 58 6 0 90 -6")),
            new Scene("74d_rift_hall", 60, false, CameraType.FIRST_PERSON, List.of("#view 14 - 44 14 32 -125 14")),
            new Scene("75_shrine", 140, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view wind_shrine - 15 10 14 135 18")),
            new Scene("76_ship", 140, false, CameraType.FIRST_PERSON, List.of("#view storm_ship - 26 26 24 133 6")),
            new Scene("76b_ship_deck", 40, false, CameraType.FIRST_PERSON, List.of("#view storm_ship - 11 21 2 95 12")),
            new Scene("77_sky_mobs", 50, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", OVER + "tp @p 0.5 -59 0.5 0 -4", OVER + "summon veilrealms:zephyr 3 -58.4 5 {NoAI:1b,Rotation:[160f,0f]}", OVER + "summon veilrealms:stormhawk 0.5 -57.6 5 {NoAI:1b,Rotation:[215f,0f]}", OVER + "summon veilrealms:temple_sentinel -2.5 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[190f,0f]}")),
            new Scene("90_king_load", 110, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 4 ARENA 6 4 30 -90 0")),
            new Scene("90a_king_hall", 50, false, CameraType.FIRST_PERSON, List.of("#boss 4", "#view 4 ARENA 5 5 30 -90 -4")),
            new Scene("90b_king_above", 40, false, CameraType.FIRST_PERSON, List.of("#view 4 ARENA 18 15 18 -45 45")),
            new Scene("90c_king_seat", 40, false, CameraType.FIRST_PERSON, List.of("#view 4 ARENA 40 4 26 -70 -6")),
            new Scene("91_rift_load", 200, false, CameraType.FIRST_PERSON, List.of("#view 14 - 84 50 -60 54 22")),
            new Scene("91a_rift_far", 60, false, CameraType.FIRST_PERSON, List.of("#view 14 - 84 50 -60 54 22")),
            new Scene("91b_rift_inside", 60, false, CameraType.FIRST_PERSON, List.of("#boss 14", "#view 14 - 56 5 12 100 -8")),
            new Scene("91c_rift_floor", 40, false, CameraType.FIRST_PERSON, List.of("#view 14 - -30 27 30 -135 35")),
            new Scene("92_halls_load", 120, false, CameraType.FIRST_PERSON, List.of("#view 2 ARENA 6 6 25 -90 5")),
            new Scene("92a_halls_arena", 40, false, CameraType.FIRST_PERSON, List.of("#boss 2", "#view 2 ARENA 6 8 25 -90 6")),
            new Scene("93_castle_load", 150, false, CameraType.FIRST_PERSON, List.of("#view 3 - 78 50 50 122 0")),
            new Scene("93a_castle", 50, false, CameraType.FIRST_PERSON, List.of("#view 3 - 72 56 46 122 2")),
            new Scene("93b_castle_top", 50, false, CameraType.FIRST_PERSON, List.of("#boss 3", "#view 3 - 15 71 10 122 5")),
            new Scene("77b_sky_blocks", 50, true, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 40.5 -59 0.5 0 12", OVER + "setblock 37 -60 4 veilrealms:sky_grass", OVER + "setblock 38 -60 4 veilrealms:galestone_stormite_ore", OVER + "setblock 39 -60 4 veilrealms:chiseled_galestone", OVER + "setblock 40 -60 4 veilrealms:gale_vent", OVER + "setblock 41 -60 4 veilrealms:rift_altar", OVER + "setblock 42 -60 4 veilrealms:gale_lamp", OVER + "setblock 43 -60 4 veilrealms:stormglass", OVER + "setblock 44 -60 4 veilrealms:cloud", OVER + "setblock 37 -59 4 veilrealms:sunpetal",
                    "clear @p", "item replace entity @p weapon.mainhand with veilrealms:skysail", "item replace entity @p hotbar.1 with veilrealms:sky_key", "item replace entity @p hotbar.2 with veilrealms:rift_core", "item replace entity @p hotbar.3 with veilrealms:galewood_sapling", "item replace entity @p hotbar.4 with veilrealms:wind_reed", "item replace entity @p hotbar.5 with veilrealms:zephyr_spawn_egg", "item replace entity @p hotbar.6 with veilrealms:stormhawk_spawn_egg", "item replace entity @p hotbar.7 with veilrealms:temple_sentinel_spawn_egg", "item replace entity @p hotbar.8 with veilrealms:galewood_leaves")),
            new Scene("80_coven_load", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 10 - 64 38 30 115 20")),
            new Scene("80a_coven", 40, false, CameraType.FIRST_PERSON, List.of("#view 10 - 64 38 30 115 20")),
            new Scene("80b_coven_boss", 50, false, CameraType.FIRST_PERSON, List.of("#boss 10", "#view 10 - 15 3 5 108 -14")),
            new Scene("81_crater_load", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 11 - 68 40 30 114 22")),
            new Scene("81a_crater", 40, false, CameraType.FIRST_PERSON, List.of("#view 11 - 68 40 30 114 22")),
            new Scene("81b_crater_boss", 50, false, CameraType.FIRST_PERSON, List.of("#boss 11", "#view 11 - 22 5 6 106 -8")),
            new Scene("82_roost_load", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 12 - 74 46 36 116 22")),
            new Scene("82a_roost", 40, false, CameraType.FIRST_PERSON, List.of("#view 12 - 74 46 36 116 22")),
            new Scene("82b_roost_boss", 60, false, CameraType.FIRST_PERSON, List.of("#boss 12", "#view 12 - 24 5 6 104 -14")),
            new Scene("83_cathedral_load", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 13 - 90 56 50 119 24")),
            new Scene("83a_cathedral", 40, false, CameraType.FIRST_PERSON, List.of("#view 13 - 90 56 50 119 24")),
            new Scene("83b_cathedral_boss", 50, false, CameraType.FIRST_PERSON, List.of("#boss 13", "#view 13 - 24 5 4 100 -10")),
            new Scene("83c_sanctum_above", 40, false, CameraType.FIRST_PERSON, List.of("#view 13 - 33 34 28 130 38")),
            new Scene("83d_sanctum_shrine", 40, false, CameraType.FIRST_PERSON, List.of("#view 13 - 6 5 8 -26 2")),
            new Scene("90_glowcaps", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#biome glowcap_forest 3 40 -8 fungal")),
            new Scene("90b_glowcaps_above", 90, false, CameraType.FIRST_PERSON, List.of("#biome glowcap_forest 46 130 24 fungal")),
            new Scene("91_rosecaps", 130, false, CameraType.FIRST_PERSON, List.of("#biome rosecap_groves 4 60 -6 fungal")),
            new Scene("92_marsh", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#biome spore_marsh 8 200 6 fungal")),
            new Scene("93_barrens", 420, false, CameraType.FIRST_PERSON, List.of("#biome blighted_barrens 8 90 2 fungal")),
            new Scene("94_court_load", 260, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 19 - 62 44 14 103 32")),
            new Scene("94a_court", 60, false, CameraType.FIRST_PERSON, List.of("#view 19 - 62 44 14 103 32")),
            new Scene("94b_court_far", 80, false, CameraType.FIRST_PERSON, List.of("#view 19 - 118 74 50 113 25")),
            new Scene("94c_court_gate", 50, false, CameraType.FIRST_PERSON, List.of("#view 19 - 88 8 7 97 -8")),
            new Scene("95_cathedral", 50, false, CameraType.FIRST_PERSON, List.of("#view 19 - 4 7 11 102 -12")),
            new Scene("95a_court_boss", 50, false, CameraType.FIRST_PERSON, List.of("#boss 19", "#view 19 - 17 5 6 109 6")),
            new Scene("95b_nave", 50, false, CameraType.FIRST_PERSON, List.of("#view 19 - -53 11 3 98 2")),
            new Scene("95c_garden", 50, false, CameraType.FIRST_PERSON, List.of("#view 19 - 20 14 72 160 14")),
            new Scene("99_theatre_load", 260, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 15 - 76 44 34 114 26")),
            new Scene("99a_theatre", 60, false, CameraType.FIRST_PERSON, List.of("#view 15 - 76 44 34 114 26")),
            new Scene("99b_theatre_boss", 60, false, CameraType.FIRST_PERSON, List.of("#boss 15", "#view 15 - 33 5 4 97 -22")),
            new Scene("99c_theatre_gate", 50, false, CameraType.FIRST_PERSON, List.of("#view 15 - 64 5 3 93 -10")),
            new Scene("99d_theatre_seats", 50, false, CameraType.FIRST_PERSON, List.of("#view 15 - -6 3 9 -40 -62")), new Scene("99m_theatre_floor", 50, false, CameraType.FIRST_PERSON, List.of("#view 15 - 24 22 18 127 42")),
            new Scene("99e_mire_load", 260, false, CameraType.FIRST_PERSON, List.of("#view 16 - 76 40 34 114 24")),
            new Scene("99f_mire", 60, false, CameraType.FIRST_PERSON, List.of("#view 16 - 76 40 34 114 24")),
            new Scene("99g_mire_boss", 60, false, CameraType.FIRST_PERSON, List.of("#boss 16", "#view 16 - 13 4 5 111 2")),
            new Scene("99h_mire_gate", 50, false, CameraType.FIRST_PERSON, List.of("#view 16 - 66 6 3 93 -6")),
            new Scene("99i_mire_inside", 50, false, CameraType.FIRST_PERSON, List.of("#view 16 - 30 7 10 105 2")),
            new Scene("99j_models", 60, false, CameraType.FIRST_PERSON, List.of("time set noon", OVER + "tp @p 240.5 -59 0.5 0 0", OVER + "summon veilrealms:magician 242.5 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[170f,0f]}", OVER + "summon veilrealms:phantom_ghost 238.5 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[190f,0f]}", OVER + "summon veilrealms:phantom_matrix 240.5 -60 9 {NoAI:1b,Rotation:[180f,0f]}")),
            new Scene("99k_shark", 60, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 280.5 -58 0.5 0 0", OVER + "summon veilrealms:shadow_shark 280.5 -58.5 9 {NoAI:1b,Rotation:[120f,0f]}")),
            new Scene("99l_items", 50, true, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 320.5 -60 0.5 0 12", "gamemode survival @p", "clear @p", "item replace entity @p hotbar.1 with veilrealms:magic_hat", "item replace entity @p hotbar.2 with veilrealms:sunken_idol", "item replace entity @p hotbar.3 with veilrealms:magician_spawn_egg", "item replace entity @p hotbar.4 with veilrealms:shadow_shark_spawn_egg", "effect give @p veilrealms:spellbound 30", "effect give @p veilrealms:predator_mark 30", OVER + "setblock 320 -60 4 veilrealms:magic_hat", OVER + "setblock 322 -60 4 veilrealms:sunken_idol")),
            new Scene("T8a0_wait", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", "#view herbalist_hut - 16 9 11 120 22")),
            new Scene("T8a1_herbalist_hut", 30, false, CameraType.FIRST_PERSON, List.of("#view herbalist_hut - 16 9 11 120 22")),
            new Scene("T8a2_person", 30, true, CameraType.FIRST_PERSON, List.of("#view herbalist_hut - 7 1.1 1.6 114 2", "#quiet")),
            new Scene("T8a3_siege", 100, true, CameraType.FIRST_PERSON, List.of("#view herbalist_hut - 12 5 7 122 20", "#siege")),
            new Scene("T8b0_wait", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", "#view miner_dugout - 16 9 11 120 22")),
            new Scene("T8b1_miner_dugout", 30, false, CameraType.FIRST_PERSON, List.of("#view miner_dugout - 16 9 11 120 22")),
            new Scene("T8b2_person", 30, true, CameraType.FIRST_PERSON, List.of("#view miner_dugout - 7 1.1 1.6 114 2", "#quiet")),
            new Scene("T8b3_siege", 100, true, CameraType.FIRST_PERSON, List.of("#view miner_dugout - 12 5 7 122 20", "#siege")),
            new Scene("T8c0_wait", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", "#view stargazer_dome - 16 9 11 120 22")),
            new Scene("T8c1_stargazer_dome", 30, false, CameraType.FIRST_PERSON, List.of("#view stargazer_dome - 16 9 11 120 22")),
            new Scene("T8c2_person", 30, true, CameraType.FIRST_PERSON, List.of("#view stargazer_dome - 7 1.1 1.6 114 2", "#quiet")),
            new Scene("T8c3_siege", 100, true, CameraType.FIRST_PERSON, List.of("#view stargazer_dome - 12 5 7 122 20", "#siege")),
            new Scene("T8d0_wait", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", "#view pilgrim_rest - 16 9 11 120 22")),
            new Scene("T8d1_pilgrim_rest", 30, false, CameraType.FIRST_PERSON, List.of("#view pilgrim_rest - 16 9 11 120 22")),
            new Scene("T8d2_person", 30, true, CameraType.FIRST_PERSON, List.of("#view pilgrim_rest - 7 1.1 1.6 114 2", "#quiet")),
            new Scene("T8d3_siege", 100, true, CameraType.FIRST_PERSON, List.of("#view pilgrim_rest - 12 5 7 122 20", "#siege")),
            new Scene("T8e0_wait", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", "#view explorer_igloo - 16 9 11 120 22")),
            new Scene("T8e1_explorer_igloo", 30, false, CameraType.FIRST_PERSON, List.of("#view explorer_igloo - 16 9 11 120 22")),
            new Scene("T8e2_person", 30, true, CameraType.FIRST_PERSON, List.of("#view explorer_igloo - 7 1.1 1.6 114 2", "#quiet")),
            new Scene("T8e3_siege", 100, true, CameraType.FIRST_PERSON, List.of("#view explorer_igloo - 12 5 7 122 20", "#siege")),
            new Scene("T8f0_wait", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", "#view wrecked_airship - 16 9 11 120 22")),
            new Scene("T8f1_wrecked_airship", 30, false, CameraType.FIRST_PERSON, List.of("#view wrecked_airship - 16 9 11 120 22")),
            new Scene("T8f2_person", 30, true, CameraType.FIRST_PERSON, List.of("#view wrecked_airship - 7 1.1 1.6 114 2", "#quiet")),
            new Scene("T8f3_siege", 100, true, CameraType.FIRST_PERSON, List.of("#view wrecked_airship - 12 5 7 122 20", "#siege")),
            new Scene("T8g0_wait", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", "#view forager_tents - 16 9 11 120 22")),
            new Scene("T8g1_forager_tents", 30, false, CameraType.FIRST_PERSON, List.of("#view forager_tents - 16 9 11 120 22")),
            new Scene("T8g2_person", 30, true, CameraType.FIRST_PERSON, List.of("#view forager_tents - 7 1.1 1.6 114 2", "#quiet")),
            new Scene("T8g3_siege", 100, true, CameraType.FIRST_PERSON, List.of("#view forager_tents - 12 5 7 122 20", "#siege")),
            new Scene("T7_wait", 60, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", OVER + "tp @p 0.5 -59 0.5 0 0")),
            new Scene("T7a_elder_grove", 160, false, CameraType.FIRST_PERSON, List.of("#trial elder_grove", "#view elder_grove - 30 15 14 115 24")),
            new Scene("T7b_elderthorn", 40, false, CameraType.FIRST_PERSON, List.of("#view elder_grove - 12 3 0 92 -4")),
            new Scene("T7c_cinder_pit", 180, false, CameraType.FIRST_PERSON, List.of("#trial cinder_pit", "#view cinder_pit - 20 9 9 114 22")),
            new Scene("T7d_cinderhorn", 40, false, CameraType.FIRST_PERSON, List.of("#view cinder_pit - 13 3 3 108 -2")),
            new Scene("T7e_starless_ring", 180, false, CameraType.FIRST_PERSON, List.of("#trial starless_ring", "#view starless_ring - 28 15 14 115 24")),
            new Scene("T7f_starless", 40, false, CameraType.FIRST_PERSON, List.of("#view starless_ring - 12 3 3 108 -4")),
            new Scene("T7g_lantern_court", 160, false, CameraType.FIRST_PERSON, List.of("#trial lantern_court", "#view lantern_court - 28 13 14 115 22")),
            new Scene("T7h_lantern_keeper", 40, false, CameraType.FIRST_PERSON, List.of("#view lantern_court - 12 3 3 108 -4")),
            new Scene("T7i_rimeclaw_basin", 160, false, CameraType.FIRST_PERSON, List.of("#trial rimeclaw_basin", "#view rimeclaw_basin - 24 11 11 114 22")),
            new Scene("T7j_rimeclaw", 40, false, CameraType.FIRST_PERSON, List.of("#view rimeclaw_basin - 13 3 3 108 0")),
            new Scene("T7k_skylash_nest", 160, false, CameraType.FIRST_PERSON, List.of("#trial skylash_nest", "#view skylash_nest - 30 16 14 115 24")),
            new Scene("T7l_skylash", 40, false, CameraType.FIRST_PERSON, List.of("#view skylash_nest - 13 3 3 108 0")),
            new Scene("T7m_sporemother_hollow", 160, false, CameraType.FIRST_PERSON, List.of("#trial sporemother_hollow", "#view sporemother_hollow - 32 14 15 115 14")),
            new Scene("T7n_sporemother", 40, false, CameraType.FIRST_PERSON, List.of("#view sporemother_hollow - 12 3 3 108 -4")),
            new Scene("T5a_bars", 50, true, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", OVER + "tp @p 2000.5 -59 0.5 0 -4", OVER + "summon veilrealms:hollow_king 1997.5 -60 8.5 {Health:300f}", OVER + "summon veilrealms:skylash 2003.5 -60 9.5 {Health:200f}", "#quiet")),
            new Scene("T5b_bars", 50, true, CameraType.FIRST_PERSON, List.of("kill @e[type=!player]", OVER + "tp @p 2100.5 -59 0.5 0 -4", OVER + "summon veilrealms:frozen_sorcerer 2097.5 -60 8.5", OVER + "summon veilrealms:sporemother 2104.5 -60 9.5 {Health:100f}", "bossbar add minecraft:other \"Not ours\"", "bossbar set minecraft:other players @a", "#quiet")),
            new Scene("T6a_mastery_hud", 20, true, CameraType.FIRST_PERSON, List.of("gamemode survival @p", "clear @p", "#learn", "#beat 10", "#ranks", "time set noon", OVER + "tp @p 0.5 -59 0.5 0 0", "item replace entity @p weapon.mainhand with veilrealms:stormite_staff", "give @p veilrealms:cinder_core 2", "give @p veilrealms:keepers_flame 1", "give @p veilrealms:moonsilver_ingot 12", "give @p veilrealms:living_spore 1", "kill @e[type=!player]", "bossbar remove minecraft:other")),
            new Scene("T6_quiet", 20, true, CameraType.FIRST_PERSON, List.of("advancement revoke @p everything", "#quiet")),
            new Scene("T6b_spellbook", 12, true, CameraType.FIRST_PERSON, List.of("#key K", "#quiet")),
            new Scene("T6c_mastery", 12, true, CameraType.FIRST_PERSON, List.of("#kept", "#button Mastery", "#quiet")),
            new Scene("T6c2_grandmaster", 8, true, CameraType.FIRST_PERSON, List.of("#click 60 74")),
            new Scene("T6c3_supreme", 8, true, CameraType.FIRST_PERSON, List.of("#click 60 95")),
            new Scene("T6d_quests", 30, true, CameraType.FIRST_PERSON, List.of("#someQuests", "give @p minecraft:slime_ball 8", "give @p minecraft:bread 5", "#button Quests", "#click 60 38", "#click 180 70", "#quiet")),
            new Scene("T6d_q1_gather", 8, true, CameraType.FIRST_PERSON, List.of("#click 180 104", "#quiet")),
            new Scene("T6d_q2_slay", 8, true, CameraType.FIRST_PERSON, List.of("#click 180 138", "#quiet")),
            new Scene("T6d_q3_bring", 8, true, CameraType.FIRST_PERSON, List.of("#click 180 172", "#quiet")),
            new Scene("T6d_q4_favour", 8, true, CameraType.FIRST_PERSON, List.of("#click 180 189", "#quiet")),
            new Scene("T6d_q5_legend", 8, true, CameraType.FIRST_PERSON, List.of("#click 60 156", "#click 180 206", "#quiet")),
            new Scene("T6d_q6_rescue", 8, true, CameraType.FIRST_PERSON, List.of("#click 180 155", "#quiet")),
            new Scene("T6d_q7_win", 8, true, CameraType.FIRST_PERSON, List.of("#click 180 70", "#quiet")),
            new Scene("T6d_q8_handed_in", 12, true, CameraType.FIRST_PERSON, List.of("#click 60 38", "#click 180 104", "#button Hand in")),
            new Scene("T6d2_accessories", 14, true, CameraType.FIRST_PERSON, List.of("#close", "#key J", "#quiet")),
            new Scene("T6d3_book", 24, true, CameraType.FIRST_PERSON, List.of("#close", "#key H", "#quiet")),
            new Scene("T6e_essences", 20, true, CameraType.FIRST_PERSON, List.of("#close", "clear @p", "item replace entity @p hotbar.0 with veilrealms:thornheart", "item replace entity @p hotbar.1 with veilrealms:cinder_core", "item replace entity @p hotbar.2 with veilrealms:starless_eye", "item replace entity @p hotbar.3 with veilrealms:keepers_flame", "item replace entity @p hotbar.4 with veilrealms:rimeclaw_shell", "item replace entity @p hotbar.5 with veilrealms:storm_plume", "item replace entity @p hotbar.6 with veilrealms:living_spore", "item replace entity @p hotbar.7 with veilrealms:trial_stone", "item replace entity @p hotbar.8 with veilrealms:elderthorn_spawn_egg")),
            new Scene("78_sanctum_load", 300, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 17 - 70 52 -40 60 26")),
            new Scene("78a_sanctum", 60, false, CameraType.FIRST_PERSON, List.of("#view 17 - 70 52 -40 60 26")),
            new Scene("78b_sanctum_above", 50, false, CameraType.FIRST_PERSON, List.of("#view 17 - 30 58 0 90 58")),
            new Scene("78c_sanctum_gate", 50, false, CameraType.FIRST_PERSON, List.of("#view 17 - 76 9 2 91 -8")),
            new Scene("78d_sanctum_boss", 70, false, CameraType.FIRST_PERSON, List.of("#boss 17", "#view 17 - 17 4 6 108 -6")),
            new Scene("78e_sanctum_statue", 50, false, CameraType.FIRST_PERSON, List.of("#view 17 - 12 16 0 90 -8")),
            new Scene("78f_sanctum_back", 50, false, CameraType.FIRST_PERSON, List.of("#view 17 - -34 14 -26 -50 10")),
            new Scene("78g_hydra", 60, false, CameraType.FIRST_PERSON, List.of("time set noon", OVER + "tp @p 440.5 -57 0.5 0 2", OVER + "summon veilrealms:hydra 440.5 -60 13.5 {NoAI:1b,OnGround:1b,Rotation:[160f,0f],Heads:[I;1,1,1,1,1,0,0]}")),
            new Scene("78h_hydra_seven", 60, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 480.5 -56 0.5 0 2", OVER + "summon veilrealms:hydra 480.5 -60 15.5 {NoAI:1b,OnGround:1b,Rotation:[215f,0f],Heads:[I;1,2,1,3,1,1,1]}")),
            new Scene("79_citadel_load", 300, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 18 - 74 58 -44 60 20")),
            new Scene("79a_citadel", 60, false, CameraType.FIRST_PERSON, List.of("#view 18 - 74 58 -44 60 20")),
            new Scene("79b_citadel_above", 50, false, CameraType.FIRST_PERSON, List.of("#view 18 - 42 44 0 90 40")),
            new Scene("79c_citadel_gate", 50, false, CameraType.FIRST_PERSON, List.of("#view 18 - 78 9 2 91 -14")),
            new Scene("79d_citadel_boss", 60, false, CameraType.FIRST_PERSON, List.of("#boss 18", "#view 18 - 20 4 3 98 -20")),
            new Scene("79e_citadel_statue", 50, false, CameraType.FIRST_PERSON, List.of("#view 18 - 8 50 24 109 -6")),
            new Scene("79f_citadel_back", 50, false, CameraType.FIRST_PERSON, List.of("#view 18 - -40 30 -10 -75 18")),
            new Scene("79g_knight", 50, false, CameraType.FIRST_PERSON, List.of("time set noon", OVER + "tp @p 400.5 -59 0.5 0 0", OVER + "summon veilrealms:forsaken_knight 402.2 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[165f,0f]}", OVER + "summon veilrealms:forsaken_knight 398.8 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[215f,0f],Furious:1b}", OVER + "summon veilrealms:fallen_knight 400.5 -60 8 {NoAI:1b,OnGround:1b,Rotation:[180f,0f]}")),
            new Scene("89_collapse_load", 200, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view 15 - 17 1 0 90 -8")),
            new Scene("89a_collapse_begins", 215, false, CameraType.FIRST_PERSON, List.of("gamemode survival @p", "effect give @p minecraft:resistance 1000 4 true", "effect give @p minecraft:regeneration 1000 4 true", "execute at @p run summon veilrealms:magician ~-14 ~1 ~ {Health:300f}")),
            new Scene("89b_collapse_tears", 60, false, CameraType.FIRST_PERSON, List.of()),
            new Scene("89c_collapse_end", 70, false, CameraType.FIRST_PERSON, List.of()),
            new Scene("89d_collapse_blow", 48, false, CameraType.FIRST_PERSON, List.of()),
            new Scene("96_maze", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "#view overgrown_maze - 13 15 13 135 42")),
            new Scene("97_house", 150, false, CameraType.FIRST_PERSON, List.of("#view toadstool_house - 19 7 10 118 -2")),
            new Scene("97b_house_loft", 40, false, CameraType.FIRST_PERSON, List.of("#view toadstool_house - -5 10 -3 -65 12")),
            new Scene("98_fungal_mobs", 50, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", OVER + "tp @p 0.5 -59 0.5 0 -2", OVER + "summon veilrealms:myconid 2.8 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[165f,0f]}", OVER + "summon veilrealms:sporeling 0.4 -60 4 {NoAI:1b,OnGround:1b,Rotation:[180f,0f]}", OVER + "summon veilrealms:dusk_beetle -2 -60 4.6 {NoAI:1b,OnGround:1b,Rotation:[215f,0f]}")),
            new Scene("98b_fungal_blocks", 50, true, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 40.5 -59 0.5 0 14", OVER + "setblock 36 -60 4 veilrealms:spore_grass", OVER + "setblock 37 -60 4 veilrealms:sporestone", OVER + "setblock 38 -60 4 veilrealms:chiseled_sporestone", OVER + "setblock 39 -60 4 veilrealms:sporestone_sporite_ore", OVER + "setblock 40 -60 4 veilrealms:plague_altar", OVER + "setblock 41 -60 4 veilrealms:glowcap",
                    OVER + "setblock 42 -60 4 veilrealms:rosecap", OVER + "setblock 43 -60 4 veilrealms:mirecap", OVER + "setblock 44 -60 4 veilrealms:blightcap", OVER + "setblock 39 -59 4 veilrealms:fungal_stem", OVER + "setblock 41 -59 4 veilrealms:cap_gills", OVER + "setblock 43 -59 4 veilrealms:spore_lamp", OVER + "setblock 37 -59 4 veilrealms:sporestone_bricks", OVER + "setblock 36 -59 4 veilrealms:glowshroom", OVER + "setblock 38 -60 2 veilrealms:spore_grass", OVER + "setblock 38 -59 2 veilrealms:bellbloom", OVER + "setblock 42 -60 2 veilrealms:spore_grass", OVER + "setblock 42 -59 2 veilrealms:glowcap_spore",
                    "clear @p", "item replace entity @p weapon.mainhand with veilrealms:fungal_key", "item replace entity @p hotbar.1 with veilrealms:plague_heart", "item replace entity @p hotbar.2 with veilrealms:glowcap_spore", "item replace entity @p hotbar.3 with veilrealms:spore_fern", "item replace entity @p hotbar.4 with veilrealms:sporeling_spawn_egg", "item replace entity @p hotbar.5 with veilrealms:dusk_beetle_spawn_egg", "item replace entity @p hotbar.6 with veilrealms:myconid_spawn_egg", "item replace entity @p hotbar.7 with veilrealms:fungal_planks", "item replace entity @p hotbar.8 with veilrealms:bellbloom")),
            new Scene("84_sky_bosses", 60, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", OVER + "tp @p 0.5 -59 0.5 0 -4", OVER + "summon veilrealms:tornado_witch 2.6 -60 5 {NoAI:1b,OnGround:1b,Rotation:[180f,0f]}", OVER + "summon veilrealms:ghastanious -1.2 -60 5.5 {NoAI:1b,OnGround:1b,Rotation:[180f,0f],Armageddon:1b}", OVER + "summon veilrealms:dark_angel 0.7 -60 7.5 {NoAI:1b,OnGround:1b,Rotation:[180f,0f]}")),
            new Scene("84b_servants", 50, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 40.5 -59 0.5 0 0", OVER + "summon veilrealms:hell_thrall 42 -60 4 {NoAI:1b,OnGround:1b,Rotation:[180f,0f]}", OVER + "summon veilrealms:fallen_one 39.5 -60 4 {NoAI:1b,OnGround:1b,Rotation:[180f,0f]}")),
            new Scene("84c_dragoon", 50, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 80.5 -58 0.5 0 -2", OVER + "summon veilrealms:dragoon 80.5 -60 11 {NoAI:1b,OnGround:1b,Rotation:[150f,0f]}")),
            new Scene("84d_items", 40, true, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 120.5 -60 0.5 0 5", "gamemode survival @p", "clear @p", "item replace entity @p weapon.mainhand with veilrealms:inferno_dagger", "item replace entity @p hotbar.1 with veilrealms:black_feather", "item replace entity @p hotbar.2 with veilrealms:storm_cauldron", "item replace entity @p hotbar.3 with veilrealms:infernal_brazier", "item replace entity @p hotbar.4 with veilrealms:dragon_beacon", "item replace entity @p hotbar.5 with veilrealms:seraph_altar")),
            new Scene("R1_swords", 70, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", OVER + "tp @p 400.5 -59.7 -0.5 0 6", OVER + "summon armor_stand 407.5 -60 5.5 {ShowArms:1b,Rotation:[205f,0f],HandItems:[{count:1,id:'veilrealms:moonfang_sabre'},{}]}", OVER + "summon armor_stand 405.5 -60 5.5 {ShowArms:1b,Rotation:[205f,0f],HandItems:[{count:1,id:'veilrealms:silk_rapier'},{}]}", OVER + "summon armor_stand 403.5 -60 5.5 {ShowArms:1b,Rotation:[205f,0f],HandItems:[{count:1,id:'veilrealms:cragbreaker'},{}]}", OVER + "summon armor_stand 401.5 -60 5.5 {ShowArms:1b,Rotation:[205f,0f],HandItems:[{count:1,id:'veilrealms:avalanche'},{}]}", OVER + "summon armor_stand 399.5 -60 5.5 {ShowArms:1b,Rotation:[205f,0f],HandItems:[{count:1,id:'veilrealms:tempest_edge'},{}]}", OVER + "summon armor_stand 397.5 -60 5.5 {ShowArms:1b,Rotation:[205f,0f],HandItems:[{count:1,id:'veilrealms:nightwing_blade'},{}]}", OVER + "summon armor_stand 395.5 -60 5.5 {ShowArms:1b,Rotation:[205f,0f],HandItems:[{count:1,id:'veilrealms:tidefang'},{}]}", OVER + "summon armor_stand 393.5 -60 5.5 {ShowArms:1b,Rotation:[205f,0f],HandItems:[{count:1,id:'veilrealms:forsaken_greatsword'},{}]}")),
            new Scene("R2_hand", 30, true, CameraType.FIRST_PERSON, List.of("gamemode survival @p", "effect give @p minecraft:resistance 1000 5 true", "clear @p", OVER + "tp @p 440.5 -60 0.5 0 4", "item replace entity @p hotbar.0 with veilrealms:forsaken_greatsword", "item replace entity @p hotbar.1 with veilrealms:tidefang", "item replace entity @p hotbar.2 with veilrealms:nightwing_blade", "item replace entity @p hotbar.3 with veilrealms:tempest_edge", "item replace entity @p hotbar.4 with veilrealms:avalanche", "item replace entity @p hotbar.5 with veilrealms:cragbreaker", "item replace entity @p hotbar.6 with veilrealms:silk_rapier", "item replace entity @p hotbar.7 with veilrealms:moonfang_sabre", "item replace entity @p hotbar.8 with veilrealms:mana_flask 5")),
            new Scene("R2b_third", 20, false, CameraType.THIRD_PERSON_FRONT, List.of()),
            new Scene("R3_items", 30, true, CameraType.FIRST_PERSON, List.of("clear @p", "item replace entity @p hotbar.0 with veilrealms:wild_card", "item replace entity @p hotbar.1 with veilrealms:seers_orb", "item replace entity @p hotbar.2 with veilrealms:moon_hourglass", "item replace entity @p hotbar.3 with veilrealms:storm_fan", "item replace entity @p hotbar.4 with veilrealms:hydra_skull", "item replace entity @p hotbar.5 with veilrealms:mana_flask 5", "gamemode creative @p")),
            new Scene("R4_silk_rapier", 5, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 480.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:silk_rapier", OVER + "summon husk 480.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 482.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 478.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_cragbreaker", 4, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 510.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:cragbreaker", OVER + "summon husk 510.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 512.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 508.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_avalanche", 9, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 540.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:avalanche", OVER + "summon husk 540.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 542.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 538.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_tempest_edge", 17, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 570.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:tempest_edge", OVER + "summon husk 570.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 572.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 568.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_nightwing_blade", 4, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 480.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:nightwing_blade", OVER + "summon husk 480.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 482.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 478.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_tidefang", 5, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 480.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:tidefang", OVER + "summon husk 480.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 482.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 478.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_forsaken_greatsword", 6, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 660.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:forsaken_greatsword", OVER + "summon husk 660.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 662.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 658.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_storm_fan", 12, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 690.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:storm_fan", OVER + "summon husk 690.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 692.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 688.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_wild_card", 9, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 720.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:wild_card", OVER + "summon husk 720.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 722.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 718.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_hydra_skull", 7, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 750.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:hydra_skull", OVER + "summon husk 750.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 752.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 748.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R4_seers_orb", 8, false, CameraType.FIRST_PERSON, List.of(OVER + "kill @e[type=husk]", OVER + "tp @p 780.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:seers_orb", OVER + "summon husk 780.5 -60 7 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 782.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon husk 778.5 -60 8 {NoAI:1b,Rotation:[180f,0f]}", "#relic")),
            new Scene("R5_armor", 60, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", OVER + "tp @p 860.5 -59.7 0.5 0 6", OVER + "summon armor_stand 864.5 -60 4.5 {ShowArms:1b,Rotation:[180f,0f],ArmorItems:[{},{},{},{count:1,id:'veilrealms:pandeas_mask'}]}", OVER + "summon armor_stand 862.5 -60 4.5 {ShowArms:1b,Rotation:[180f,0f],ArmorItems:[{},{},{count:1,id:'veilrealms:dragonfire_chestplate'},{}]}", OVER + "summon armor_stand 860.5 -60 4.5 {ShowArms:1b,Rotation:[180f,0f],ArmorItems:[{},{},{count:1,id:'veilrealms:fallen_wings'},{}]}", OVER + "summon armor_stand 858.5 -60 4.5 {ShowArms:1b,Rotation:[180f,0f],ArmorItems:[{},{count:1,id:'veilrealms:bloodfrost_leggings'},{},{}]}", OVER + "summon armor_stand 856.5 -60 4.5 {ShowArms:1b,Rotation:[180f,0f],ArmorItems:[{count:1,id:'veilrealms:frostleap_boots'},{},{},{}]}")),
            new Scene("R5b_armor_back", 40, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 890.5 -59.7 0.5 0 6", OVER + "summon armor_stand 894.5 -60 4.5 {ShowArms:1b,Rotation:[0f,0f],ArmorItems:[{},{},{},{count:1,id:'veilrealms:pandeas_mask'}]}", OVER + "summon armor_stand 892.5 -60 4.5 {ShowArms:1b,Rotation:[0f,0f],ArmorItems:[{},{},{count:1,id:'veilrealms:dragonfire_chestplate'},{}]}", OVER + "summon armor_stand 890.5 -60 4.5 {ShowArms:1b,Rotation:[0f,0f],ArmorItems:[{},{},{count:1,id:'veilrealms:fallen_wings'},{}]}", OVER + "summon armor_stand 888.5 -60 4.5 {ShowArms:1b,Rotation:[0f,0f],ArmorItems:[{},{count:1,id:'veilrealms:bloodfrost_leggings'},{},{}]}", OVER + "summon armor_stand 886.5 -60 4.5 {ShowArms:1b,Rotation:[0f,0f],ArmorItems:[{count:1,id:'veilrealms:frostleap_boots'},{},{},{}]}")),
            new Scene("R6_flying", 26, false, CameraType.THIRD_PERSON_BACK, List.of("clear @p", "gamemode survival @p", "effect give @p minecraft:resistance 1000 5 true", "item replace entity @p armor.chest with veilrealms:fallen_wings", "item replace entity @p armor.head with veilrealms:pandeas_mask", "item replace entity @p armor.legs with veilrealms:bloodfrost_leggings", "item replace entity @p armor.feet with veilrealms:frostleap_boots", OVER + "tp @p 920.5 -20 0.5 0 10", "#glide")),
            new Scene("R7_page", 20, true, CameraType.FIRST_PERSON, List.of("gamemode creative @p", OVER + "tp @p 950.5 -60 0.5 0 6", "item replace entity @p weapon.mainhand with veilrealms:pocket_rift", "#key H")),
            new Scene("R4_pocket_rift", 30, false, CameraType.FIRST_PERSON, List.of("#close", OVER + "summon husk 950.5 -60 7 {NoAI:0b}", OVER + "summon husk 953.5 -60 8 {NoAI:0b}", OVER + "summon husk 947.5 -60 8 {NoAI:0b}", "#relic")),
            new Scene("69_pause", 160, false, CameraType.FIRST_PERSON, List.of()),
            new Scene("41_tower", 110, false, CameraType.FIRST_PERSON, List.of("#view rime_tower - 22 12 14 122 0")),
            new Scene("42_camp", 110, false, CameraType.FIRST_PERSON, List.of("#view giant_camp - 15 8 10 122 18")),
            new Scene("15_lords", 80, false, CameraType.FIRST_PERSON, List.of("time set noon", OVER + "tp @p 0.5 -59 0.5 0 0", OVER + "summon veilrealms:pandea 3.5 -60 5.5 {NoAI:1b,Rotation:[180f,0f]}",
                    OVER + "summon veilrealms:void -2.5 -60 5.5 {NoAI:1b,Rotation:[180f,0f]}")),
            new Scene("19_dragon", 50, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 120.5 -58 0.5 0 5", OVER + "summon veilrealms:jenivia 120.5 -60 12.5 {NoAI:1b,OnGround:1b,Rotation:[140f,0f]}")),
            new Scene("21_baby_dragons", 50, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 200.5 -58 0.5 0 8", OVER + "summon veilrealms:jenivia 203.5 -60 14.5 {NoAI:1b,OnGround:1b,Rotation:[150f,0f]}", OVER + "summon veilrealms:baby_dragon 198.2 -59 5.5 {NoAI:1b,NoGravity:1b,Rotation:[200f,0f]}", OVER + "summon veilrealms:baby_dragon 200.8 -60 5 {NoAI:1b,OnGround:1b,Rotation:[150f,0f]}")),
            new Scene("20_dragon_flying", 47, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 160.5 -58 0.5 0 -18", OVER + "summon veilrealms:jenivia 160.5 -55 14.5 {NoAI:1b,Rotation:[150f,0f]}")),
            new Scene("16_void_shields", 50, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 40.5 -59 0.5 0 5", OVER + "summon veilrealms:void 38.5 -60 7.5 {NoAI:1b,Rotation:[180f,0f],Shields:5}", OVER + "summon veilrealms:void 43 -60 7.5 {NoAI:1b,Rotation:[180f,0f],Shields:-3}")),
            new Scene("17_clones", 50, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @p 80.5 -59 0.5 0 5", OVER + "summon veilrealms:realm_crystal 82.5 -59.4 5.5", OVER + "summon veilrealms:shadow_clone 78.5 -60 5.5 {NoAI:1b,Rotation:[180f,0f]}", OVER + "summon veilrealms:pandea 80.5 -60 5.5 {NoAI:1b,Rotation:[150f,0f]}")),
            new Scene("18_blindness", 30, true, CameraType.FIRST_PERSON, List.of("effect give @p veilrealms:endless_blindness 30", "effect give @p veilrealms:pandemic 30", "effect give @p veilrealms:shadow_mark 30", "effect give @p veilrealms:shadow_realm 30", "effect give @p veilrealms:hellfire_stun 30")),
            new Scene("10_portal", 60, false, CameraType.FIRST_PERSON, List.of("effect clear @p", "gamemode creative @p", IN + "tp @p 175.5 84 54.5 180 35", IN + "fill 173 82 49 178 82 55 veilrealms:lunar_grass", IN + "fill 175 82 50 176 82 51 veilrealms:moonlit_portal",
                    IN + "setblock 174 83 49 veilrealms:nightbloom", IN + "setblock 177 83 49 veilrealms:silverwood_sapling", IN + "setblock 178 83 51 veilrealms:moon_lamp"))
    );

    /** The same with something in its hand. */
    private static String armed(int x, String set, String head, String chest, String held) {
        return stand(x, set, head, chest).replace("{ShowArms:1b,", "{ShowArms:1b,HandItems:[{count:1,id:'veilrealms:" + held + "'},{}],").replace(" 4.5 {", " 5.5 {");
    }

    private static String stand(int x, String set, String head, String chest) {
        String item = "{count:1,id:'veilrealms:" + set + "_";
        return OVER + "summon armor_stand " + x + ".5 -60 4.5 {ShowArms:1b,Rotation:[180f,0f],ArmorItems:[" + item + "boots'}," + item + "leggings'}," + item + chest + "'}," + item + head + "'}]}";
    }

    /** S: every spell as Novice, Apprentice, Master and Sorcerer Supreme, and the ceremony of a new rank. */
    private static List<Scene> spells() {
        var scenes = new java.util.ArrayList<Scene>();
        var start = new java.util.ArrayList<>(List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set 14500", "clear @p", "item replace entity @p weapon.mainhand with veilrealms:stormite_staff", OVER + "tp @p 3000.5 -60 0.5 0 6"));
        for (int[] at : new int[][] {{2998, 8}, {3001, 9}, {3004, 8}, {2999, 12}, {3003, 12}, {3001, 14}}) start.add(OVER + "summon minecraft:husk " + at[0] + " -60 " + at[1] + " {NoAI:1b,Silent:1b,Invulnerable:0b,attributes:[{id:\"minecraft:generic.max_health\",base:1000}],Health:1000f,Rotation:[180f,0f]}");
        // every scene is on its own, so that they can be split over several games
        String[] when = {"5", "8", "14", "11", "13", "9", "9", "16", "18"};
        for (var spell : com.veilrealms.magic.Spell.values()) for (int rank = 0; rank < 6; rank++) {
            String name = "S" + spell.ordinal() + "_" + spell.getSerializedName() + "_" + rank;
            var before = new java.util.ArrayList<String>(rank == 0 ? start : List.of());
            before.addAll(List.of("effect clear @p", OVER + "tp @p 3000.5 -60 0.5 0 4", "#nofx", "#side 2991 -57 " + (spell == com.veilrealms.magic.Spell.LUNAR_WARD || spell == com.veilrealms.magic.Spell.LIFE_BLOOM ? "0.5 -90 10" : "4.5 -90 8")));
            scenes.add(new Scene(name + "_wait", rank == 0 ? 70 : 14, false, CameraType.FIRST_PERSON, before));
            scenes.add(new Scene(name, Integer.parseInt(when[spell.ordinal()]) + rank, false, CameraType.FIRST_PERSON, List.of("#cast " + spell.getSerializedName() + " " + rank)));
        }
        // M: the whole motion of one cast, six moments of it
        for (var spell : com.veilrealms.magic.Spell.values()) for (int rank = 3; rank < 6; rank++) {
            String name = "M" + spell.ordinal() + "_" + rank;
            var before = new java.util.ArrayList<String>(rank == 3 ? start : List.of());
            before.addAll(List.of("effect clear @p", OVER + "tp @p 3000.5 -60 0.5 0 4", "#nofx", "#side 2989 -57 3.5 -90 6"));
            scenes.add(new Scene(name + "_wait", rank == 3 ? 60 : 12, false, CameraType.FIRST_PERSON, before));
            int[] moments = {3, 4, 5, 6, 7, 9};
            for (int k = 0; k < moments.length; k++) scenes.add(new Scene(name + "_" + k, moments[k], false, CameraType.FIRST_PERSON, k == 0 ? List.of("#cast " + spell.getSerializedName() + " " + rank) : List.of()));
        }
        // X: from the side, by day and through the caster's own eyes
        String[][] looks = {{"side", "time set 14500", "0 1 3 6 7", "1 3 5"}, {"day", "time set 6000", "0 3 4 8", "3 5"}, {"eyes", "time set 6000", "0 1 2 3 4 5 6 7 8", "5"}};
        for (String[] look : looks) for (String number : look[2].split(" ")) for (String rank : look[3].split(" ")) {
            var spell = com.veilrealms.magic.Spell.values()[Integer.parseInt(number)];
            String name = "X_" + look[0] + "_" + number + "_" + rank;
            var camera = look[0].equals("day") ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON;
            String eyes = look[0].equals("side") ? "#side 2990.5 -58.5 6 -90 10" : "#eyes";
            var before = new java.util.ArrayList<String>(scenes.stream().anyMatch(s -> s.name().startsWith("X_")) ? List.of() : start);
            before.addAll(List.of(look[1], "effect clear @p", OVER + "tp @p 3000.5 -60 0.5 0 6", eyes));
            scenes.add(new Scene(name + "_wait", before.size() > 6 ? 80 : 36, false, camera, before));
            scenes.add(new Scene(name, number.equals("0") ? 4 : 9, false, camera, List.of("#cast " + spell.getSerializedName() + " " + rank)));
        }
        // Q: the same spell again and again as in a fight, by day: right after the last cast and a second later
        for (String look : List.of("back", "eyes")) for (int number : new int[] {0, 5}) for (int rank : new int[] {1, 3, 5}) {
            var spell = com.veilrealms.magic.Spell.values()[number];
            String name = "Q_" + look + "_" + number + "_" + rank;
            var camera = look.equals("back") ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON;
            boolean first = scenes.stream().noneMatch(s -> s.name().startsWith("Q_" + look));
            var before = new java.util.ArrayList<String>(first ? start : List.of());
            before.addAll(List.of("time set 6000", "effect clear @p", OVER + "tp @p 3000.5 -60 0.5 0 6", "#nofx", "#eyes"));
            scenes.add(new Scene(name + "_wait", first ? 80 : 30, false, camera, before));
            String cast = "#cast " + spell.getSerializedName() + " " + rank;
            for (int i = 1; i < 5; i++) scenes.add(new Scene(name + "_wait" + i, 9, false, camera, List.of(cast)));
            scenes.add(new Scene(name + "_a", 6, false, camera, List.of(cast)));
            scenes.add(new Scene(name + "_b", 16, false, camera, List.of()));
        }
        // L: the descriptions of armour in the inventory, and the stats screen
        var bag = new java.util.ArrayList<String>(List.of("gamemode survival @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set noon", "clear @p", "effect clear @p", OVER + "tp @p 3000.5 -60 0.5 0 6"));
        String[] shown = {"frostite_helmet", "arcane_robe", "sporite_boots", "frostleap_boots", "bloodfrost_leggings", "dragonfire_chestplate", "fallen_wings", "pandeas_mask", "stormite_chestplate[enchantments={levels:{'minecraft:protection':4,'minecraft:thorns':2}}]"};
        for (int i = 0; i < 9; i++) bag.add("item replace entity @p hotbar." + i + " with veilrealms:" + shown[i]);
        bag.addAll(List.of("item replace entity @p armor.head with veilrealms:moonsilver_helmet", "item replace entity @p armor.chest with veilrealms:frostite_chestplate", "item replace entity @p armor.legs with veilrealms:frostite_leggings"));
        scenes.add(new Scene("L_wait", 70, false, CameraType.FIRST_PERSON, bag));
        scenes.add(new Scene("L_open", 6, true, CameraType.FIRST_PERSON, List.of("#key E", "#quiet")));
        for (int i = 0; i < 9; i++) scenes.add(new Scene("L1_" + i, 5, true, CameraType.FIRST_PERSON, List.of("#quiet", "#mouse " + (141 + i * 18) + " 187")));
        scenes.add(new Scene("L2_wait", 12, false, CameraType.FIRST_PERSON, List.of("#close", "clear @p", "item replace entity @p armor.head with veilrealms:arcane_hood", "item replace entity @p armor.chest with veilrealms:arcane_robe", "item replace entity @p armor.legs with veilrealms:arcane_leggings", "item replace entity @p armor.feet with veilrealms:arcane_boots", "item replace entity @p weapon.mainhand with veilrealms:tidefang")));
        scenes.add(new Scene("L2_set", 14, true, CameraType.FIRST_PERSON, List.of("#key U", "#quiet", "#mouse 20 20")));
        scenes.add(new Scene("L2_set_point", 6, true, CameraType.FIRST_PERSON, List.of("#quiet", "#mouse 300 60")));
        scenes.add(new Scene("L3_wait", 12, false, CameraType.FIRST_PERSON, List.of("#close", "item replace entity @p armor.head with veilrealms:pandeas_mask", "item replace entity @p armor.chest with veilrealms:dragonfire_chestplate", "item replace entity @p armor.legs with veilrealms:bloodfrost_leggings", "item replace entity @p armor.feet with veilrealms:frostleap_boots", "item replace entity @p weapon.mainhand with veilrealms:forsaken_greatsword")));
        scenes.add(new Scene("L3_relics", 14, true, CameraType.FIRST_PERSON, List.of("#key U", "#quiet", "#mouse 20 20")));
        scenes.add(new Scene("L3_relics_point", 6, true, CameraType.FIRST_PERSON, List.of("#quiet", "#mouse 160 190")));
        scenes.add(new Scene("L4_book", 14, true, CameraType.FIRST_PERSON, List.of("#close", "#key K", "#quiet")));
        scenes.add(new Scene("S9_rise_wait", 60, false, CameraType.THIRD_PERSON_BACK, List.of("time set 14500", "#nofx", "#eyes", OVER + "tp @p 3000.5 -60 -20.5 0 6")));
        scenes.add(new Scene("S9_rise", 30, false, CameraType.THIRD_PERSON_BACK, List.of("#rise frost_nova 5", "#quiet")));
        return scenes;
    }

    /** 98: every page of the encyclopedia, for a player who has beaten the first seven bosses. */
    private static List<Scene> book() {
        var scenes = new java.util.ArrayList<Scene>();
        scenes.add(new Scene("98_book_wait", 30, true, CameraType.FIRST_PERSON, List.of("#beat 7", "gamemode creative @p", "clear @p", "item replace entity @p weapon.mainhand with veilrealms:boss_encyclopedia")));
        scenes.add(new Scene("98_spellbook", 12, true, CameraType.FIRST_PERSON, List.of("#key K")));
        scenes.add(new Scene("98_page_07", 24, true, CameraType.FIRST_PERSON, List.of("#key H")));
        for (int i = 8; i < 27; i++) scenes.add(new Scene(String.format("98_page_%02d", i % 20), 14, true, CameraType.FIRST_PERSON, List.of("#press 264")));
        scenes.add(new Scene("98_scrolled", 10, true, CameraType.FIRST_PERSON, List.of("#press 267", "#press 267")));
        scenes.add(new Scene("98_clicked", 10, true, CameraType.FIRST_PERSON, List.of("#click 240 20", "#click 390 60")));
        scenes.add(new Scene("98_used", 10, true, CameraType.FIRST_PERSON, List.of("#close", "#use")));
        return scenes;
    }

    private static final String WANTED = System.getProperty("veilrealms.shots", "");
    /** Every fortress: from the road, from above, and from one of its yards. */
    private static List<Scene> forts() {
        List<Scene> scenes = new java.util.ArrayList<>();
        for (int boss : new int[] {5, 6, 7, 8, 10, 11, 12, 13, 15, 16, 17, 18}) {
            String at = "#view " + boss + " fort ", name = "85_fort_" + String.format("%02d", boss);
            scenes.add(new Scene(name + "_load", 170, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", at + "88 14 26 108 14")));
            scenes.add(new Scene(name + "_a", 40, false, CameraType.FIRST_PERSON, List.of(at + "88 14 26 108 14")));
            scenes.add(new Scene(name + "_b", 40, false, CameraType.FIRST_PERSON, List.of(at + "76 56 0 90 48")));
            scenes.add(new Scene(name + "_c", 40, false, CameraType.FIRST_PERSON, List.of(at + "52 4 0 90 0")));
        }
        return scenes;
    }

    /** C: all magic circles, from above, from the eyes of a player, by day, and from far away. */
    private static List<Scene> circles() {
        List<Scene> scenes = new java.util.ArrayList<>();
        scenes.add(new Scene("C_wait", 80, false, CameraType.FIRST_PERSON, List.of("#gallery", "gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set 14500", OVER + "tp @p 3000.5 -60 482.5 0 4", "#side 3000.5 -44 500.4 0 90")));
        String[][] views = {{"above", "3000.5 -44 500.4 0 90"}, {"rank", "3000.5 -55 499 0 50"}, {"supreme", "3008.5 -56 496 0 50"}, {"low", "3000.5 -58.3 487 0 12"}, {"near", "3000.5 -58.9 505.5 0 45"}, {"part", "3040.5 -46 500.4 0 90"}, {"far", "3000.5 -52 455 0 12"}};
        for (String[] v : views) scenes.add(new Scene("C_" + v[0], 16, false, CameraType.FIRST_PERSON, List.of("#side " + v[1])));
        scenes.add(new Scene("C_day_wait", 30, false, CameraType.FIRST_PERSON, List.of("time set 6000", "#side 3000.5 -53 489 0 40")));
        scenes.add(new Scene("C_day", 16, false, CameraType.FIRST_PERSON, List.of()));
        return scenes;
    }

    /** B: every animal and dragon by day, dragons also in the air; the journal; and a real ride with the keys held down. */
    private static List<Scene> beasts() {
        List<Scene> scenes = new java.util.ArrayList<>();
        List<String> start = List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamerule announceAdvancements false", "time set 3000", OVER + "tp @p 3000.5 -60 -12.5 0 4");
        String gone = OVER + "kill @e[type=!player]", away = OVER + "tp @e[type=!player] 3000 -200 0";
        String[][] zoo = {{"overworld", "mossback highland_elk magpie"}, {"nether", "ember_fox magma_snail"}, {"end", "blink_gecko void_ray"}, {"moonlit", "moon_hare lunar_owl"}, {"frozen", "penguin frost_mammoth"}, {"sky", "cloud_sheep"}, {"whale", "sky_whale"}, {"fungal", "glimmerfly bounce_toad"}};
        scenes.add(new Scene("B_wait", 60, false, CameraType.FIRST_PERSON, start));
        for (String[] z : zoo) {
            var c = new java.util.ArrayList<>(List.of(away, gone));
            String[] who = z[1].split(" ");
            boolean big = z[1].contains("whale") || z[1].contains("mammoth");
            for (int i = 0; i < who.length; i++) c.add(OVER + "summon veilrealms:" + who[i] + " " + (3000.5 + (who.length == 1 ? 0 : i * (big ? 4.5 : 2.4) - (who.length - 1) * (big ? 2.4 : 1.2))) + (who[i].matches("magpie|lunar_owl|glimmerfly") ? " -59.2 " : who[i].matches("void_ray|cloud_sheep") ? " -59.4 " : " -60 ") + "0.5 {NoAI:1b,Rotation:[150f,0f]}");
            c.add("#side 3000.5 " + (big ? "-59.6 -7 0 2" : "-60 -4.2 0 6"));
            scenes.add(new Scene("B1_" + z[0], 26, false, CameraType.FIRST_PERSON, c));
        }
        for (var breed : com.veilrealms.entity.wild.DragonBreed.values()) {
            String id = "veilrealms:" + breed.getSerializedName() + "_dragon", tag = "NoAI:1b,Tame:1b,Owner:[I;0,0,0,1]";
            scenes.add(new Scene("B2_" + breed.getSerializedName(), 30, false, CameraType.FIRST_PERSON, List.of(away, gone,
                    OVER + "summon " + id + " 3002.5 -60 1.5 {NoAI:1b,Rotation:[145f,0f]}", OVER + "summon " + id + " 2997.8 -60 -1.5 {" + tag + ",Age:-24000,Rotation:[190f,0f]}", OVER + "summon veilrealms:dragon_egg 2999.4 -60 -2.6 {Breed:" + breed.ordinal() + "}", "#side 3000.5 -59.4 -8 0 4")));
            scenes.add(new Scene("B3_" + breed.getSerializedName(), 34, false, CameraType.FIRST_PERSON, List.of(away, gone,
                    OVER + "summon " + id + " 3000.5 -53 4.5 {" + tag + ",Aloft:1b,NoGravity:1b,Saddled:1b,Rotation:[125f,0f],body_armor_item:{id:'veilrealms:" + new String[] {"iron", "moonsilver", "diamond"}[breed.ordinal() % 3] + "_dragon_armor',count:1}}", "#side 3000.5 -57 -5 0 -18")));
        }
        scenes.add(new Scene("B4_wait", 30, false, CameraType.FIRST_PERSON, List.of(away, gone, "#eyes", "clear @p", "item replace entity @p weapon.mainhand with veilrealms:beast_journal", "#friends")));
        scenes.add(new Scene("B4_page_00", 24, true, CameraType.FIRST_PERSON, List.of("#journal 0 0")));
        for (int i = 1; i < 22; i++) scenes.add(new Scene(String.format("B4_page_%02d", i), 8, true, CameraType.FIRST_PERSON, List.of("#press 264")));
        // a ride: up, forward, breath, down
        scenes.add(new Scene("B5_mount", 50, true, CameraType.THIRD_PERSON_BACK, List.of("#close", "#quiet", OVER + "tp @p 3000.5 -60 40.5 0 5", "#mount ember")));
        scenes.add(new Scene("B5_up", 30, true, CameraType.THIRD_PERSON_BACK, List.of("#hold jump")));
        scenes.add(new Scene("B5_forward", 40, true, CameraType.THIRD_PERSON_BACK, List.of("#hold forward")));
        scenes.add(new Scene("B5_breath", 24, true, CameraType.THIRD_PERSON_BACK, List.of("#hold forward breath")));
        scenes.add(new Scene("B5_fast", 30, true, CameraType.THIRD_PERSON_BACK, List.of("#hold forward fast")));
        scenes.add(new Scene("B5_down", 60, true, CameraType.THIRD_PERSON_BACK, List.of("#hold forward down")));
        scenes.add(new Scene("B5_whale", 60, true, CameraType.THIRD_PERSON_BACK, List.of("#hold", OVER + "tp @p 3000.5 -60 90.5 0 5", "#mount sky_whale")));
        scenes.add(new Scene("B5_whale_up", 50, true, CameraType.THIRD_PERSON_BACK, List.of("#hold jump forward")));
        scenes.add(new Scene("B5_elk", 40, true, CameraType.THIRD_PERSON_BACK, List.of("#hold", OVER + "tp @p 3000.5 -60 130.5 0 5", "#mount highland_elk")));
        scenes.add(new Scene("B5_elk_run", 16, true, CameraType.THIRD_PERSON_BACK, List.of("#hold forward jump")));
        scenes.add(new Scene("B5_elk_leap", 6, true, CameraType.THIRD_PERSON_BACK, List.of("#hold forward")));
        scenes.add(new Scene("B5_end", 10, true, CameraType.THIRD_PERSON_BACK, List.of("#hold")));
        return scenes;
    }

    /** N: the seven nests, built on open ground, with their mothers. */
    private static List<Scene> nests() {
        List<Scene> scenes = new java.util.ArrayList<>();
        int i = 0;
        for (var breed : com.veilrealms.entity.wild.DragonBreed.values()) {
            int x = 3000 + i++ * 60;
            var first = new java.util.ArrayList<>(List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set 3000", OVER + "tp @p " + x + ".5 -42 614.5 180 25", "#eyes"));
            scenes.add(new Scene("N_" + breed.getSerializedName() + "_land", 60, false, CameraType.FIRST_PERSON, first));
            scenes.add(new Scene("N_" + breed.getSerializedName() + "_wait", 40, false, CameraType.FIRST_PERSON, List.of(OVER + "fill " + (x - 16) + " -56 582 " + (x + 16) + " -51 616 minecraft:grass_block")));
            scenes.add(new Scene("N_" + breed.getSerializedName() + "_built", 24, false, CameraType.FIRST_PERSON, List.of(OVER + "place feature veilrealms:nest_" + breed.getSerializedName() + " " + x + " -50 600")));
            scenes.add(new Scene("N_" + breed.getSerializedName(), 8, false, CameraType.FIRST_PERSON, List.of("#side " + (x + 9.5) + " -42.5 612.5 142 22")));
        }
        return scenes;
    }

    /** Every bush in its three ages, on the ground of its world. */
    private static List<Scene> bushes() {
        var build = new java.util.ArrayList<>(List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set 3000", OVER + "tp @p 3400.5 -58 604.5 180 18", "#eyes"));
        List<Scene> scenes = new java.util.ArrayList<>();
        scenes.add(new Scene("F_wait", 60, false, CameraType.FIRST_PERSON, build));
        var plant = new java.util.ArrayList<String>();
        String[] ground = {"minecraft:grass_block", "minecraft:netherrack", "minecraft:end_stone", "veilrealms:lunar_grass", "veilrealms:frostmoss", "veilrealms:sky_grass", "veilrealms:spore_grass"};
        for (var breed : com.veilrealms.entity.wild.DragonBreed.values()) {
            int x = 3392 + breed.ordinal() * 3 - 1;
            plant.add(OVER + "fill " + x + " -61 592 " + (x + 2) + " -61 600 " + ground[breed.ordinal()]);
            for (int age = 0; age < 3; age++) plant.add(OVER + "setblock " + (x + 1) + " -60 " + (599 - age * 2) + " veilrealms:" + breed.fruit + "_bush[age=" + age + "]");
            plant.add(OVER + "setblock " + (x + 2) + " -60 595 veilrealms:" + breed.fruit + "_bush[age=2]");
        }
        scenes.add(new Scene("F_planted", 20, false, CameraType.FIRST_PERSON, plant));
        scenes.add(new Scene("F_left", 10, false, CameraType.FIRST_PERSON, List.of("#side 3395.5 -57.2 603.5 180 24")));
        scenes.add(new Scene("F_right", 10, false, CameraType.FIRST_PERSON, List.of("#side 3406.5 -57.2 603.5 180 24")));
        return scenes;
    }

    /** The Veil Map in the corner, in every kind of world. */
    private static List<Scene> maps() {
        List<Scene> scenes = new java.util.ArrayList<>();
        String map = "item replace entity @p weapon.mainhand with veilrealms:veil_map[veilrealms:map_view={open:true,zoom:";
        scenes.add(new Scene("V_wait", 100, true, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamerule announceAdvancements false", "time set 3000", "#biome glowcap_forest 4 40 2 fungal", "item replace entity @p weapon.mainhand with veilrealms:veil_map")));
        scenes.add(new Scene("V_1_used", 50, true, CameraType.FIRST_PERSON, List.of("#quiet", "#use")));
        scenes.add(new Scene("V_1_far", 30, true, CameraType.FIRST_PERSON, List.of(map + "2}]", "effect give @p minecraft:night_vision 600", "effect give @p minecraft:speed 600", "effect give @p minecraft:weakness 600")));
        scenes.add(new Scene("V_2_sky", 160, true, CameraType.FIRST_PERSON, List.of("effect clear @p", "#biome sunlit_meadows 6 40 5 sky")));
        scenes.add(new Scene("V_3_frozen", 160, true, CameraType.FIRST_PERSON, List.of(map + "1}]", "#biome frostpine_hollow 3 40 2")));
        scenes.add(new Scene("V_4_den", 160, true, CameraType.FIRST_PERSON, List.of(map + "2}]", "#boss 0", "#view 0 - 19 8 3 95 12")));
        scenes.add(new Scene("V_4_den_near", 50, true, CameraType.FIRST_PERSON, List.of(map + "0}]")));
        scenes.add(new Scene("V_5_nether", 160, true, CameraType.FIRST_PERSON, List.of(map + "1}]", "#nether -71 -71")));
        scenes.add(new Scene("V_6_pet", 120, true, CameraType.FIRST_PERSON, List.of(map + "0}]", OVER + "tp @p 3000.5 -60 700.5 180 0", OVER + "summon veilrealms:highland_elk 3012.5 -60 688.5 {NoAI:1b,Tame:1b,Tags:[\"mine\"]}", OVER + "summon veilrealms:mossback 2985.5 -60 690.5 {NoAI:1b}", OVER + "fill 2990 -61 676 3006 -61 684 minecraft:water")));
        scenes.add(new Scene("V_6_pet_mine", 30, true, CameraType.FIRST_PERSON, List.of("data modify entity @e[tag=mine,limit=1] Owner set from entity @p UUID")));
        scenes.add(new Scene("X_1_astra", 60, true, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "clear @p", "#tips", "time set midnight", OVER + "tp @p 5000.5 -59 0.5 0 -8", OVER + "summon veilrealms:astra 5000.5 -60 12.5", "#quiet")));
        scenes.add(new Scene("X_2_end", 40, true, CameraType.FIRST_PERSON, List.of("kill @e[type=veilrealms:astra]")));
        scenes.add(new Scene("X_3_ending", 75, true, CameraType.FIRST_PERSON, List.of()));
        scenes.add(new Scene("V_7_closed", 20, true, CameraType.FIRST_PERSON, List.of("#use")));
        return scenes;
    }
    /** The large map after a walk through two realms; the first one has to be remembered. */
    private static List<Scene> largeMap() {
        List<Scene> scenes = new java.util.ArrayList<>();
        scenes.add(new Scene("W_wait", 200, true, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "gamerule announceAdvancements false", "time set 3000", "#biome glowcap_forest 4 40 2 fungal", "item replace entity @p weapon.mainhand with veilrealms:veil_map")));
        scenes.add(new Scene("W_1_open", 30, true, CameraType.FIRST_PERSON, List.of("#quiet", "#key M")));
        scenes.add(new Scene("W_1_near", 20, true, CameraType.FIRST_PERSON, List.of("#press 61")));
        scenes.add(new Scene("W_1b_scroll", 10, true, CameraType.FIRST_PERSON, List.of("#mouse 213 120", "#scroll -1")));
        scenes.add(new Scene("W_1c_drag", 10, true, CameraType.FIRST_PERSON, List.of("#drag 60 -50")));
        scenes.add(new Scene("W_1d_point", 10, true, CameraType.FIRST_PERSON, List.of("#mouse 273 41")));
        scenes.add(new Scene("W_2_walk", 180, true, CameraType.FIRST_PERSON, List.of("#close", "execute in veilrealms:fungal run tp @p 400 150 -90")));
        scenes.add(new Scene("W_2_key", 5, true, CameraType.FIRST_PERSON, List.of("#quiet", "#key M")));
        scenes.add(new Scene("W_2_far", 40, true, CameraType.FIRST_PERSON, List.of("#press 45", "#press 45")));
        scenes.add(new Scene("W_3_sky", 200, true, CameraType.FIRST_PERSON, List.of("#close", "#biome sunlit_meadows 6 40 5 sky")));
        scenes.add(new Scene("W_3_sky_map", 30, true, CameraType.FIRST_PERSON, List.of("#quiet", "#key M")));
        scenes.add(new Scene("W_4_back", 100, true, CameraType.FIRST_PERSON, List.of("#close", "execute in veilrealms:fungal run tp @p 1100 150 -90")));
        scenes.add(new Scene("W_4_key", 5, true, CameraType.FIRST_PERSON, List.of("#quiet", "#key M")));
        scenes.add(new Scene("W_4_remembered", 40, true, CameraType.FIRST_PERSON, List.of("#press 45")));
        scenes.add(new Scene("W_5_frozen", 200, true, CameraType.FIRST_PERSON, List.of("#close", "#biome frostpine_hollow 3 40 2")));
        scenes.add(new Scene("W_5_key", 5, true, CameraType.FIRST_PERSON, List.of("#quiet", "#key M")));
        scenes.add(new Scene("W_5_frozen_map", 30, true, CameraType.FIRST_PERSON, List.of("#press 61", "#press 61", "#press 61")));
        scenes.add(new Scene("W_6_none", 20, true, CameraType.FIRST_PERSON, List.of("#close", "clear @p")));
        scenes.add(new Scene("W_6_none_key", 10, true, CameraType.FIRST_PERSON, List.of("#key M")));
        return scenes;
    }
    private static Runnable held = () -> {};

    private static void hold(Minecraft mc, String keys) {
        var o = mc.options;
        for (var k : new net.minecraft.client.KeyMapping[] {o.keyJump, o.keyUp, o.keySprint}) k.setDown(false);
        for (var k : o.keyMappings) if (k.getName().matches("key.veilrealms.(breath|descend)")) k.setDown(keys.contains(k.getName().endsWith("breath") ? "breath" : "down"));
        o.keyJump.setDown(keys.contains("jump"));
        o.keyUp.setDown(keys.contains("forward"));
        o.keySprint.setDown(keys.contains("fast"));
    }

    /** Astra and the witches from in front, and from the side and behind. */
    private static List<Scene> portraits() {
        List<Scene> scenes = new java.util.ArrayList<>();
        scenes.add(new Scene("P_wait", 60, false, CameraType.FIRST_PERSON, List.of("gamemode creative @p", "gamerule doMobSpawning false", "gamerule sendCommandFeedback false", "time set 1000", OVER + "tp @p 3000.5 -60 -12.5 0 4")));
        for (String who : List.of("astra", "astral_echo", "velgria", "ravenna", "elysara", "seraphine")) for (int turn : new int[] {90, 235}) {
            String near = who.startsWith("astra") ? "2999.6 -59.8 0.5 -90 2" : "3000.8 -60.3 0.5 -90 2";
            scenes.add(new Scene("P_" + who + "_" + turn, 26, false, CameraType.FIRST_PERSON, List.of(OVER + "tp @e[type=!player] 3000 -200 0", OVER + "kill @e[type=!player]", OVER + "summon veilrealms:" + who + " 3004.5 -60 0.5 {NoAI:1b,Rotation:[" + turn + "f,0f]}", "#side " + near)));
        }
        return scenes;
    }

    private static final List<Scene> SCENES = java.util.stream.Stream.of(ALL, book(), forts(), spells(), portraits(), circles(), beasts(), nests(), bushes(), maps(), largeMap()).flatMap(List::stream).filter(s -> WANTED.equals("true") || java.util.regex.Pattern.compile(WANTED).matcher(s.name()).find()).toList();

    private static boolean started;
    private static int scene = -1, timer, total;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        if (WANTED.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (++total > 20 * 150) Runtime.getRuntime().halt(2); // never leave a stuck window behind
        if (!started) {
            if (!(mc.screen instanceof TitleScreen title) || mc.getOverlay() != null) return;
            started = true;
            createWorld(mc, title);
            return;
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (mc.player.getAbilities().mayfly) mc.player.getAbilities().flying = true;
        held.run();
        if (scene >= 0 && --timer > 0) return;
        if (scene >= 0) save(mc, SCENES.get(scene).name());
        if (++scene >= SCENES.size()) {
            mc.stop();
            return;
        }
        Scene next = SCENES.get(scene);
        timer = next.ticks();
        mc.options.hideGui = !next.hud();
        mc.options.setCameraType(next.camera());
        var server = mc.getSingleplayerServer();
        server.execute(() -> next.commands().forEach(c -> {
            if (c.equals("#gallery")) com.veilrealms.client.CircleGallery.on = true;
            if (c.equals("#learn")) for (var p : server.getPlayerList().getPlayers()) for (var s : com.veilrealms.magic.Spell.values()) com.veilrealms.magic.Magic.set(p, com.veilrealms.magic.Magic.get(p).learn(s));
            if (c.startsWith("#key ")) {
                int key = c.charAt(5);
                mc.execute(() -> {
                    mc.setScreen(null);
                    net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(key));
                });
            }
            if (c.startsWith("#beat ")) for (var p : server.getPlayerList().getPlayers()) for (int i = 0; i < Integer.parseInt(c.substring(6)); i++) com.veilrealms.entity.boss.BossProgress.credit(p, boss(String.valueOf(i)).type().get());
            if (c.startsWith("#press ")) {
                int press = Integer.parseInt(c.substring(7));
                mc.execute(() -> mc.screen.keyPressed(press, 0, 0));
            }
            // a mouse that only the game sees: "#mouse 200 100", "#scroll -1", "#drag 80 0"
            if (c.matches("#(mouse|scroll|drag) .*")) {
                String[] v = c.split(" ");
                mc.execute(() -> {
                    double size = mc.getWindow().getGuiScale(), x = mc.mouseHandler.xpos() / size, y = mc.mouseHandler.ypos() / size;
                    if (v[0].equals("#mouse")) {
                        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(net.minecraft.client.MouseHandler.class, mc.mouseHandler, Double.parseDouble(v[1]) * size, "xpos");
                        net.neoforged.fml.util.ObfuscationReflectionHelper.setPrivateValue(net.minecraft.client.MouseHandler.class, mc.mouseHandler, Double.parseDouble(v[2]) * size, "ypos");
                    } else if (v[0].equals("#scroll")) mc.screen.mouseScrolled(x, y, 0, Double.parseDouble(v[1]));
                    else mc.screen.mouseDragged(x, y, 0, Double.parseDouble(v[1]), Double.parseDouble(v[2]));
                });
            }
            if (c.equals("#use")) mc.execute(() -> mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND));
            if (c.equals("#close")) mc.execute(() -> mc.player.closeContainer());
            String keys = c.startsWith("#hold") ? c.substring(5) : "";
            if (c.startsWith("#hold")) mc.execute(() -> {
                held = () -> hold(mc, keys);
                var v = mc.player.getVehicle();
                com.mojang.logging.LogUtils.getLogger().info("[VR] ride: hold{} now at {} speed {} on {} flying {}", keys, mc.player.position(), v == null ? 0 : v.getDeltaMovement().length(), v, v instanceof com.veilrealms.entity.wild.Beast b && b.isFlying());
            });
            if (c.equals("#journal 0 0")) mc.execute(() -> com.veilrealms.client.JournalPictures.open(0, 0));
            if (c.equals("#friends")) for (var p : server.getPlayerList().getPlayers()) for (int i = 0; i < 12; i++) com.veilrealms.entity.wild.BeastFriends.add(p, com.veilrealms.registry.ModEntities.beasts().get(i).get());
            if (c.startsWith("#mount ")) for (var p : server.getPlayerList().getPlayers()) {
                String who = c.substring(7);
                p.stopRiding();
                var type = java.util.Arrays.stream(com.veilrealms.entity.wild.DragonBreed.values()).filter(b -> b.getSerializedName().equals(who)).<net.minecraft.world.entity.EntityType<? extends com.veilrealms.entity.wild.Beast>>map(b -> b.type()).findFirst()
                        .orElseGet(() -> com.veilrealms.registry.ModEntities.beasts().stream().filter(b -> b.getId().getPath().equals(who)).findFirst().orElseThrow().get());
                var beast = type.create(p.serverLevel());
                beast.moveTo(p.getX(), p.getY(), p.getZ(), 0, 0);
                p.serverLevel().addFreshEntity(beast);
                beast.befriend(p);
                beast.setSaddled(true);
                if (beast instanceof com.veilrealms.entity.wild.Drake d) d.setBodyArmorItem(new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Veilrealms.id("moonsilver_dragon_armor"))));
                p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                p.startRiding(beast, true);
            }
            if (c.startsWith("#click ")) {
                String[] at = c.split(" ");
                mc.execute(() -> mc.screen.mouseClicked(Double.parseDouble(at[1]), Double.parseDouble(at[2]), 0));
            }
            if (c.startsWith("#trial ")) Lair.find(server, new Realm.Boss(c.substring(7), null)).semi();
            if (c.equals("#ranks")) for (var p : server.getPlayerList().getPlayers()) {
                var data = com.veilrealms.magic.Magic.get(p);
                for (var s : com.veilrealms.magic.Spell.values()) data = data.withRank(s, (s.ordinal() + 1) % 6).withXp(s, com.veilrealms.magic.Mastery.values()[(s.ordinal() + 1) % 6].xp + 137);
                com.veilrealms.magic.Magic.set(p, data);
                var quests = com.veilrealms.quest.Quests.get(p).withHunted(com.veilrealms.quest.TrialWorld.OVERWORLD, 12).withFound(com.veilrealms.quest.TrialWorld.OVERWORLD).withWin(com.veilrealms.quest.TrialWorld.OVERWORLD).withHunted(com.veilrealms.quest.TrialWorld.NETHER, 7).withTrial(com.veilrealms.magic.Spell.MOON_BOLT, com.veilrealms.quest.TrialWorld.NETHER);
                com.veilrealms.quest.Quests.set(p, quests);
            }
            if (c.equals("#relic")) for (var p : server.getPlayerList().getPlayers()) p.getMainHandItem().use(p.serverLevel(), p, net.minecraft.world.InteractionHand.MAIN_HAND);
            if (c.equals("#glide")) for (var p : server.getPlayerList().getPlayers()) p.startFallFlying();
            if (c.equals("#kept")) for (var p : server.getPlayerList().getPlayers()) {
                var q = com.veilrealms.quest.Quests.get(p);
                for (var s : com.veilrealms.magic.Spell.values()) for (var w : com.veilrealms.quest.TrialWorld.values()) if (w.ordinal() % 2 == 0) q = q.withCasts(s, w, 2);
                com.veilrealms.quest.Quests.set(p, q);
            }
            if (c.equals("#tips")) mc.execute(() -> {
                for (String id : List.of("frostite", "stormite", "sporite", "hollow_crown_shard", "ember_heart", "rift_core", "plague_heart", "astral_blade", "astral_heart", "banana", "cragbreaker", "tempest_edge", "moon_hourglass", "mana_flask", "black_feather")) {
                    var lines = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Veilrealms.id(id)).getDefaultInstance().getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, net.minecraft.world.item.TooltipFlag.NORMAL);
                    com.mojang.logging.LogUtils.getLogger().info("[VR] tip {}: {}", id, lines.stream().map(net.minecraft.network.chat.Component::getString).toList());
                }
            });
            if (c.equals("#siege")) for (var p : server.getPlayerList().getPlayers()) p.serverLevel().getEntitiesOfClass(com.veilrealms.entity.Traveler.class, p.getBoundingBox().inflate(40)).forEach(who -> p.interactOn(who, net.minecraft.world.InteractionHand.MAIN_HAND));
            if (c.equals("#someQuests")) for (var p : server.getPlayerList().getPlayers()) {
                var q = com.veilrealms.quest.Quests.get(p);
                for (String id : List.of("overworld.gather", "overworld.craft", "overworld.rescue", "nether.gather", "moonlit.rescue", "moonlit.gather", "moonlit.more", "moonlit.craft", "moonlit.bring", "moonlit.favour")) q = q.withFinished(com.veilrealms.quest.Quest.byId(id).orElseThrow());
                com.veilrealms.quest.Quests.set(p, q.withProgress(com.veilrealms.quest.Quest.byId("overworld.slay").orElseThrow(), 5));
            }
            if (c.equals("#quiet")) mc.execute(() -> { mc.getToasts().clear(); mc.gui.getChat().clearMessages(true); });
            if (c.startsWith("#cast ") || c.startsWith("#rise ")) for (var p : server.getPlayerList().getPlayers()) {
                var spell = com.veilrealms.magic.Spell.byName(c.split(" ")[1]).orElseThrow();
                int rank = Integer.parseInt(c.split(" ")[2]);
                var magic = com.veilrealms.magic.Magic.get(p).learn(spell).withRank(spell, c.startsWith("#rise") ? rank - 1 : rank).assign(0, java.util.Optional.of(spell)).withCooldown(spell, p.level().getGameTime(), 0).withMana(100);
                com.veilrealms.magic.Magic.set(p, magic);
                if (c.startsWith("#rise")) com.veilrealms.magic.Mastery.rise(p, spell);
                else com.veilrealms.magic.Magic.cast(p, 0);
            }
            if (c.equals("#nofx")) mc.execute(() -> {
                try {
                    var list = com.veilrealms.client.SpellFx.class.getDeclaredField("ACTIVE");
                    list.setAccessible(true);
                    ((List<?>) list.get(null)).clear();
                    mc.particleEngine.setLevel(mc.level);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
            });
            if (c.equals("#eyes")) mc.execute(() -> mc.setCameraEntity(mc.player));
            if (c.startsWith("#side ")) { // a camera of its own
                double[] v = java.util.Arrays.stream(c.substring(6).split(" ")).mapToDouble(Double::parseDouble).toArray();
                mc.execute(() -> {
                    var stand = new net.minecraft.world.entity.decoration.ArmorStand(mc.level, v[0], v[1], v[2]);
                    stand.moveTo(v[0], v[1], v[2], (float) v[3], (float) v[4]);
                    stand.setYHeadRot((float) v[3]);
                    stand.yHeadRotO = (float) v[3];
                    mc.setCameraEntity(stand);
                });
            }
            if (c.startsWith("#button ")) {
                String label = c.substring(8);
                mc.execute(() -> mc.screen.children().stream().filter(w -> w instanceof net.minecraft.client.gui.components.Button b && (b.getMessage().getString().equals(label) || label.equals(english(b.getMessage())))).map(w -> (net.minecraft.client.gui.components.Button) w).findFirst().orElseThrow().onPress());
            }
            if (c.startsWith("#boss ")) Lair.find(server, boss(c.substring(6))).pose(server);
            if (c.startsWith("#nether ")) {
                String[] at = c.split(" ");
                int x = Integer.parseInt(at[1]), z = Integer.parseInt(at[2]);
                for (int i = 5; i >= 0; i--) server.getLevel(net.minecraft.world.level.Level.NETHER).getChunk(new BlockPos(x + i * 24, 64, z));
                c = "execute in minecraft:the_nether run tp @p " + x + " 84 " + z;
            }
            if (c.startsWith("#biome ")) c = Lair.biome(server, c.split(" "));
            if (c.startsWith("#") && !c.startsWith("#view ")) return;
            if (c.startsWith("#view ")) {
                String[] v = c.split(" ");
                c = (v[1].matches("\\d+") ? Lair.find(server, boss(v[1])) : Lair.find(server, new Realm.Boss(v[1], null))).view(v);
            }
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
        }));
    }

    static Realm.Boss boss(String number) {
        return java.util.Arrays.stream(Realm.values()).flatMap(r -> r.bosses.stream()).toList().get(Integer.parseInt(number));
    }

    static void createWorld(Minecraft mc, TitleScreen title) {
            mc.createWorldOpenFlows().createFreshLevel("shots", new LevelSettings("shots", GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(20261228L, true, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), title);
    }

    /** The lair of a boss nearest to the middle of the realm. */
    record Lair(net.minecraft.server.level.ServerLevel level, Realm.Boss boss, StructureStart start, BlockPos altar, List<CompoundTag> pieces) {
        private static final Map<String, Lair> FOUND = new HashMap<>();

        static Lair find(MinecraftServer server, Realm.Boss boss) {
            return FOUND.computeIfAbsent(boss.lair(), k -> {
                var trial = java.util.Arrays.stream(com.veilrealms.quest.TrialWorld.values()).filter(w -> w.site.equals(boss.lair())).findFirst().orElse(null);
                var camp = java.util.Arrays.stream(com.veilrealms.quest.TrialWorld.values()).filter(w -> w.camp.equals(boss.lair())).findFirst().orElse(null);
                if (camp != null) trial = camp;
                if (trial == com.veilrealms.quest.TrialWorld.OVERWORLD) return grove(server, boss, camp != null);
                var level = trial != null ? server.getLevel(trial.dimension) : server.getLevel(java.util.Arrays.stream(Realm.values()).filter(r -> r.bosses.contains(boss)).map(r -> r.dimension).findFirst().orElse(boss.lair().matches("overgrown_maze|toadstool_house") ? Realm.FUNGAL.dimension : boss.lair().matches("wind_shrine|storm_ship") ? Realm.SKY.dimension : Realm.FROZEN.dimension));
                var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(boss.structure());
                BlockPos at = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), new BlockPos(0, 60, 0), 100, false).getFirst();
                StructureStart start = level.structureManager().getStartForStructure(SectionPos.of(at), holder.value(), level.getChunk(at.getX() >> 4, at.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS));
                var box = start.getBoundingBox();
                var context = StructurePieceSerializationContext.fromLevel(level);
                List<CompoundTag> pieces = start.getPieces().stream().map(p -> p.createTag(context)).toList();
                for (BlockPos p : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    if (level.getBlockState(p).getBlock() instanceof BossAltarBlock || trial != null && level.getBlockState(p).is(com.veilrealms.registry.ModBlocks.TRIAL_STONE.get())) return new Lair(level, boss, start, p.immutable(), pieces);
                }
                return new Lair(level, boss, start, at, pieces); // a ruin without a boss
            });
        }

        /** The world of the pictures is flat and has no structures, so this one is built by hand. */
        private static Lair grove(MinecraftServer server, Realm.Boss boss, boolean camp) {
            var level = server.overworld();
            BlockPos at = new BlockPos(camp ? 1100 : 700, -61, 700);
            net.minecraft.world.level.levelgen.structure.StructurePiece piece = camp ? new com.veilrealms.world.CampPiece(com.veilrealms.quest.TrialWorld.OVERWORLD, at, 0) : new com.veilrealms.world.TrialPiece(com.veilrealms.quest.TrialWorld.OVERWORLD, at, 0);
            var box = piece.getBoundingBox();
            for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) level.getChunk(x, z);
            piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(7), box, new net.minecraft.world.level.ChunkPos(at), at);
            return new Lair(level, boss, null, at.above(), List.of(piece.createTag(StructurePieceSerializationContext.fromLevel(level))));
        }

        /** #trial site: its semi-boss beside the stone, looking along local +x. */
        void semi() {
            var world = java.util.Arrays.stream(com.veilrealms.quest.TrialWorld.values()).filter(w -> w.site.equals(boss.lair())).findFirst().orElseThrow();
            int turn = pieces.get(0).getInt("Turn");
            double[] d = turned(turn, 5, 0);
            var mob = world.boss.get().create(level);
            float yaw = -90 + 90 * turn + 15;
            mob.moveTo(altar.getX() + 0.5 + d[0], altar.getY(), altar.getZ() + 0.5 + d[1], yaw, 0);
            mob.setYBodyRot(yaw);
            mob.setYHeadRot(yaw);
            mob.setNoAi(true);
            level.addFreshEntity(mob);
        }

        private static double[] turned(int turn, double x, double z) {
            return switch (turn) {
                case 1 -> new double[] {-z, x};
                case 2 -> new double[] {-x, -z};
                case 3 -> new double[] {z, -x};
                default -> new double[] {x, z};
            };
        }

        /** Beside the altar, towards the way in (local +x; the giant's hall is entered from -x). */
        BlockPos away(int distance) {
            boolean exile = pieces.stream().anyMatch(p -> p.getString("Kind").equals("exile")); // the edge of the platform is near
            double[] d = turned(pieces.get(0).getInt("Turn"), exile ? 6 : pieces.size() > 2 ? -distance : distance, 0);
            return altar.offset((int) d[0], 0, (int) d[1]);
        }

        /** #view boss kind x y z yaw pitch, in the local coordinates of the first piece of that kind. D is its depth. */
        String view(String[] v) {
            CompoundTag piece = pieces.stream().filter(p -> v[2].equals("-") || (v[2].equals("fort") ? p.contains("Theme") : p.getString("Kind").equals(v[2]))).findFirst().orElse(pieces.get(0));
            int turn = piece.getInt("Turn"), depth = piece.contains("Flights") ? piece.getInt("Flights") * 9 : piece.getInt("Depth");
            double y = v[4].startsWith("D+") ? depth + Double.parseDouble(v[4].substring(2)) : Double.parseDouble(v[4]);
            double[] d = turned(turn, Double.parseDouble(v[3]), Double.parseDouble(v[5]));
            return "execute in " + level.dimension().location() + " run tp @p " + (piece.getInt("OX") + 0.5 + d[0]) + " " + (piece.getInt("OY") + y) + " " + (piece.getInt("OZ") + 0.5 + d[1]) + " " + (Float.parseFloat(v[6]) + 90 * turn) + " " + v[7];
        }

        /** #biome name up yaw pitch: above open ground in the middle of the nearest piece of that biome of the frozen realm. */
        static String biome(MinecraftServer server, String[] v) {
            if (v.length > 5) return v[5].equals("fungal") ? forest(server, v) : skyBiome(server, v);
            var level = server.getLevel(Realm.FROZEN.dimension);
            BlockPos at = level.findClosestBiome3d(b -> b.is(Veilrealms.id(v[1])), new BlockPos(0, 64, 0), 6400, 32, 64).getFirst();
            for (int i = 0; i < 40; i++) {
                BlockPos p = at.offset(i % 7 * 24 - 72, 0, i / 7 * 24 - 72);
                level.getChunk(p);
                int y = 106;
                boolean open = level.getBiome(p).is(Veilrealms.id(v[1]));
                for (int x = -12; x <= 12 && open; x += 4) for (int z = -12; z <= 12; z += 4) open &= level.getBlockState(p.offset(x, 106 - p.getY(), z)).isAir();
                if (!open) continue;
                while (level.getBlockState(p.atY(y)).isAir()) y--;
                return "execute in veilrealms:frozen run tp @p " + p.getX() + " " + (y + Integer.parseInt(v[2])) + " " + p.getZ() + " " + v[3] + " " + v[4];
            }
            throw new IllegalStateException("no open place in " + v[1]);
        }

        /** #biome name up yaw pitch fungal: a clearing with free air above it. */
        private static String forest(MinecraftServer server, String[] v) {
            var level = server.getLevel(Realm.FUNGAL.dimension);
            BlockPos at = level.findClosestBiome3d(b -> b.is(Veilrealms.id(v[1])), new BlockPos(0, 72, 0), 6400, 32, 64).getFirst();
            for (int i = 0; i < 400; i++) {
                BlockPos column = at.offset(i % 20 * 9 - 90, 0, i / 20 * 9 - 90);
                level.getChunk(column);
                int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()) - 1;
                boolean open = level.getBiome(column.atY(y)).is(Veilrealms.id(v[1])) && level.getBlockState(column.atY(y)).is(com.veilrealms.world.GiantMushroomFeature.GROUND);
                for (int x = -4; x <= 4 && open; x += 2) for (int z = -4; z <= 4; z += 2) open &= level.getBlockState(column.offset(x, y + Integer.parseInt(v[2]) - column.getY(), z)).isAir();
                if (open) return "execute in veilrealms:fungal run tp @p " + column.getX() + " " + (y + Integer.parseInt(v[2])) + " " + column.getZ() + " " + v[3] + " " + v[4];
            }
            throw new IllegalStateException("no clearing in " + v[1]);
        }

        /** #biome name up yaw pitch sky */
        private static String skyBiome(MinecraftServer server, String[] v) {
            var level = server.getLevel(Realm.SKY.dimension);
            BlockPos at = level.findClosestBiome3d(b -> b.is(Veilrealms.id(v[1])), new BlockPos(0, 104, 0), 6400, 32, 64).getFirst();
            for (int i = 0; i < 25; i++) {
                BlockPos p = com.veilrealms.realm.SkyIslands.nearestLand(level, at.offset(i % 5 * 48 - 96, 0, i / 5 * 48 - 96));
                if (p != null && level.getBiome(p).is(Veilrealms.id(v[1]))) return "execute in veilrealms:sky run tp @p " + p.getX() + " " + (p.getY() + Integer.parseInt(v[2])) + " " + p.getZ() + " " + v[3] + " " + v[4];
            }
            throw new IllegalStateException("no land in " + v[1]);
        }

        /** Puts the boss on its altar, facing the way in. */
        void pose(MinecraftServer server) {
            var entity = boss.type().get().create(level);
            BlockPos to = away(10);
            float yaw = (float) Math.toDegrees(Math.atan2(-(to.getX() - altar.getX()), to.getZ() - altar.getZ()));
            entity.moveTo(altar.getX() + 0.5, altar.getY() + 1, altar.getZ() + 0.5, yaw, 0);
            entity.setYHeadRot(yaw);
            entity.setYBodyRot(yaw);
            entity.setNoAi(true);
            level.addFreshEntity(entity);
        }
    }
    private static void save(Minecraft mc, String name) {
        File file = new File(mc.gameDirectory, "out/" + name + ".png");
        file.getParentFile().mkdirs();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            image.writeToFile(file);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private ScreenshotRun() {}
}