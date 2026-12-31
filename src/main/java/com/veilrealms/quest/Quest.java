package com.veilrealms.quest;

import com.veilrealms.Veilrealms;
import com.veilrealms.magic.Mastery.Price;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

/**
 * One thing to do in a world. Every world has the same eleven keys, but other goals behind them.
 *
 * @param target what to gather, craft or bring, or whom to slay. Empty for the other kinds
 * @param after  keys of quests of the same world that have to be done first. For a CHAIN they are the quest itself
 */
public record Quest(TrialWorld world, String key, Kind kind, String target, int count, List<String> after, int xp, List<Price> rewards) {
    public enum Kind {
        /** Defeat anybody with spells. */
        HUNT,
        /** Find the proving ground. */
        FIND,
        /** Beat the semi-boss. */
        WIN,
        /** Have items and hand them in, from anywhere. */
        GATHER,
        CRAFT,
        /** Defeat one kind of creature, no matter how. */
        SLAY,
        /** Keep the traveler of the world alive. */
        RESCUE,
        /** Carry items to the traveler. */
        BRING,
        /** Done as soon as certain other quests are done. */
        CHAIN
    }

    private static final int FAVOUR = 2, LEGEND = 4;
    private static final List<Quest> ALL = new ArrayList<>();

    static {
        world(TrialWorld.OVERWORLD, 30, "minecraft:sweet_berries 16", "minecraft:slime_ball 8", "moonlit_key 1", "minecraft:spider 8", "minecraft:bread 8",
                "minecraft:amethyst_shard 4", "moon_dust 4", "minecraft:experience_bottle 8", "minecraft:amethyst_shard 6", "minecraft:golden_apple 2, minecraft:emerald 6", "blank_tome 1", "thornheart 1", "thornheart 3, minecraft:enchanted_golden_apple 1");
        world(TrialWorld.NETHER, 60, "minecraft:glowstone_dust 24", "minecraft:magma_cream 8", "minecraft:fire_charge 9", "minecraft:wither_skeleton 8", "minecraft:iron_pickaxe 1",
                "minecraft:gold_ingot 6", "minecraft:blaze_rod 3", "minecraft:experience_bottle 10", "minecraft:wither_skeleton_skull 1", "minecraft:golden_apple 3, minecraft:diamond 2", "minecraft:netherite_scrap 1", "cinder_core 1", "cinder_core 3, minecraft:netherite_ingot 1");
        world(TrialWorld.END, 120, "minecraft:chorus_fruit 16", "minecraft:shulker_shell 2", "minecraft:end_rod 8", "minecraft:enderman 10", "minecraft:spyglass 1",
                "minecraft:ender_pearl 4", "minecraft:diamond 3", "minecraft:experience_bottle 12", "minecraft:ender_pearl 6", "minecraft:golden_apple 3, minecraft:diamond 3", "minecraft:shulker_shell 2", "starless_eye 1", "starless_eye 3, minecraft:nether_star 1");
        world(TrialWorld.MOONLIT, 60, "raw_moonsilver 12", "moon_dust 16", "moonweave_cloth 4", "gravebound_knight 6", "moon_lamp 4",
                "moonsilver_ingot 6", "blank_tome 1", "moonsilver_ingot 4", "minecraft:amethyst_shard 8", "minecraft:golden_apple 3, moonsilver_ingot 6", "blank_tome 1, moon_dust 8", "keepers_flame 1", "keepers_flame 3, minecraft:enchanted_golden_apple 1");
        world(TrialWorld.FROZEN, 100, "frostpine_log 16", "frostite 8", "frost_lamp 4", "frost_giant 3", "minecraft:campfire 2",
                "frostite 2", "minecraft:diamond 3", "minecraft:experience_bottle 14", "frostite 4", "minecraft:golden_apple 4, frostite 4", "blank_tome 1", "rimeclaw_shell 1", "rimeclaw_shell 3, frostite 12");
        world(TrialWorld.SKY, 180, "sunpetal 12", "stormite 8", "skysail 1", "stormhawk 8", "galewood_planks 32",
                "stormite 2", "minecraft:diamond 4", "minecraft:experience_bottle 16", "stormite 4", "minecraft:golden_apple 4, stormite 4", "blank_tome 1", "storm_plume 1", "storm_plume 3, stormite 12");
        world(TrialWorld.FUNGAL, 250, "glowshroom 12", "sporite 10", "spore_lamp 4", "dusk_beetle 8", "glowcap_spore 4",
                "sporite 2", "minecraft:diamond 5", "minecraft:experience_bottle 20", "sporite 4", "minecraft:golden_apple 5, sporite 4", "minecraft:enchanted_golden_apple 1", "living_spore 1", "living_spore 4, minecraft:nether_star 1");
    }

