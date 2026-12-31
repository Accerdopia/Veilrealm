package com.veilrealms.quest;

import com.mojang.serialization.Codec;
import com.veilrealms.Veilrealms;
import com.veilrealms.entity.semi.SemiBoss;
import com.veilrealms.realm.Realm;
import com.veilrealms.registry.ModEntities;
import java.util.Locale;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Every world has a proving ground with a semi-boss, a camp with a traveler who needs help, and eleven quests ({@link Quest}).
 * The semi-boss leaves an essence, which spells need for their next rank ({@link com.veilrealms.magic.Mastery}).
 */
public enum TrialWorld implements StringRepresentable {
    OVERWORLD(Level.OVERWORLD, "elder_grove", "herbalist_hut", () -> ModEntities.ELDERTHORN.get(), "thornheart", "minecraft:bone_meal", 16, 12),
    NETHER(Level.NETHER, "cinder_pit", "miner_dugout", () -> ModEntities.CINDERHORN.get(), "cinder_core", "minecraft:blaze_rod", 3, 12),
    END(Level.END, "starless_ring", "stargazer_dome", () -> ModEntities.STARLESS.get(), "starless_eye", "minecraft:chorus_fruit", 12, 12),
    MOONLIT(Realm.MOONLIT.dimension, "lantern_court", "pilgrim_rest", () -> ModEntities.LANTERN_KEEPER.get(), "keepers_flame", "veilrealms:moon_dust", 4, 15),
    FROZEN(Realm.FROZEN.dimension, "rimeclaw_basin", "explorer_igloo", () -> ModEntities.RIMECLAW.get(), "rimeclaw_shell", "veilrealms:frostite", 3, 15),
    SKY(Realm.SKY.dimension, "skylash_nest", "wrecked_airship", () -> ModEntities.SKYLASH.get(), "storm_plume", "veilrealms:stormite", 3, 15),
    FUNGAL(Realm.FUNGAL.dimension, "sporemother_hollow", "forager_tents", () -> ModEntities.SPOREMOTHER.get(), "living_spore", "veilrealms:sporite", 3, 15);

    public static final Codec<TrialWorld> CODEC = StringRepresentable.fromEnum(TrialWorld::values);

    public final ResourceKey<Level> dimension;
    /** The structure with the trial stone. */
    public final String site;
    /** The structure where the traveler of this world is stranded. */
    public final String camp;
    public final Supplier<EntityType<? extends SemiBoss>> boss;
    private final String essence, offering;
    /** How many of the offering the stone wants, and how many enemies have to fall to spells first. */
    public final int price, hunt;

    TrialWorld(ResourceKey<Level> dimension, String site, String camp, Supplier<EntityType<? extends SemiBoss>> boss, String essence, String offering, int price, int hunt) {
        this.dimension = dimension;
        this.site = site;
        this.camp = camp;
        this.boss = boss;
        this.essence = essence;
        this.offering = offering;
        this.price = price;
        this.hunt = hunt;
    }

    @Nullable
    public static TrialWorld of(Level level) {
        for (TrialWorld w : values()) if (w.dimension == level.dimension()) return w;
        return null;
    }

    @Nullable
    public static TrialWorld of(EntityType<?> boss) {
        for (TrialWorld w : values()) if (w.boss.get() == boss) return w;
        return null;
    }

    public Item essence() {
        return BuiltInRegistries.ITEM.get(Veilrealms.id(essence));
    }

    public Item offering() {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(offering));
    }

    String essenceId() {
        return essence;
    }

    String offeringId() {
        return offering;
    }

    public ResourceKey<Structure> structure() {
        return structure(false);
    }

    public ResourceKey<Structure> structure(boolean camp) {
        return ResourceKey.create(Registries.STRUCTURE, Veilrealms.id(camp ? this.camp : site));
    }

    public MutableComponent siteName(boolean camp) {
        return Component.translatable("structure.veilrealms." + (camp ? this.camp : site));
    }

    public MutableComponent travelerName() {
        return Component.translatable("entity.veilrealms.traveler." + getSerializedName());
    }

    public MutableComponent displayName() {
        return Component.translatable("quest.veilrealms.world." + getSerializedName());
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}