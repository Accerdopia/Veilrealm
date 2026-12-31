package com.veilrealms.realm;

import com.veilrealms.entity.boss.RealmBoss;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/**
 * What the boss encyclopedia knows besides its texts. The texts are guide.veilrealms.(boss).about, .tip, .skill1, .skill1.desc
 * and so on; a new boss needs those and an entry here.
 */
public final class Bestiary {
    /**
     * @param drops the special things it can leave behind, as item ids
     * @param lives health of every life, as a share of the first one
     */
    public record Entry(List<String> drops, List<Double> lives) {
        public List<ItemStack> stacks() {
            return drops.stream().map(id -> BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)).getDefaultInstance()).toList();
        }
    }

    private static final Map<String, Entry> ENTRIES = Map.ofEntries(
            entry("moonfang_alpha", "moonfang_sabre", "moonsilver_ingot", "moon_dust", "minecraft:bone"),
            entry("silk_matron", "silk_rapier", "moonsilver_ingot", "moon_dust", "minecraft:string"),
            entry("crag_colossus", "cragbreaker", "minecraft:diamond", "moonsilver_ingot", "moon_dust"),
            entry("pale_seer", "seers_orb", "moonsilver_ingot", "moon_dust", "minecraft:experience_bottle"),
            entry("hollow_king", "hollow_blade", "hollow_crown_shard", "moonsilver_ingot", "moon_dust"),
            entry("icy_monkey", "frostleap_boots", "banana", "frostite", "moonsilver_ingot"),
            entry("frozen_sorcerer", "icy_scythe", "minecraft:experience_bottle", "frostite", "moonsilver_ingot"),
            entry("yeti", "avalanche", "minecraft:blue_ice", "frostite", "moonsilver_ingot"),
            entry("vech", List.of(1.0, 1.0), "bloodfrost_leggings", "minecraft:golden_apple", "frostite", "moonsilver_ingot"),
            entry("jenivia", "dragonfire_chestplate", "ember_heart", "minecraft:diamond", "frostite"),
            entry("tornado_witch", "storm_fan", "minecraft:wind_charge", "stormite", "moonsilver_ingot"),
            entry("ghastanious", "inferno_dagger", "minecraft:ghast_tear", "stormite", "moonsilver_ingot"),
            entry("dragoon", "tempest_edge", "dragon_scale", "stormite", "moonsilver_ingot"),
            entry("dark_angel", "fallen_wings", "black_feather", "stormite", "moonsilver_ingot"),
            entry("void", "pocket_rift", "rift_core", "minecraft:diamond", "stormite"),
            entry("magician", "wild_card", "minecraft:experience_bottle", "sporite", "moonsilver_ingot"),
            entry("shadow_shark", "tidefang", "minecraft:nautilus_shell", "sporite", "moonsilver_ingot"),
            entry("hydra", "hydra_skull", "minecraft:enchanted_golden_apple", "sporite", "moonsilver_ingot"),
            entry("forsaken_knight", "forsaken_greatsword", "minecraft:golden_apple", "sporite", "moonsilver_ingot"),
            entry("pandea", List.of(1.0, 2.0), "pandeas_mask", "plague_heart", "minecraft:diamond", "sporite"));

    private static Map.Entry<String, Entry> entry(String boss, String... drops) {
        return entry(boss, List.of(1.0), drops);
    }

    private static Map.Entry<String, Entry> entry(String boss, List<Double> lives, String... drops) {
        return Map.entry(boss, new Entry(Arrays.stream(drops).map(d -> d.contains(":") ? d : "veilrealms:" + d).toList(), lives));
    }

    /** Null only if somebody forgot to write the page of a new boss; there is a test for that. */
    public static Entry of(EntityType<? extends RealmBoss> boss) {
        return ENTRIES.get(id(boss));
    }

    public static String id(EntityType<?> boss) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(boss).getPath();
    }

    private Bestiary() {}
}