    /** @param rewards for gather, more, craft, slay, rescue, bring, favour and legend */
    private static void world(TrialWorld world, int xp, String gather, String more, String craft, String slay, String bring, String... rewards) {
        List<Quest> list = new ArrayList<>();
        list.add(new Quest(world, "hunt", Kind.HUNT, "", world.hunt, List.of(), xp, prices("moon_dust 4")));
        list.add(new Quest(world, "find", Kind.FIND, "", 1, List.of(), xp, List.of(Price.of(world.offeringId(), world.price))));
        list.add(new Quest(world, "win", Kind.WIN, "", 1, List.of(), Quests.FIRST_WIN_XP, List.of(Price.of(world.essenceId(), Quests.SHARE + 1))));
        list.add(of(world, "gather", Kind.GATHER, gather, xp, rewards[0]));
        list.add(of(world, "more", Kind.GATHER, more, xp, rewards[1], "gather"));
        list.add(of(world, "craft", Kind.CRAFT, craft, xp, rewards[2]));
        list.add(of(world, "slay", Kind.SLAY, slay, xp, rewards[3], "hunt"));
        list.add(of(world, "rescue", Kind.RESCUE, " 1", xp, rewards[4]));
        list.add(of(world, "bring", Kind.BRING, bring, xp, rewards[5], "rescue"));
        list.add(of(world, "favour", Kind.CHAIN, " 3", xp * FAVOUR, rewards[6], "more", "craft", "bring"));
        list.add(of(world, "legend", Kind.CHAIN, " " + list.size(), xp * LEGEND, rewards[7], list.stream().map(Quest::key).toArray(String[]::new)));
        ALL.addAll(list);
    }

    private static Quest of(TrialWorld world, String key, Kind kind, String target, int xp, String rewards, String... after) {
        String[] t = target.split(" ");
        return new Quest(world, key, kind, t[0].isEmpty() || t[0].contains(":") ? t[0] : Veilrealms.MODID + ":" + t[0], Integer.parseInt(t[1]), List.of(after), xp, prices(rewards));
    }

    private static List<Price> prices(String text) {
        return Arrays.stream(text.split(", ")).map(s -> s.split(" ")).map(s -> Price.of(s[0], Integer.parseInt(s[1]))).toList();
    }

    // ---------------------------------------------------------------- asking
    public static List<Quest> all() {
        return ALL;
    }

    public static List<Quest> of(TrialWorld world) {
        return ALL.stream().filter(q -> q.world == world).toList();
    }

    public static Quest of(TrialWorld world, String key) {
        return ALL.stream().filter(q -> q.world == world && q.key.equals(key)).findFirst().orElseThrow();
    }

    public static Optional<Quest> byId(String id) {
        return ALL.stream().filter(q -> q.id().equals(id)).findFirst();
    }

    public String id() {
        return world.getSerializedName() + "." + key;
    }

    public List<Quest> before() {
        return after.stream().map(k -> of(world, k)).toList();
    }

    /** For GATHER, CRAFT and BRING. */
    public Item item() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(target));
    }

    /** For SLAY. */
    @Nullable
    public EntityType<?> prey() {
        return kind == Kind.SLAY ? BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(target)) : null;
    }

    // ---------------------------------------------------------------- texts
    public MutableComponent title() {
        return switch (kind) {
            case HUNT, FIND -> Component.translatable("quest.veilrealms.title." + key);
            case WIN -> Component.translatable("quest.veilrealms.title.win", world.boss.get().getDescription());
            default -> Component.translatable("quest.veilrealms.title." + id());
        };
    }

    /** What has to be done. */
    public MutableComponent goal() {
        return switch (kind) {
            case HUNT -> Component.translatable("quest.veilrealms.hunt", count, world.displayName());
            case FIND -> Component.translatable("quest.veilrealms.find", world.siteName(false));
            case WIN -> Component.translatable("quest.veilrealms.win", world.price, world.offering().getDescription(), world.boss.get().getDescription());
            case GATHER -> Component.translatable("quest.veilrealms.gather", count, item().getDescription());
            case CRAFT -> Component.translatable("quest.veilrealms.craft", count, item().getDescription());
            case SLAY -> Component.translatable("quest.veilrealms.slay", count, prey().getDescription(), world.displayName());
            case RESCUE -> Component.translatable("quest.veilrealms.rescue", world.travelerName(), world.siteName(true));
            case BRING -> Component.translatable("quest.veilrealms.bring", count, item().getDescription(), world.travelerName());
            case CHAIN -> Component.translatable(key.equals("legend") ? "quest.veilrealms.legend" : "quest.veilrealms.chain", world.displayName());
        };
    }

    /** A line about it. */
    public MutableComponent story() {
        return switch (kind) {
            case HUNT, FIND -> Component.translatable("quest.veilrealms.story." + key);
            case WIN -> Component.translatable("guide.veilrealms." + world.boss.get().toShortString() + ".tip");
            case RESCUE -> Component.translatable("traveler.veilrealms." + world.getSerializedName() + ".help");
            case BRING -> Component.translatable("traveler.veilrealms." + world.getSerializedName() + ".bring");
            case CHAIN -> Component.empty();
            default -> Component.translatable("quest.veilrealms.story." + id());
        };
    }
}