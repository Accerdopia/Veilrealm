package com.veilrealms.realm;

import com.veilrealms.Veilrealms;
import com.veilrealms.entity.boss.BossProgress;
import com.veilrealms.entity.boss.RealmBoss;
import com.veilrealms.registry.ModBlocks;
import com.veilrealms.registry.ModEntities;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * One entry per realm. A new realm needs: an entry here, its portal block and key item, its bosses,
 * and the dimension / biome / structure JSON under data/veilrealms.
 */
public enum Realm {
    MOONLIT("moonlit", false, () -> ModBlocks.MOONLIT_PORTAL.get(), () -> ModBlocks.MOONSTONE_BRICKS.get(), List.of(
            new Boss("howling_den", () -> ModEntities.MOONFANG_ALPHA.get()),
            new Boss("silk_hollow", () -> ModEntities.SILK_MATRON.get()),
            new Boss("crag_altar", () -> ModEntities.CRAG_COLOSSUS.get()),
            new Boss("observatory", () -> ModEntities.PALE_SEER.get()),
            new Boss("hollow_crypt", () -> ModEntities.HOLLOW_KING.get()))),
    /** These have to be beaten one after the other. */
    FROZEN("frozen", true, () -> ModBlocks.FROZEN_PORTAL.get(), () -> ModBlocks.RIMESTONE_BRICKS.get(), List.of(
            new Boss("frozen_canopy", () -> ModEntities.ICY_MONKEY.get()),
            new Boss("rime_sanctum", () -> ModEntities.FROZEN_SORCERER.get()),
            new Boss("yeti_hollow", () -> ModEntities.YETI.get()),
            new Boss("bloodfrost_graves", () -> ModEntities.VECH.get()),
            new Boss("ember_keep", () -> ModEntities.JENIVIA.get()))),
    SKY("sky", true, () -> ModBlocks.SKY_PORTAL.get(), () -> ModBlocks.GALESTONE_BRICKS.get(), List.of(
            new Boss("tempest_coven", () -> ModEntities.TORNADO_WITCH.get()),
            new Boss("inferno_crater", () -> ModEntities.GHASTANIOUS.get()),
            new Boss("storm_roost", () -> ModEntities.DRAGOON.get()),
            new Boss("fallen_cathedral", () -> ModEntities.DARK_ANGEL.get()),
            new Boss("rift_temple", () -> ModEntities.VOID.get()))),
    /** The numbers of the altars in ModBlocks follow this order. */
    FUNGAL("fungal", true, () -> ModBlocks.FUNGAL_PORTAL.get(), () -> ModBlocks.SPORESTONE_BRICKS.get(), List.of(
            new Boss("phantom_theatre", () -> ModEntities.MAGICIAN.get()),
            new Boss("abyssal_mire", () -> ModEntities.SHADOW_SHARK.get()),
            new Boss("serpent_sanctum", () -> ModEntities.HYDRA.get()),
            new Boss("forsaken_citadel", () -> ModEntities.FORSAKEN_KNIGHT.get()),
            new Boss("blighted_crown", () -> ModEntities.PANDEA.get())));

    /** A boss and the structure it lives in. */
    public record Boss(String lair, Supplier<EntityType<? extends RealmBoss>> type) {
        public ResourceKey<Structure> structure() {
            return ResourceKey.create(Registries.STRUCTURE, Veilrealms.id(lair));
        }
    }

    public final ResourceKey<Level> dimension;
    /** The last one is the realm's final boss. The order of the others only counts in an ordered realm. */
    public final List<Boss> bosses;
    private final boolean ordered;
    private final Supplier<Block> portal;
    private final Supplier<Block> frame;

    Realm(String name, boolean ordered, Supplier<Block> portal, Supplier<Block> frame, List<Boss> bosses) {
        this.dimension = ResourceKey.create(Registries.DIMENSION, Veilrealms.id(name));
        this.ordered = ordered;
        this.portal = portal;
        this.frame = frame;
        this.bosses = bosses;
    }

    public Boss finalBoss() {
        return bosses.get(bosses.size() - 1);
    }

    /** Bosses other than the final one that this player still has to beat. */
    public List<Boss> remaining(Player player) {
        return bosses.stream().filter(b -> b != finalBoss() && !BossProgress.hasDefeated(player, b.type().get())).toList();
    }

    /** Bosses this player has to beat before the one with this number wakes up. */
    public List<Boss> before(Player player, int index) {
        if (!ordered && index != bosses.size() - 1) return List.of();
        return remaining(player).stream().filter(b -> bosses.indexOf(b) < index).toList();
    }

    /** Where the realm's key leads this player: any unbeaten boss, or the next one of an ordered realm. */
    public List<Boss> goals(Player player) {
        List<Boss> left = remaining(player);
        return left.isEmpty() ? List.of(finalBoss()) : ordered ? left.subList(0, 1) : left;
    }

    public Block portal() {
        return portal.get();
    }

    public Block frame() {
        return frame.get();
    }
}